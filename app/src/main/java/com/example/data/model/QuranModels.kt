package com.example.data.model

import com.squareup.moshi.JsonClass

enum class RevelationType {
    MECCAN,
    MEDINAN
}

data class SurahMeta(
    val number: Int,
    val nameArabic: String,
    val nameSimple: String,
    val ayahCount: Int,
    val revelationType: RevelationType,
    val juzStart: Int
)

data class DailyAyah(
    val surahNumber: Int,
    val ayahNumber: Int,
    val surahName: String,
    val textUthmani: String
)

enum class ThemeMode(val key: String) {
    SYSTEM("SYSTEM"),
    LIGHT("LIGHT"),
    DARK("DARK");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

@JsonClass(generateAdapter = true)
data class SurahDetailResponse(
    val code: Int,
    val status: String,
    val data: SurahDetailData
)

@JsonClass(generateAdapter = true)
data class SurahDetailData(
    val number: Int,
    val name: String,
    val englishName: String,
    val revelationType: String,
    val numberOfAyahs: Int,
    val ayahs: List<ApiAyah>
)

@JsonClass(generateAdapter = true)
data class ApiAyah(
    val number: Int,
    val text: String,
    val numberInSurah: Int,
    val juz: Int,
    val page: Int
)
