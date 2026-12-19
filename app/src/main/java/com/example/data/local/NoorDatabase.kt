package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CachedSurahEntity::class,
        CachedAyahEntity::class,
        BookmarkEntity::class,
        MemorizationPlanEntity::class,
        MemorizationTaskEntity::class,
        RecitationResultEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class NoorDatabase : RoomDatabase() {
    abstract fun quranDao(): QuranDao
    abstract fun memorizationDao(): MemorizationDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `memorization_plans` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `surahNumber` INTEGER NOT NULL,
                        `surahName` TEXT NOT NULL,
                        `startAyah` INTEGER NOT NULL,
                        `endAyah` INTEGER NOT NULL,
                        `totalDays` INTEGER NOT NULL,
                        `minutesPerDay` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `memorization_tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `planId` INTEGER NOT NULL,
                        `dayNumber` INTEGER NOT NULL,
                        `surahNumber` INTEGER NOT NULL,
                        `surahName` TEXT NOT NULL,
                        `newStartAyah` INTEGER NOT NULL,
                        `newEndAyah` INTEGER NOT NULL,
                        `reviewStartAyah` INTEGER,
                        `reviewEndAyah` INTEGER,
                        `isCompleted` INTEGER NOT NULL,
                        `completedAt` INTEGER
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recitation_results` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `planId` INTEGER,
                        `surahNumber` INTEGER NOT NULL,
                        `surahName` TEXT NOT NULL,
                        `fromAyah` INTEGER NOT NULL,
                        `toAyah` INTEGER NOT NULL,
                        `accuracyPercent` INTEGER NOT NULL,
                        `correctWords` INTEGER NOT NULL,
                        `totalWords` INTEGER NOT NULL,
                        `recordedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: NoorDatabase? = null

        fun getInstance(context: Context): NoorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NoorDatabase::class.java,
                    "noor_database.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
