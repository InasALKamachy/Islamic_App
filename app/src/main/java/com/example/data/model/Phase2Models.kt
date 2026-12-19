package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class PrayerKey(
    val id: String,
    val arabicName: String,
    val isReminderEligible: Boolean
) {
    FAJR("fajr", "الفجر", true),
    SUNRISE("sunrise", "الشروق", false),
    DHUHR("dhuhr", "الظهر", true),
    ASR("asr", "العصر", true),
    MAGHRIB("maghrib", "المغرب", true),
    ISHA("isha", "العشاء", true)
}

data class PrayerTimeEntry(
    val key: PrayerKey,
    val time24: String, // e.g. "05:12"
    val reminderEnabled: Boolean = false,
    val minutesBefore: Int = 0
)

data class PrayerSchedule(
    val locationLabel: String,
    val latitude: Double,
    val longitude: Double,
    val methodId: Int,
    val dateReadable: String,
    val hijriReadable: String,
    val entries: List<PrayerTimeEntry>,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class PrayerCalculationMethod(
    val id: Int,
    val arabicName: String
)

object CalculationMethods {
    val all: List<PrayerCalculationMethod> = listOf(
        PrayerCalculationMethod(4, "أم القرى — مكة المكرمة"),
        PrayerCalculationMethod(3, "رابطة العالم الإسلامي"),
        PrayerCalculationMethod(5, "الهيئة المصرية العامة للمساحة"),
        PrayerCalculationMethod(2, "الجمعية الإسلامية لأمريكا الشمالية (ISNA)"),
        PrayerCalculationMethod(1, "جامعة العلوم الإسلامية — كراتشي"),
        PrayerCalculationMethod(12, "الاتحاد الإسلامي في فرنسا"),
        PrayerCalculationMethod(13, "رئاسة الشؤون الدينية — تركيا")
    )

    fun nameFor(id: Int): String =
        all.firstOrNull { it.id == id }?.arabicName ?: "أم القرى — مكة المكرمة"
}

data class CitySearchResult(
    val displayName: String,
    val shortName: String,
    val latitude: Double,
    val longitude: Double
)

data class DhikrItem(
    val id: String,
    val title: String,
    val text: String,
    val repeatCount: Int,
    val virtue: String?,
    val source: String
)

data class NearbyMosque(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double,
    val address: String?
)

// Moshi DTOs for Aladhan & Nominatim
@JsonClass(generateAdapter = true)
data class AladhanTimingsResponse(
    val code: Int,
    val status: String,
    val data: AladhanTimingsData
)

@JsonClass(generateAdapter = true)
data class AladhanTimingsData(
    val timings: Map<String, String>,
    val date: AladhanDate
)

@JsonClass(generateAdapter = true)
data class AladhanDate(
    val readable: String,
    val hijri: AladhanHijriDate
)

@JsonClass(generateAdapter = true)
data class AladhanHijriDate(
    val day: String,
    val year: String,
    val month: AladhanHijriMonth
)

@JsonClass(generateAdapter = true)
data class AladhanHijriMonth(
    val ar: String
)

@JsonClass(generateAdapter = true)
data class AladhanQiblaResponse(
    val code: Int,
    val status: String,
    val data: AladhanQiblaData
)

@JsonClass(generateAdapter = true)
data class AladhanQiblaData(
    val latitude: Double,
    val longitude: Double,
    val direction: Double
)

@JsonClass(generateAdapter = true)
data class NominatimPlaceDto(
    @Json(name = "display_name") val displayName: String,
    val name: String? = null,
    val lat: String,
    val lon: String
)
