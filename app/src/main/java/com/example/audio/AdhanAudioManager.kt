package com.example.audio

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.model.DeviceAudioFile
import com.example.data.model.ImportedAdhanSound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.UUID

data class AudioImportInspectResult(
    val uri: Uri,
    val displayName: String,
    val extension: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val needsLargeWarning: Boolean
)

object AdhanAudioManager {
    private const val STORAGE_DIR = "custom_adhan"
    const val MAX_RECOMMENDED_DURATION_MS = 6L * 60L * 1000L
    const val MAX_RECOMMENDED_SIZE_BYTES = 20L * 1024L * 1024L

    val SUPPORTED_EXTENSIONS = setOf("mp3", "m4a", "aac", "wav", "ogg", "amr", "3gp")
    private val PRIORITY_FOLDER_KEYWORDS = listOf("recordings", "voice recorder", "music", "download")

    fun getStorageDir(context: Context): File {
        return File(context.filesDir, STORAGE_DIR).apply { if (!exists()) mkdirs() }
    }

    fun getSoundFile(context: Context, fileName: String): File? {
        if (fileName.isBlank() || fileName.contains("/") || fileName.contains("\\") || fileName.contains("..")) {
            return null
        }
        val file = File(getStorageDir(context), fileName)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun createTempRecordingFile(context: Context): File {
        val dir = File(context.cacheDir, "adhan_recordings").apply { if (!exists()) mkdirs() }
        return File(dir, "rec_${System.currentTimeMillis()}.m4a")
    }

    suspend fun queryDeviceAudioFiles(context: Context): List<DeviceAudioFile> = withContext(Dispatchers.IO) {
        val results = mutableListOf<DeviceAudioFile>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val durIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val relIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                val bucketIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                } else -1
                @Suppress("DEPRECATION")
                val dataIdx = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val displayName = cursor.getString(nameIdx)?.trim().orEmpty()
                    if (displayName.isEmpty()) continue
                    val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    if (ext !in SUPPORTED_EXTENSIONS) continue

                    val sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    if (sizeBytes == 0L) continue
                    val durationMs = cursor.getLong(durIdx).coerceAtLeast(0L)
                    val dateAddedSec = cursor.getLong(dateIdx).coerceAtLeast(0L)

                    val rawFolder = when {
                        bucketIdx >= 0 -> cursor.getString(bucketIdx).orEmpty()
                        relIdx >= 0 -> cursor.getString(relIdx).orEmpty().trimEnd('/').substringAfterLast('/')
                        dataIdx >= 0 -> File(cursor.getString(dataIdx).orEmpty()).parentFile?.name.orEmpty()
                        else -> ""
                    }.ifBlank { "أخرى" }

                    val fullPathHint = when {
                        relIdx >= 0 -> cursor.getString(relIdx).orEmpty()
                        dataIdx >= 0 -> cursor.getString(dataIdx).orEmpty()
                        else -> rawFolder
                    }.lowercase(Locale.ROOT)

                    val isPriority = PRIORITY_FOLDER_KEYWORDS.any { kw -> fullPathHint.contains(kw) }
                    val uri = ContentUris.withAppendedId(collection, id)

                    results.add(
                        DeviceAudioFile(
                            uriString = uri.toString(),
                            displayName = displayName,
                            folderName = rawFolder,
                            durationMs = durationMs,
                            sizeBytes = sizeBytes,
                            dateAddedSec = dateAddedSec,
                            isPriorityFolder = isPriority
                        )
                    )
                }
            }
        }

        // Priority folders first, newest first within each group
        results.sortedWith(
            compareByDescending<DeviceAudioFile> { it.isPriorityFolder }
                .thenByDescending { it.dateAddedSec }
        )
    }

    suspend fun inspectUri(context: Context, uri: Uri): Result<AudioImportInspectResult> = withContext(Dispatchers.IO) {
        try {
            var displayName = ""
            var sizeBytes = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx)?.trim().orEmpty()
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                }
            }
            if (displayName.isBlank()) {
                displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "adhan_audio.mp3"
            }

            val mime = context.contentResolver.getType(uri)?.lowercase(Locale.ROOT).orEmpty()
            val extFromName = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val ext = when {
                extFromName in SUPPORTED_EXTENSIONS -> extFromName
                mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
                mime.contains("mp4") || mime.contains("m4a") -> "m4a"
                mime.contains("aac") -> "aac"
                mime.contains("wav") -> "wav"
                mime.contains("ogg") -> "ogg"
                mime.contains("amr") -> "amr"
                mime.contains("3gpp") || mime.contains("3gp") -> "3gp"
                else -> ""
            }
            if (ext.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("صيغة الملف غير مدعومة. الصيغ المقبولة: mp3, m4a, aac, wav, ogg, amr, 3gp.")
                )
            }

            val durationMs = extractDurationMs(context, uri)
            val needsWarning = durationMs > MAX_RECOMMENDED_DURATION_MS || sizeBytes > MAX_RECOMMENDED_SIZE_BYTES
            Result.success(
                AudioImportInspectResult(
                    uri = uri,
                    displayName = displayName,
                    extension = ext,
                    durationMs = durationMs,
                    sizeBytes = sizeBytes,
                    needsLargeWarning = needsWarning
                )
            )
        } catch (_: SecurityException) {
            Result.failure(SecurityException("لا توجد صلاحية لقراءة هذا الملف الصوتي."))
        } catch (_: Exception) {
            Result.failure(IllegalStateException("تعذر قراءة الملف الصوتي أو أن الملف تالف."))
        }
    }

    suspend fun importUriToPrivateStorage(
        context: Context,
        info: AudioImportInspectResult
    ): Result<ImportedAdhanSound> = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val destFile = File(getStorageDir(context), "adhan_${System.currentTimeMillis()}.${info.extension}")
        try {
            val estimatedNeeded = if (info.sizeBytes > 0L) info.sizeBytes + 512_000L else 1_024_000L
            if (getStorageDir(context).usableSpace < estimatedNeeded) {
                return@withContext Result.failure(IOException("المساحة التخزينية غير كافية لحفظ ملف الأذان."))
            }

            val input = context.contentResolver.openInputStream(info.uri)
                ?: return@withContext Result.failure(IOException("تعذر فتح الملف الصوتي المختار."))

            input.use { src ->
                FileOutputStream(destFile).use { dst ->
                    src.copyTo(dst, bufferSize = 16 * 1024)
                    dst.flush()
                }
            }

            if (destFile.length() == 0L) {
                destFile.delete()
                return@withContext Result.failure(IOException("الملف الصوتي فارغ أو غير قابل للقراءة."))
            }

            val verifiedDuration = extractDurationFromFile(destFile)
            val finalDuration = if (verifiedDuration > 0L) verifiedDuration else info.durationMs
            if (finalDuration <= 0L) {
                destFile.delete()
                return@withContext Result.failure(IOException("تعذر قراءة محتوى الملف الصوتي. تأكد من أن الملف سليم ومدعوم."))
            }

            Result.success(
                ImportedAdhanSound(
                    id = id,
                    displayName = info.displayName,
                    fileName = destFile.name,
                    durationMs = finalDuration,
                    sizeBytes = destFile.length(),
                    importedAt = System.currentTimeMillis()
                )
            )
        } catch (e: IOException) {
            destFile.delete()
            val msg = if (e.message?.contains("ENOSPC", ignoreCase = true) == true ||
                e.message?.contains("space", ignoreCase = true) == true ||
                e.message?.contains("المساحة") == true
            ) {
                "المساحة التخزينية غير كافية لحفظ ملف الأذان."
            } else {
                e.message?.takeIf { it.any { c -> c in '\u0600'..'\u06FF' } }
                    ?: "تعذر نسخ الملف الصوتي إلى ذاكرة التطبيق."
            }
            Result.failure(IOException(msg))
        } catch (_: SecurityException) {
            destFile.delete()
            Result.failure(SecurityException("لا توجد صلاحية لقراءة هذا الملف الصوتي."))
        } catch (_: Exception) {
            destFile.delete()
            Result.failure(IllegalStateException("صيغة الملف غير مدعومة أو تعذر قراءة الملف."))
        }
    }

    suspend fun saveRecordedFile(
        context: Context,
        tempFile: File,
        displayName: String
    ): Result<ImportedAdhanSound> = withContext(Dispatchers.IO) {
        if (!tempFile.exists() || tempFile.length() == 0L) {
            return@withContext Result.failure(IOException("التسجيل فارغ أو تعذر حفظه."))
        }
        val destFile = File(getStorageDir(context), "adhan_rec_${System.currentTimeMillis()}.m4a")
        return@withContext try {
            if (getStorageDir(context).usableSpace < tempFile.length() + 256_000L) {
                return@withContext Result.failure(IOException("المساحة التخزينية غير كافية لحفظ التسجيل."))
            }
            tempFile.copyTo(destFile, overwrite = true)
            tempFile.delete()
            val dur = extractDurationFromFile(destFile)
            val cleanName = displayName.trim().ifBlank { "تسجيل أذان مخصّص" }
            Result.success(
                ImportedAdhanSound(
                    id = UUID.randomUUID().toString(),
                    displayName = cleanName,
                    fileName = destFile.name,
                    durationMs = dur,
                    sizeBytes = destFile.length(),
                    importedAt = System.currentTimeMillis()
                )
            )
        } catch (_: Exception) {
            destFile.delete()
            Result.failure(IOException("تعذر حفظ التسجيل في ذاكرة التطبيق."))
        }
    }

    fun deleteImportedSound(context: Context, sound: ImportedAdhanSound) {
        runCatching {
            val file = File(getStorageDir(context), sound.fileName)
            if (file.exists()) file.delete()
        }
    }

    private fun extractDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun extractDurationFromFile(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hrs = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatSizeMb(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }
}
