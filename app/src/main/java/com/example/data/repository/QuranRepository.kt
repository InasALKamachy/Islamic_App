package com.example.data.repository

import com.example.data.local.BookmarkEntity
import com.example.data.local.CachedAyahEntity
import com.example.data.local.CachedSurahEntity
import com.example.data.local.QuranDao
import com.example.data.model.DailyAyah
import com.example.data.model.SurahCatalog
import com.example.data.model.SurahMeta
import com.example.data.remote.AlQuranApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class QuranRepository(
    private val dao: QuranDao,
    private val api: AlQuranApi
) {
    val allSurahs: List<SurahMeta> = SurahCatalog.allSurahs
    val quickSurahs: List<SurahMeta> = SurahCatalog.quickSurahs

    val cachedSurahNumbers: Flow<Set<Int>> = dao.observeCachedSurahNumbers().map { it.toSet() }
    val allBookmarks: Flow<List<BookmarkEntity>> = dao.observeAllBookmarks()

    fun getDailyAyah(): DailyAyah = SurahCatalog.getDailyAyah()

    fun getSurahMeta(surahNumber: Int): SurahMeta? = SurahCatalog.getByNumber(surahNumber)

    fun observeBookmarkedAyahNumbers(surahNumber: Int): Flow<Set<Int>> =
        dao.observeBookmarkedAyahNumbers(surahNumber).map { it.toSet() }

    suspend fun getSurahAyahs(
        surahNumber: Int,
        forceRefresh: Boolean = false
    ): Result<List<CachedAyahEntity>> = withContext(Dispatchers.IO) {
        try {
            if (!forceRefresh) {
                val cached = dao.getAyahsForSurah(surahNumber)
                if (cached.isNotEmpty()) {
                    return@withContext Result.success(cached)
                }
            }
            val response = api.getSurahUthmani(surahNumber)
            val data = response.data
            val entities = data.ayahs.map { apiAyah ->
                CachedAyahEntity(
                    surahNumber = data.number,
                    numberInSurah = apiAyah.numberInSurah,
                    globalNumber = apiAyah.number,
                    text = SurahCatalog.stripLeadingBismillahIfNeeded(
                        surahNumber = data.number,
                        ayahNumber = apiAyah.numberInSurah,
                        text = apiAyah.text
                    ),
                    juz = apiAyah.juz,
                    page = apiAyah.page
                )
            }
            dao.clearAyahsForSurah(surahNumber)
            dao.upsertSurah(
                CachedSurahEntity(
                    number = data.number,
                    nameArabic = data.name,
                    numberOfAyahs = data.numberOfAyahs,
                    cachedAt = System.currentTimeMillis()
                )
            )
            dao.upsertAyahs(entities)
            Result.success(entities)
        } catch (e: Exception) {
            // If refresh failed, try falling back to cached copy if available.
            val fallback = dao.getAyahsForSurah(surahNumber)
            if (fallback.isNotEmpty()) {
                Result.success(fallback)
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun toggleBookmark(
        surahNumber: Int,
        ayahNumber: Int,
        surahName: String,
        ayahText: String
    ): Boolean = withContext(Dispatchers.IO) {
        val exists = dao.isBookmarked(surahNumber, ayahNumber)
        if (exists) {
            dao.deleteBookmark(surahNumber, ayahNumber)
            false
        } else {
            val snippet = if (ayahText.length > 90) ayahText.take(90) + "…" else ayahText
            dao.insertBookmark(
                BookmarkEntity(
                    surahNumber = surahNumber,
                    ayahNumber = ayahNumber,
                    surahName = surahName,
                    ayahSnippet = snippet
                )
            )
            true
        }
    }

    suspend fun deleteBookmark(surahNumber: Int, ayahNumber: Int) = withContext(Dispatchers.IO) {
        dao.deleteBookmark(surahNumber, ayahNumber)
    }

    fun buildAudioUrl(surahNumber: Int, ayahNumber: Int): String {
        val sss = surahNumber.toString().padStart(3, '0')
        val aaa = ayahNumber.toString().padStart(3, '0')
        return "https://everyayah.com/data/AbdulSamad_64kbps_QuranExplorer.Com/$sss$aaa.mp3"
    }
}
