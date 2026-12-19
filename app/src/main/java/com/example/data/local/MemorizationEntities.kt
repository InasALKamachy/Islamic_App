package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "memorization_plans")
data class MemorizationPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val surahNumber: Int,
    val surahName: String,
    val startAyah: Int,
    val endAyah: Int,
    val totalDays: Int,
    val minutesPerDay: Int,
    val createdAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = true
)

@Entity(tableName = "memorization_tasks")
data class MemorizationTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val planId: Long,
    val dayNumber: Int,
    val surahNumber: Int,
    val surahName: String,
    val newStartAyah: Int,
    val newEndAyah: Int,
    val reviewStartAyah: Int? = null,
    val reviewEndAyah: Int? = null,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null
)

@Entity(tableName = "recitation_results")
data class RecitationResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val planId: Long? = null,
    val surahNumber: Int,
    val surahName: String,
    val fromAyah: Int,
    val toAyah: Int,
    val accuracyPercent: Int,
    val correctWords: Int,
    val totalWords: Int,
    val recordedAt: Long = System.currentTimeMillis()
)
