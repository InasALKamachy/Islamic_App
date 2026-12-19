package com.example.data.model

enum class PrayerAlertMode(val id: String, val arabicLabel: String) {
    FULL_ADHAN("full_adhan", "أذان كامل"),
    SHORT_ALERT("short_alert", "تنبيه قصير"),
    NOTIFY_ONLY("notify_only", "إشعار فقط"),
    VIBRATE_ONLY("vibrate_only", "اهتزاز فقط");

    companion object {
        fun fromId(id: String?): PrayerAlertMode =
            entries.firstOrNull { it.id == id } ?: SHORT_ALERT
    }
}

data class ImportedAdhanSound(
    val id: String,
    val displayName: String,
    val fileName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val importedAt: Long
)

data class DeviceAudioFile(
    val uriString: String,
    val displayName: String,
    val folderName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val isPriorityFolder: Boolean
)
