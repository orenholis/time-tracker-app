package cz.trexify.timetracker.ui.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.trexify.timetracker.data.StatisticsRepository
import cz.trexify.timetracker.data.TimeEntry
import cz.trexify.timetracker.data.TimeSummary
import cz.trexify.timetracker.ui.UiText
import cz.trexify.timetracker.ui.errorMessage
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class FiltrationTimePeriod {
    TODAY,
    YESTERDAY,
    LAST_7_DAYS,
    LAST_30_DAYS,
    LAST_90_DAYS,
}

data class StatisticsUiState(
    val filteredProjectId: Long? = null,
    val filteredTimePeriod: FiltrationTimePeriod = FiltrationTimePeriod.LAST_90_DAYS,
    val timeEntries: List<TimeEntry> = emptyList(),
    val statistics: StatisticsData = StatisticsData(),
    val summary: TimeSummary? = null,
    val isLoadingSummary: Boolean = false,
    val summaryError: UiText? = null,
    val requiresRefresh: Boolean = true,
    val isLoadingEntries: Boolean = false,
    val entriesError: UiText? = null,
)

class StatisticsViewModel(
    private val repository: StatisticsRepository,
    private val calculationDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val mutableState = MutableStateFlow(StatisticsUiState())
    val state = mutableState.asStateFlow()
    private var entriesJob: Job? = null
    private var summaryJob: Job? = null
    private var needsRefresh = true

    fun loadIfNeeded() {
        if (!needsRefresh) return

        needsRefresh = false
        loadSummary()
        loadEntries()
    }

    fun invalidate() {
        needsRefresh = true
    }

    fun loadSummary() {
        if (summaryJob?.isActive == true) return

        mutableState.update { it.copy(isLoadingSummary = true, summaryError = null) }

        summaryJob = viewModelScope.launch {
            try {
                val summary = repository.summary()
                currentCoroutineContext().ensureActive()
                mutableState.update {
                    it.copy(summary = summary, isLoadingSummary = false)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableState.update {
                    it.copy(summaryError = errorMessage(error), isLoadingSummary = false)
                }
            }
        }
    }

    fun setFiltration(timePeriod: FiltrationTimePeriod, projectId: Long?) {
        mutableState.update {
            it.copy(filteredTimePeriod = timePeriod, filteredProjectId = projectId)
        }
        loadEntries()
    }

    fun loadEntries() {
        entriesJob?.cancel()

        val filters = state.value
        val today = LocalDate.now(ZoneId.of("Europe/Prague"))
        val period = filters.filteredTimePeriod.dateRange(today)

        mutableState.update {
            it.copy(
                isLoadingEntries = true,
                entriesError = null,
                timeEntries = emptyList(),
                statistics = StatisticsData(),
                requiresRefresh = true,
            )
        }

        entriesJob = viewModelScope.launch {
            try {
                val entries =
                    repository.entries(period.start, period.endInclusive, filters.filteredProjectId)
                val statistics =
                    withContext(calculationDispatcher) {
                        calculateStatistics(entries, filters.filteredTimePeriod, today)
                    }
                currentCoroutineContext().ensureActive()
                mutableState.update {
                    it.copy(
                        timeEntries = entries,
                        statistics = statistics,
                        isLoadingEntries = false,
                        requiresRefresh = false,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                mutableState.update {
                    it.copy(entriesError = errorMessage(error), isLoadingEntries = false)
                }
            }
        }
    }
}

internal fun FiltrationTimePeriod.dateRange(today: LocalDate): ClosedRange<LocalDate> {
    val to = if (this == FiltrationTimePeriod.YESTERDAY) today.minusDays(1) else today
    val from =
        when (this) {
            FiltrationTimePeriod.TODAY,
            FiltrationTimePeriod.YESTERDAY -> to
            FiltrationTimePeriod.LAST_7_DAYS -> to.minusDays(6)
            FiltrationTimePeriod.LAST_30_DAYS -> to.minusDays(29)
            FiltrationTimePeriod.LAST_90_DAYS -> to.minusDays(89)
        }
    return from..to
}

data class ProjectStatistics(
    val projectName: String?,
    val entriesCount: Int,
    val minutesSum: Long,
)

data class StatisticsData(
    val projects: List<ProjectStatistics> = emptyList(),
    val days: List<DailyWorkTime> = emptyList(),
    val chartMaxMinutes: Double = 60.0,
)

internal fun calculateStatistics(
    entries: List<TimeEntry>,
    period: FiltrationTimePeriod,
    today: LocalDate,
): StatisticsData {
    val projects =
        entries
            .filterNot { it.isRunning }
            .fold(mutableMapOf<Long?, ProjectStatistics>()) { accumulator, entry ->
                val previous = accumulator[entry.projectId]

                accumulator[entry.projectId] =
                    ProjectStatistics(
                        projectName = entry.projectName,
                        entriesCount = (previous?.entriesCount ?: 0) + 1,
                        minutesSum = (previous?.minutesSum ?: 0L) + entry.durationMinutes,
                    )

                accumulator
            }
            .values
            .sortedBy { it.projectName?.lowercase().orEmpty() }
    val days = dailyWorkTime(entries, period, today)
    val chartMaxMinutes = (ceil(days.maxOf { it.minutes } / 60.0) * 60).coerceAtLeast(60.0)

    return StatisticsData(projects, days, chartMaxMinutes)
}

data class DailyWorkTime(val date: LocalDate, val minutes: Long)

internal fun dailyWorkTime(
    entries: List<TimeEntry>,
    period: FiltrationTimePeriod,
    today: LocalDate,
): List<DailyWorkTime> {
    val range = period.dateRange(today)
    val byDate =
        entries
            .filterNot { it.isRunning }
            .mapNotNull { entry ->
                entryDate(entry.startedAt)
                    ?.takeIf { it in range }
                    ?.let { it to entry.durationMinutes }
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, minutes) -> minutes.sum() }

    return List(ChronoUnit.DAYS.between(range.start, range.endInclusive).toInt() + 1) { offset ->
        val date = range.start.plusDays(offset.toLong())
        DailyWorkTime(date, byDate[date] ?: 0L)
    }
}

private fun entryDate(value: String): LocalDate? = runCatching {
    OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.of("Europe/Prague")).toLocalDate()
}
    .getOrElse {
        runCatching { LocalDate.parse(value.take(10)) }.getOrNull()
    }
