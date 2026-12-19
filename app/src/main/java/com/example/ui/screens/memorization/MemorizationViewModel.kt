package com.example.ui.screens.memorization

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CachedAyahEntity
import com.example.data.local.MemorizationPlanEntity
import com.example.data.local.MemorizationTaskEntity
import com.example.data.local.NoorDatabase
import com.example.data.local.RecitationResultEntity
import com.example.data.model.SurahCatalog
import com.example.data.model.SurahMeta
import com.example.data.remote.NetworkModule
import com.example.data.repository.QuranRepository
import com.example.domain.RecitationEvaluation
import com.example.domain.RecitationMatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

enum class PlanMode {
    BY_DAYS,
    BY_MINUTES
}

data class MemorizationUiState(
    val activePlan: MemorizationPlanEntity? = null,
    val tasks: List<MemorizationTaskEntity> = emptyList(),
    val streakDays: Int = 0,
    val savedResults: List<RecitationResultEntity> = emptyList()
) {
    val completedCount: Int get() = tasks.count { it.isCompleted }
    val progressFraction: Float
        get() = if (tasks.isEmpty()) 0f else (completedCount.toFloat() / tasks.size.toFloat()).coerceIn(0f, 1f)
    val todayTask: MemorizationTaskEntity?
        get() = tasks.firstOrNull { !it.isCompleted } ?: tasks.lastOrNull()
}

data class RecitationUiState(
    val selectedSurahNumber: Int = 1,
    val fromAyah: Int = 1,
    val toAyah: Int = 5,
    val ayahs: List<CachedAyahEntity> = emptyList(),
    val isLoadingAyahs: Boolean = false,
    val loadError: String? = null,
    val evaluation: RecitationEvaluation? = null,
    val isResultSaved: Boolean = false
) {
    val selectedSurah: SurahMeta? get() = SurahCatalog.getByNumber(selectedSurahNumber)
    val rangeAyahs: List<CachedAyahEntity>
        get() = ayahs.filter { it.numberInSurah in fromAyah..toAyah }
    val combinedExpectedText: String
        get() = rangeAyahs.joinToString(" ") { it.text.trim() }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MemorizationViewModel(application: Application) : AndroidViewModel(application) {

    private val database = NoorDatabase.getInstance(application)
    private val memoDao = database.memorizationDao()
    private val quranRepository = QuranRepository(
        dao = database.quranDao(),
        api = NetworkModule.alQuranApi
    )

    val allSurahs: List<SurahMeta> = SurahCatalog.allSurahs

    private val activePlanFlow = memoDao.observeActivePlan()
    private val tasksFlow = activePlanFlow.flatMapLatest { plan ->
        if (plan == null) flowOf(emptyList()) else memoDao.observeTasksForPlan(plan.id)
    }
    private val resultsFlow = activePlanFlow.flatMapLatest { plan ->
        if (plan == null) memoDao.observeRecentResults() else memoDao.observeResultsForPlan(plan.id)
    }
    private val completedTimestampsFlow = memoDao.observeAllCompletedTimestamps()

    val uiState: StateFlow<MemorizationUiState> = combine(
        activePlanFlow,
        tasksFlow,
        completedTimestampsFlow,
        resultsFlow
    ) { plan, tasks, timestamps, results ->
        MemorizationUiState(
            activePlan = plan,
            tasks = tasks,
            streakDays = computeStreakDays(timestamps),
            savedResults = results
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MemorizationUiState()
    )

    private val _recitationState = MutableStateFlow(RecitationUiState())
    val recitationState: StateFlow<RecitationUiState> = _recitationState.asStateFlow()

    init {
        loadAyahsForRecitation(surahNumber = 1, fromAyah = 1, toAyah = 5)
    }

    fun createPlan(
        surahNumber: Int,
        startAyah: Int,
        endAyah: Int,
        mode: PlanMode,
        value: Int
    ) {
        val surah = SurahCatalog.getByNumber(surahNumber) ?: return
        val safeStart = startAyah.coerceIn(1, surah.ayahCount)
        val safeEnd = endAyah.coerceIn(safeStart, surah.ayahCount)
        val totalAyahs = safeEnd - safeStart + 1

        val (totalDays, minutesPerDay, ayahsPerDay) = computePlanScheduleMetrics(
            totalAyahs = totalAyahs,
            mode = mode,
            value = value
        )

        val plan = MemorizationPlanEntity(
            surahNumber = surah.number,
            surahName = surah.nameSimple,
            startAyah = safeStart,
            endAyah = safeEnd,
            totalDays = totalDays,
            minutesPerDay = minutesPerDay,
            createdAt = System.currentTimeMillis(),
            isActive = true
        )

        viewModelScope.launch {
            memoDao.replaceActivePlan(plan) { planId ->
                buildDailyTasks(
                    planId = planId,
                    surah = surah,
                    startAyah = safeStart,
                    endAyah = safeEnd,
                    ayahsPerDay = ayahsPerDay
                )
            }
        }
    }

    fun editActivePlan(
        surahNumber: Int,
        startAyah: Int,
        endAyah: Int,
        mode: PlanMode,
        value: Int
    ) {
        val existing = uiState.value.activePlan ?: run {
            createPlan(surahNumber, startAyah, endAyah, mode, value)
            return
        }
        val surah = SurahCatalog.getByNumber(surahNumber) ?: return
        val safeStart = startAyah.coerceIn(1, surah.ayahCount)
        val safeEnd = endAyah.coerceIn(safeStart, surah.ayahCount)
        val totalAyahs = safeEnd - safeStart + 1

        val (totalDays, minutesPerDay, ayahsPerDay) = computePlanScheduleMetrics(
            totalAyahs = totalAyahs,
            mode = mode,
            value = value
        )

        val updatedPlan = existing.copy(
            surahNumber = surah.number,
            surahName = surah.nameSimple,
            startAyah = safeStart,
            endAyah = safeEnd,
            totalDays = totalDays,
            minutesPerDay = minutesPerDay
        )

        viewModelScope.launch {
            memoDao.updatePlanPreservingCompleted(updatedPlan) { planId, previousTasks ->
                val completedByDay = previousTasks
                    .filter { it.isCompleted }
                    .associateBy { it.dayNumber }

                val completedAyahTimestamps = mutableMapOf<Int, Long>()
                if (existing.surahNumber == surah.number) {
                    previousTasks.filter { it.isCompleted }.forEach { task ->
                        val ts = task.completedAt ?: System.currentTimeMillis()
                        for (a in task.newStartAyah..task.newEndAyah) {
                            completedAyahTimestamps[a] = ts
                        }
                    }
                }

                buildDailyTasks(
                    planId = planId,
                    surah = surah,
                    startAyah = safeStart,
                    endAyah = safeEnd,
                    ayahsPerDay = ayahsPerDay
                ).map { newTask ->
                    val allAyahsDone = existing.surahNumber == surah.number &&
                        (newTask.newStartAyah..newTask.newEndAyah).all { it in completedAyahTimestamps }
                    val sameDayDone = completedByDay[newTask.dayNumber]
                    when {
                        allAyahsDone -> {
                            val ts = completedAyahTimestamps[newTask.newEndAyah]
                                ?: completedAyahTimestamps[newTask.newStartAyah]
                                ?: System.currentTimeMillis()
                            newTask.copy(isCompleted = true, completedAt = ts)
                        }
                        existing.surahNumber != surah.number && sameDayDone != null -> {
                            newTask.copy(isCompleted = true, completedAt = sameDayDone.completedAt)
                        }
                        else -> newTask
                    }
                }
            }
        }
    }

    fun toggleTaskCompleted(task: MemorizationTaskEntity) {
        viewModelScope.launch {
            val nextDone = !task.isCompleted
            memoDao.setTaskCompleted(
                taskId = task.id,
                completed = nextDone,
                completedAt = if (nextDone) System.currentTimeMillis() else null
            )
        }
    }

    fun deleteActivePlan() {
        val planId = uiState.value.activePlan?.id ?: return
        viewModelScope.launch {
            memoDao.deletePlanWithTasks(planId)
        }
    }

    fun selectSurahAndRangeForRecitation(surahNumber: Int, fromAyah: Int = 1, toAyah: Int? = null) {
        val surah = SurahCatalog.getByNumber(surahNumber) ?: return
        val safeFrom = fromAyah.coerceIn(1, surah.ayahCount)
        val defaultTo = min(surah.ayahCount, safeFrom + 4)
        val safeTo = (toAyah ?: defaultTo).coerceIn(safeFrom, surah.ayahCount)

        val current = _recitationState.value
        if (current.selectedSurahNumber == surahNumber && current.ayahs.isNotEmpty()) {
            _recitationState.update {
                it.copy(
                    fromAyah = safeFrom,
                    toAyah = safeTo,
                    evaluation = null,
                    isResultSaved = false
                )
            }
        } else {
            loadAyahsForRecitation(surahNumber, safeFrom, safeTo)
        }
    }

    fun updateRecitationRange(fromAyah: Int, toAyah: Int) {
        val surah = _recitationState.value.selectedSurah ?: return
        val safeFrom = fromAyah.coerceIn(1, surah.ayahCount)
        val safeTo = toAyah.coerceIn(safeFrom, surah.ayahCount)
        _recitationState.update {
            it.copy(
                fromAyah = safeFrom,
                toAyah = safeTo,
                evaluation = null,
                isResultSaved = false
            )
        }
    }

    fun retryLoadRecitationAyahs() {
        val state = _recitationState.value
        loadAyahsForRecitation(state.selectedSurahNumber, state.fromAyah, state.toAyah)
    }

    private fun loadAyahsForRecitation(surahNumber: Int, fromAyah: Int, toAyah: Int) {
        val surah = SurahCatalog.getByNumber(surahNumber) ?: return
        val safeFrom = fromAyah.coerceIn(1, surah.ayahCount)
        val safeTo = toAyah.coerceIn(safeFrom, surah.ayahCount)
        viewModelScope.launch {
            _recitationState.update {
                it.copy(
                    selectedSurahNumber = surahNumber,
                    fromAyah = safeFrom,
                    toAyah = safeTo,
                    isLoadingAyahs = true,
                    loadError = null,
                    evaluation = null,
                    isResultSaved = false
                )
            }
            quranRepository.getSurahAyahs(surahNumber).fold(
                onSuccess = { ayahs ->
                    _recitationState.update {
                        it.copy(
                            isLoadingAyahs = false,
                            ayahs = ayahs,
                            loadError = null
                        )
                    }
                },
                onFailure = {
                    _recitationState.update {
                        it.copy(
                            isLoadingAyahs = false,
                            loadError = "تعذر تحميل نص السورة للتسميع. تحقق من الاتصال وحاول مجدداً."
                        )
                    }
                }
            )
        }
    }

    fun evaluateRecitation(transcript: String) {
        val expected = _recitationState.value.combinedExpectedText
        if (expected.isBlank()) return
        val result = RecitationMatcher.evaluate(expectedText = expected, transcript = transcript)
        _recitationState.update { it.copy(evaluation = result, isResultSaved = false) }
    }

    fun saveCurrentRecitationResult() {
        val rec = _recitationState.value
        val eval = rec.evaluation ?: return
        if (rec.isResultSaved) return
        val surahName = rec.selectedSurah?.nameSimple ?: return
        val activePlanId = uiState.value.activePlan?.id

        val entity = RecitationResultEntity(
            planId = activePlanId,
            surahNumber = rec.selectedSurahNumber,
            surahName = surahName,
            fromAyah = rec.fromAyah,
            toAyah = rec.toAyah,
            accuracyPercent = eval.accuracyPercent,
            correctWords = eval.correctCount,
            totalWords = eval.totalExpectedWords,
            recordedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            memoDao.insertRecitationResult(entity)
            _recitationState.update { it.copy(isResultSaved = true) }
        }
    }

    fun clearRecitationEvaluation() {
        _recitationState.update { it.copy(evaluation = null, isResultSaved = false) }
    }

    companion object {
        private const val MINUTES_PER_AYAH = 3.5

        fun computePlanScheduleMetrics(
            totalAyahs: Int,
            mode: PlanMode,
            value: Int
        ): Triple<Int, Int, Int> {
            val safeVal = max(1, value)
            return when (mode) {
                PlanMode.BY_DAYS -> {
                    val days = safeVal.coerceAtMost(totalAyahs)
                    val perDay = ceil(totalAyahs.toDouble() / days.toDouble()).toInt().coerceAtLeast(1)
                    val estMinutes = ceil(perDay * MINUTES_PER_AYAH).toInt().coerceAtLeast(5)
                    Triple(days, estMinutes, perDay)
                }
                PlanMode.BY_MINUTES -> {
                    val minutes = safeVal.coerceIn(5, 180)
                    val perDay = max(1, (minutes / MINUTES_PER_AYAH).toInt())
                    val days = ceil(totalAyahs.toDouble() / perDay.toDouble()).toInt().coerceAtLeast(1)
                    Triple(days, minutes, perDay)
                }
            }
        }

        private fun buildDailyTasks(
            planId: Long,
            surah: SurahMeta,
            startAyah: Int,
            endAyah: Int,
            ayahsPerDay: Int
        ): List<MemorizationTaskEntity> {
            val tasks = mutableListOf<MemorizationTaskEntity>()
            var cursor = startAyah
            var day = 1
            while (cursor <= endAyah) {
                val chunkEnd = min(endAyah, cursor + ayahsPerDay - 1)
                val revStart: Int?
                val revEnd: Int?
                if (day > 1 && cursor > startAyah) {
                    revEnd = cursor - 1
                    revStart = max(startAyah, revEnd - max(ayahsPerDay * 2, 6) + 1)
                } else {
                    revStart = null
                    revEnd = null
                }
                tasks.add(
                    MemorizationTaskEntity(
                        planId = planId,
                        dayNumber = day,
                        surahNumber = surah.number,
                        surahName = surah.nameSimple,
                        newStartAyah = cursor,
                        newEndAyah = chunkEnd,
                        reviewStartAyah = revStart,
                        reviewEndAyah = revEnd
                    )
                )
                cursor = chunkEnd + 1
                day++
            }
            return tasks
        }

        private fun computeStreakDays(completedTimestamps: List<Long>): Int {
            if (completedTimestamps.isEmpty()) return 0
            val daysSet = completedTimestamps.map { ts -> toEpochDayLocal(ts) }.toSet()
            val today = toEpochDayLocal(System.currentTimeMillis())
            var current = when {
                today in daysSet -> today
                (today - 1L) in daysSet -> today - 1L
                else -> return 0
            }
            var streak = 0
            while (current in daysSet) {
                streak++
                current--
            }
            return streak
        }

        private fun toEpochDayLocal(millis: Long): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = millis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis / (24L * 60L * 60L * 1000L)
        }
    }
}
