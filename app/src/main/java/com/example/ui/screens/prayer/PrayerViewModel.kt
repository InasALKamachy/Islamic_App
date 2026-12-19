package com.example.ui.screens.prayer

import android.annotation.SuppressLint
import android.app.Application
import android.location.Geocoder
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AdhanAudioManager
import com.example.data.model.CitySearchResult
import com.example.data.model.ImportedAdhanSound
import com.example.data.model.NearbyMosque
import com.example.data.model.PrayerAlertMode
import com.example.data.model.PrayerKey
import com.example.data.preferences.PrayerPreferences
import com.example.data.preferences.SavedPrayerState
import com.example.data.remote.NetworkModule
import com.example.data.repository.PrayerMosqueRepository
import com.example.notifications.PrayerAlarmScheduler
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

data class NextPrayerCountdown(
    val key: PrayerKey,
    val time24: String,
    val remainingHours: Long,
    val remainingMinutes: Long,
    val remainingSeconds: Long
)

data class MosqueUiState(
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val mosques: List<NearbyMosque> = emptyList(),
    val radiusMetersUsed: Int = 2000,
    val serverUsed: String = "none",
    val httpStatusOrError: String = "لم يُجرَ البحث بعد",
    val loadedForCoords: String? = null
)

data class PrayerUiState(
    val isLoadingTimings: Boolean = false,
    val isLocatingGps: Boolean = false,
    val locationSource: String = "none",
    val timingsError: String? = null,
    val locationUnavailableError: String? = null,
    val cityQuery: String = "",
    val isSearchingCities: Boolean = false,
    val cityResults: List<CitySearchResult> = emptyList(),
    val citySearchError: String? = null,
    val nextPrayer: NextPrayerCountdown? = null
)

class PrayerViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PrayerPreferences(application)
    private val repository = PrayerMosqueRepository(
        aladhanApi = NetworkModule.aladhanApi,
        nominatimApi = NetworkModule.nominatimApi,
        okHttpClient = NetworkModule.okHttpClient
    )

    val savedState: StateFlow<SavedPrayerState> = prefs.stateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SavedPrayerState()
    )

    private val _uiState = MutableStateFlow(PrayerUiState())
    val uiState: StateFlow<PrayerUiState> = _uiState.asStateFlow()

    private val _mosqueState = MutableStateFlow(MosqueUiState())
    val mosqueState: StateFlow<MosqueUiState> = _mosqueState.asStateFlow()

    init {
        PrayerAlarmScheduler.ensureNotificationChannels(application)

        // Live 1-second countdown ticker for Home & Prayer screen
        viewModelScope.launch {
            while (isActive) {
                val timings = savedState.value.cachedTimings
                _uiState.update { it.copy(nextPrayer = computeNextPrayer(timings)) }
                delay(1000L)
            }
        }

        // Refresh timings on launch if user already picked a location
        viewModelScope.launch {
            val saved = prefs.stateFlow.first()
            if (saved.hasLocation) {
                _uiState.update { it.copy(locationSource = "cache") }
                refreshTimingsAndQibla(
                    lat = saved.latitude,
                    lng = saved.longitude,
                    label = saved.locationLabel,
                    methodId = saved.calculationMethodId
                )
            }
        }
    }

    fun markLocationPermissionDenied() {
        _uiState.update {
            it.copy(
                isLocatingGps = false,
                locationUnavailableError = "لم يتم منح إذن الموقع. فعّله من الإعدادات لعرض المواقيت الدقيقة."
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun useDeviceLocation() {
        val context = getApplication<Application>()
        _uiState.update {
            it.copy(
                isLocatingGps = true,
                timingsError = null,
                locationUnavailableError = null
            )
        }

        val client = LocationServices.getFusedLocationProviderClient(context)

        // Reuse last known location immediately while requesting a fresh fix
        var reusedLastKnown = false
        client.lastLocation.addOnSuccessListener { cached ->
            if (cached != null) {
                reusedLastKnown = true
                _uiState.update { state ->
                    state.copy(
                        locationSource = if (state.locationSource == "GPS") "GPS" else "cache"
                    )
                }
                viewModelScope.launch {
                    val existing = savedState.value
                    val label = resolveCityName(context, cached.latitude, cached.longitude)
                    // Avoid double-refresh if coordinates haven't meaningfully changed and we already have cached timings
                    val moved = !existing.hasLocation ||
                        kotlin.math.abs(existing.latitude - cached.latitude) > 0.005 ||
                        kotlin.math.abs(existing.longitude - cached.longitude) > 0.005
                    if (moved || existing.cachedTimings.isEmpty()) {
                        selectLocation(cached.latitude, cached.longitude, label)
                    }
                }
            }
        }

        val cts = CancellationTokenSource()
        client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
            .addOnSuccessListener { location ->
                if (location != null) {
                    _uiState.update { it.copy(locationSource = "GPS") }
                    viewModelScope.launch {
                        val existing = savedState.value
                        val label = resolveCityName(context, location.latitude, location.longitude)
                        val moved = !existing.hasLocation ||
                            kotlin.math.abs(existing.latitude - location.latitude) > 0.003 ||
                            kotlin.math.abs(existing.longitude - location.longitude) > 0.003
                        if (moved || existing.cachedTimings.isEmpty()) {
                            selectLocation(location.latitude, location.longitude, label)
                        }
                        _uiState.update {
                            it.copy(
                                isLocatingGps = false,
                                locationUnavailableError = null
                            )
                        }
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLocatingGps = false,
                            locationUnavailableError = if (!reusedLastKnown && !savedState.value.hasLocation) {
                                "تعذر تحديد موقعك. فعّل خدمة الموقع وأعد المحاولة."
                            } else null
                        )
                    }
                }
            }
            .addOnFailureListener {
                _uiState.update {
                    it.copy(
                        isLocatingGps = false,
                        locationUnavailableError = if (!reusedLastKnown && !savedState.value.hasLocation) {
                            "تعذر تحديد موقعك. فعّل خدمة الموقع وأعد المحاولة."
                        } else null
                    )
                }
            }
    }

    private suspend fun resolveCityName(context: Application, lat: Double, lng: Double): String =
        withContext(Dispatchers.IO) {
            try {
                @Suppress("DEPRECATION")
                val addresses = Geocoder(context, Locale("ar")).getFromLocation(lat, lng, 1)
                val addr = addresses?.firstOrNull()
                listOfNotNull(
                    addr?.locality ?: addr?.subAdminArea,
                    addr?.countryName
                ).joinToString("، ").ifBlank {
                    "%.2f, %.2f".format(lat, lng)
                }
            } catch (_: Exception) {
                "%.2f, %.2f".format(lat, lng)
            }
        }

    fun updateCityQuery(query: String) {
        _uiState.update { it.copy(cityQuery = query, citySearchError = null) }
    }

    fun searchCities() {
        val query = _uiState.value.cityQuery.trim()
        if (query.length < 2) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingCities = true, citySearchError = null) }
            repository.searchCities(query).fold(
                onSuccess = { results ->
                    _uiState.update {
                        it.copy(
                            isSearchingCities = false,
                            cityResults = results,
                            citySearchError = if (results.isEmpty()) "لم يتم العثور على مدينة مطابقة." else null
                        )
                    }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            isSearchingCities = false,
                            citySearchError = "تعذر البحث عن المدينة. تحقق من الاتصال وحاول مجدداً."
                        )
                    }
                }
            )
        }
    }

    fun clearCityResults() {
        _uiState.update { it.copy(cityResults = emptyList(), citySearchError = null, cityQuery = "") }
    }

    fun selectLocation(lat: Double, lng: Double, label: String) {
        viewModelScope.launch {
            val methodId = savedState.value.calculationMethodId
            prefs.saveLocation(lat, lng, label)
            refreshTimingsAndQibla(lat, lng, label, methodId)
        }
    }

    fun selectCalculationMethod(methodId: Int) {
        viewModelScope.launch {
            prefs.saveCalculationMethod(methodId)
            val saved = savedState.value
            if (saved.hasLocation) {
                refreshTimingsAndQibla(saved.latitude, saved.longitude, saved.locationLabel, methodId)
            }
        }
    }

    fun retryTimings() {
        val saved = savedState.value
        if (saved.hasLocation) {
            refreshTimingsAndQibla(
                saved.latitude,
                saved.longitude,
                saved.locationLabel,
                saved.calculationMethodId
            )
        } else {
            useDeviceLocation()
        }
    }

    private fun refreshTimingsAndQibla(
        lat: Double,
        lng: Double,
        label: String,
        methodId: Int
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTimings = true, timingsError = null) }
            val result = repository.fetchPrayerSchedule(lat, lng, label, methodId)
            result.fold(
                onSuccess = { schedule ->
                    val map = schedule.entries.associate { it.key to it.time24 }
                    prefs.saveCachedSchedule(map, schedule.dateReadable, schedule.hijriReadable)
                    val latest = prefs.stateFlow.first()
                    PrayerAlarmScheduler.rescheduleAll(getApplication(), latest)
                    _uiState.update {
                        it.copy(
                            isLoadingTimings = false,
                            timingsError = null,
                            nextPrayer = computeNextPrayer(map)
                        )
                    }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            isLoadingTimings = false,
                            timingsError = "تعذر تحميل مواقيت الصلاة. تحقق من الاتصال وحاول مجدداً."
                        )
                    }
                }
            )
        }
        viewModelScope.launch {
            repository.fetchQiblaBearing(lat, lng).onSuccess { bearing ->
                prefs.saveQiblaBearing(bearing)
            }
        }
    }

    fun setPrayerReminder(
        key: PrayerKey,
        enabled: Boolean,
        minutesBefore: Int,
        alertMode: PrayerAlertMode? = null,
        customSoundId: String? = null,
        updateSound: Boolean = false
    ) {
        viewModelScope.launch {
            prefs.saveReminder(
                key = key,
                enabled = enabled,
                minutesBefore = minutesBefore,
                alertMode = alertMode,
                customSoundId = customSoundId,
                updateSound = updateSound
            )
            val latest = prefs.stateFlow.first()
            PrayerAlarmScheduler.rescheduleAll(getApplication(), latest)
        }
    }

    fun addImportedAdhanSound(sound: ImportedAdhanSound) {
        viewModelScope.launch {
            prefs.addImportedSound(sound)
        }
    }

    fun deleteImportedAdhanSound(sound: ImportedAdhanSound) {
        viewModelScope.launch {
            AdhanAudioManager.deleteImportedSound(getApplication(), sound)
            prefs.removeImportedSound(sound.id)
            val latest = prefs.stateFlow.first()
            PrayerAlarmScheduler.rescheduleAll(getApplication(), latest)
        }
    }

    fun applyAdhanSoundToAllPrayers(soundId: String?) {
        viewModelScope.launch {
            prefs.applySoundToAllPrayers(soundId)
            val latest = prefs.stateFlow.first()
            PrayerAlarmScheduler.rescheduleAll(getApplication(), latest)
        }
    }

    fun setUseAdhanSound(enabled: Boolean) {
        viewModelScope.launch {
            prefs.saveUseAdhanSound(enabled)
            val latest = prefs.stateFlow.first()
            PrayerAlarmScheduler.rescheduleAll(getApplication(), latest)
        }
    }

    fun loadNearbyMosques(force: Boolean = false) {
        val saved = savedState.value
        if (!saved.hasLocation) return
        val coordsKey = "${"%.3f".format(saved.latitude)}_${"%.3f".format(saved.longitude)}"
        if (!force && _mosqueState.value.loadedForCoords == coordsKey && _mosqueState.value.hasSearched) {
            return
        }
        viewModelScope.launch {
            _mosqueState.update { it.copy(isLoading = true) }
            val res = repository.fetchNearestMosques(saved.latitude, saved.longitude)
            _mosqueState.update {
                it.copy(
                    isLoading = false,
                    hasSearched = true,
                    mosques = res.mosques,
                    radiusMetersUsed = res.radiusMetersUsed,
                    serverUsed = res.serverUsed,
                    httpStatusOrError = res.httpStatusOrError,
                    loadedForCoords = coordsKey
                )
            }
        }
    }

    private fun computeNextPrayer(timings: Map<PrayerKey, String>): NextPrayerCountdown? {
        if (timings.isEmpty()) return null
        val ordered = listOf(
            PrayerKey.FAJR,
            PrayerKey.DHUHR,
            PrayerKey.ASR,
            PrayerKey.MAGHRIB,
            PrayerKey.ISHA
        )
        val now = Calendar.getInstance()
        val nowMillis = now.timeInMillis

        for (key in ordered) {
            val time24 = timings[key] ?: continue
            val parts = time24.split(":")
            if (parts.size < 2) continue
            val h = parts[0].trim().toIntOrNull() ?: continue
            val m = parts[1].trim().toIntOrNull() ?: continue
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis > nowMillis) {
                val diffSec = (cal.timeInMillis - nowMillis) / 1000L
                return NextPrayerCountdown(
                    key = key,
                    time24 = time24,
                    remainingHours = diffSec / 3600L,
                    remainingMinutes = (diffSec % 3600L) / 60L,
                    remainingSeconds = diffSec % 60L
                )
            }
        }

        // After Isha -> next is tomorrow's Fajr
        val fajr = timings[PrayerKey.FAJR] ?: return null
        val parts = fajr.split(":")
        if (parts.size < 2) return null
        val h = parts[0].trim().toIntOrNull() ?: return null
        val m = parts[1].trim().toIntOrNull() ?: return null
        val tomorrowFajr = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffSec = ((tomorrowFajr.timeInMillis - nowMillis) / 1000L).coerceAtLeast(0L)
        return NextPrayerCountdown(
            key = PrayerKey.FAJR,
            time24 = fajr,
            remainingHours = diffSec / 3600L,
            remainingMinutes = (diffSec % 3600L) / 60L,
            remainingSeconds = diffSec % 60L
        )
    }
}
