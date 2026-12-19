package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ImportedAdhanSound
import com.example.data.model.PrayerAlertMode
import com.example.data.model.PrayerKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.prayerDataStore: DataStore<Preferences> by preferencesDataStore(name = "noor_prayer_settings")

data class PrayerReminderConfig(
    val enabled: Boolean = false,
    val minutesBefore: Int = 0,
    val alertMode: PrayerAlertMode = PrayerAlertMode.SHORT_ALERT,
    val customSoundId: String? = null
)

data class SavedPrayerState(
    val hasLocation: Boolean = false,
    val latitude: Double = 21.4225,
    val longitude: Double = 39.8262,
    val locationLabel: String = "",
    val calculationMethodId: Int = 4,
    val useAdhanSound: Boolean = true,
    val qiblaBearing: Double? = null,
    val importedSounds: List<ImportedAdhanSound> = emptyList(),
    val defaultAdhanSoundId: String? = null,
    val reminders: Map<PrayerKey, PrayerReminderConfig> = PrayerKey.entries
        .filter { it.isReminderEligible }
        .associateWith { PrayerReminderConfig() },
    val cachedTimings: Map<PrayerKey, String> = emptyMap(),
    val cachedDateReadable: String = "",
    val cachedHijriReadable: String = ""
)

class PrayerPreferences(private val context: Context) {

    private object Keys {
        val HAS_LOCATION = booleanPreferencesKey("has_location")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val LOCATION_LABEL = stringPreferencesKey("location_label")
        val CALC_METHOD = intPreferencesKey("calc_method")
        val USE_ADHAN_SOUND = booleanPreferencesKey("use_adhan_sound")
        val QIBLA_BEARING = doublePreferencesKey("qibla_bearing")
        val HAS_QIBLA = booleanPreferencesKey("has_qibla")
        val CACHED_DATE = stringPreferencesKey("cached_date")
        val CACHED_HIJRI = stringPreferencesKey("cached_hijri")
        val IMPORTED_SOUNDS_JSON = stringPreferencesKey("imported_adhan_sounds_json")
        val DEFAULT_ADHAN_SOUND_ID = stringPreferencesKey("default_adhan_sound_id")

        fun reminderEnabled(key: PrayerKey) = booleanPreferencesKey("rem_enabled_${key.id}")
        fun reminderMinutes(key: PrayerKey) = intPreferencesKey("rem_min_${key.id}")
        fun reminderAlertMode(key: PrayerKey) = stringPreferencesKey("rem_alert_mode_${key.id}")
        fun reminderSoundId(key: PrayerKey) = stringPreferencesKey("rem_sound_id_${key.id}")
        fun cachedTime(key: PrayerKey) = stringPreferencesKey("time_${key.id}")
    }

    val stateFlow: Flow<SavedPrayerState> = context.prayerDataStore.data.map { prefs ->
        val useAdhanDefault = prefs[Keys.USE_ADHAN_SOUND] ?: true
        val reminders = PrayerKey.entries
            .filter { it.isReminderEligible }
            .associateWith { key ->
                val rawMode = prefs[Keys.reminderAlertMode(key)]
                val mode = if (rawMode != null) {
                    PrayerAlertMode.fromId(rawMode)
                } else {
                    if (useAdhanDefault) PrayerAlertMode.SHORT_ALERT else PrayerAlertMode.NOTIFY_ONLY
                }
                PrayerReminderConfig(
                    enabled = prefs[Keys.reminderEnabled(key)] ?: false,
                    minutesBefore = (prefs[Keys.reminderMinutes(key)] ?: 0).coerceIn(0, 60),
                    alertMode = mode,
                    customSoundId = prefs[Keys.reminderSoundId(key)]?.takeIf { it.isNotBlank() }
                )
            }
        val cachedTimings = buildMap {
            PrayerKey.entries.forEach { key ->
                val value = prefs[Keys.cachedTime(key)]
                if (!value.isNullOrBlank()) put(key, value)
            }
        }
        SavedPrayerState(
            hasLocation = prefs[Keys.HAS_LOCATION] ?: false,
            latitude = prefs[Keys.LATITUDE] ?: 21.4225,
            longitude = prefs[Keys.LONGITUDE] ?: 39.8262,
            locationLabel = prefs[Keys.LOCATION_LABEL] ?: "",
            calculationMethodId = prefs[Keys.CALC_METHOD] ?: 4,
            useAdhanSound = useAdhanDefault,
            qiblaBearing = if (prefs[Keys.HAS_QIBLA] == true) prefs[Keys.QIBLA_BEARING] else null,
            importedSounds = parseImportedSounds(prefs[Keys.IMPORTED_SOUNDS_JSON]),
            defaultAdhanSoundId = prefs[Keys.DEFAULT_ADHAN_SOUND_ID]?.takeIf { it.isNotBlank() },
            reminders = reminders,
            cachedTimings = cachedTimings,
            cachedDateReadable = prefs[Keys.CACHED_DATE] ?: "",
            cachedHijriReadable = prefs[Keys.CACHED_HIJRI] ?: ""
        )
    }

    suspend fun saveLocation(lat: Double, lng: Double, label: String) {
        context.prayerDataStore.edit {
            it[Keys.HAS_LOCATION] = true
            it[Keys.LATITUDE] = lat
            it[Keys.LONGITUDE] = lng
            it[Keys.LOCATION_LABEL] = label
        }
    }

    suspend fun saveCalculationMethod(methodId: Int) {
        context.prayerDataStore.edit { it[Keys.CALC_METHOD] = methodId }
    }

    suspend fun saveUseAdhanSound(useAdhan: Boolean) {
        context.prayerDataStore.edit { it[Keys.USE_ADHAN_SOUND] = useAdhan }
    }

    suspend fun saveQiblaBearing(bearing: Double) {
        context.prayerDataStore.edit {
            it[Keys.HAS_QIBLA] = true
            it[Keys.QIBLA_BEARING] = bearing
        }
    }

    suspend fun saveReminder(
        key: PrayerKey,
        enabled: Boolean,
        minutesBefore: Int,
        alertMode: PrayerAlertMode? = null,
        customSoundId: String? = null,
        updateSound: Boolean = false
    ) {
        context.prayerDataStore.edit {
            it[Keys.reminderEnabled(key)] = enabled
            it[Keys.reminderMinutes(key)] = minutesBefore.coerceIn(0, 60)
            if (alertMode != null) {
                it[Keys.reminderAlertMode(key)] = alertMode.id
            }
            if (updateSound) {
                if (customSoundId.isNullOrBlank()) {
                    it.remove(Keys.reminderSoundId(key))
                } else {
                    it[Keys.reminderSoundId(key)] = customSoundId
                }
            }
        }
    }

    suspend fun addImportedSound(sound: ImportedAdhanSound) {
        context.prayerDataStore.edit { prefs ->
            val current = parseImportedSounds(prefs[Keys.IMPORTED_SOUNDS_JSON]).toMutableList()
            current.add(0, sound)
            prefs[Keys.IMPORTED_SOUNDS_JSON] = encodeImportedSounds(current)
        }
    }

    suspend fun removeImportedSound(soundId: String) {
        context.prayerDataStore.edit { prefs ->
            val remaining = parseImportedSounds(prefs[Keys.IMPORTED_SOUNDS_JSON])
                .filterNot { it.id == soundId }
            prefs[Keys.IMPORTED_SOUNDS_JSON] = encodeImportedSounds(remaining)
            if (prefs[Keys.DEFAULT_ADHAN_SOUND_ID] == soundId) {
                prefs.remove(Keys.DEFAULT_ADHAN_SOUND_ID)
            }
            PrayerKey.entries.filter { it.isReminderEligible }.forEach { key ->
                if (prefs[Keys.reminderSoundId(key)] == soundId) {
                    prefs.remove(Keys.reminderSoundId(key))
                }
            }
        }
    }

    suspend fun applySoundToAllPrayers(soundId: String?) {
        context.prayerDataStore.edit { prefs ->
            if (soundId.isNullOrBlank()) {
                prefs.remove(Keys.DEFAULT_ADHAN_SOUND_ID)
            } else {
                prefs[Keys.DEFAULT_ADHAN_SOUND_ID] = soundId
            }
            prefs[Keys.USE_ADHAN_SOUND] = true
            PrayerKey.entries.filter { it.isReminderEligible }.forEach { key ->
                prefs[Keys.reminderAlertMode(key)] = PrayerAlertMode.FULL_ADHAN.id
                if (soundId.isNullOrBlank()) {
                    prefs.remove(Keys.reminderSoundId(key))
                } else {
                    prefs[Keys.reminderSoundId(key)] = soundId
                }
            }
        }
    }

    suspend fun saveCachedSchedule(
        timings: Map<PrayerKey, String>,
        dateReadable: String,
        hijriReadable: String
    ) {
        context.prayerDataStore.edit { prefs ->
            timings.forEach { (key, time) ->
                prefs[Keys.cachedTime(key)] = time
            }
            prefs[Keys.CACHED_DATE] = dateReadable
            prefs[Keys.CACHED_HIJRI] = hijriReadable
        }
    }

    private fun parseImportedSounds(raw: String?): List<ImportedAdhanSound> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val name = o.optString("displayName")
                    val fileName = o.optString("fileName")
                    if (id.isNotBlank() && fileName.isNotBlank()) {
                        add(
                            ImportedAdhanSound(
                                id = id,
                                displayName = name,
                                fileName = fileName,
                                durationMs = o.optLong("durationMs", 0L),
                                sizeBytes = o.optLong("sizeBytes", 0L),
                                importedAt = o.optLong("importedAt", 0L)
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeImportedSounds(list: List<ImportedAdhanSound>): String {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("displayName", s.displayName)
                    put("fileName", s.fileName)
                    put("durationMs", s.durationMs)
                    put("sizeBytes", s.sizeBytes)
                    put("importedAt", s.importedAt)
                }
            )
        }
        return arr.toString()
    }
}
