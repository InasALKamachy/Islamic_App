package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_surahs")
data class CachedSurahEntity(
    @PrimaryKey val number: Int,
    val nameArabic: String,
    val numberOfAyahs: Int,
    val cachedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cached_ayahs",
    primaryKeys = ["surahNumber", "numberInSurah"]
)
data class CachedAyahEntity(
    val surahNumber: Int,
    val numberInSurah: Int,
    val globalNumber: Int,
    val text: String,
    val juz: Int,
    val page: Int
)

@Entity(
    tableName = "bookmarks",
    primaryKeys = ["surahNumber", "ayahNumber"]
)
data class BookmarkEntity(
    val surahNumber: Int,
    val ayahNumber: Int,
    val surahName: String,
    val ayahSnippet: String,
    val createdAt: Long = System.currentTimeMillis()
)
