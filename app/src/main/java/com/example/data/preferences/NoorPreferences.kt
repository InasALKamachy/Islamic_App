package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.noorDataStore: DataStore<Preferences> by preferencesDataStore(name = "noor_settings")

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val quranFontSizeSp: Float = 26f,
    val lastReadSurah: Int = 1,
    val lastReadAyah: Int = 1,
    val lastReadSurahName: String = "الفاتحة",
    val repeatCount: Int = 1,
    val playbackSpeed: Float = 1.0f,
    val autoContinue: Boolean = true
)

class NoorPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val QURAN_FONT_SIZE = floatPreferencesKey("quran_font_size")
        val LAST_READ_SURAH = intPreferencesKey("last_read_surah")
        val LAST_READ_AYAH = intPreferencesKey("last_read_ayah")
        val LAST_READ_SURAH_NAME = stringPreferencesKey("last_read_surah_name")
        val REPEAT_COUNT = intPreferencesKey("repeat_count")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val AUTO_CONTINUE = booleanPreferencesKey("auto_continue")
    }

    val settingsFlow: Flow<UserSettings> = context.noorDataStore.data.map { prefs ->
        UserSettings(
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            quranFontSizeSp = (prefs[Keys.QURAN_FONT_SIZE] ?: 26f).coerceIn(18f, 42f),
            lastReadSurah = prefs[Keys.LAST_READ_SURAH] ?: 1,
            lastReadAyah = prefs[Keys.LAST_READ_AYAH] ?: 1,
            lastReadSurahName = prefs[Keys.LAST_READ_SURAH_NAME] ?: "الفاتحة",
            repeatCount = (prefs[Keys.REPEAT_COUNT] ?: 1).coerceIn(1, 10),
            playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            autoContinue = prefs[Keys.AUTO_CONTINUE] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.noorDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setQuranFontSize(sizeSp: Float) {
        context.noorDataStore.edit { it[Keys.QURAN_FONT_SIZE] = sizeSp.coerceIn(18f, 42f) }
    }

    suspend fun setLastRead(surahNumber: Int, ayahNumber: Int, surahName: String) {
        context.noorDataStore.edit {
            it[Keys.LAST_READ_SURAH] = surahNumber
            it[Keys.LAST_READ_AYAH] = ayahNumber
            it[Keys.LAST_READ_SURAH_NAME] = surahName
        }
    }

    suspend fun setRepeatCount(count: Int) {
        context.noorDataStore.edit { it[Keys.REPEAT_COUNT] = count.coerceIn(1, 10) }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.noorDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setAutoContinue(enabled: Boolean) {
        context.noorDataStore.edit { it[Keys.AUTO_CONTINUE] = enabled }
    }
}
