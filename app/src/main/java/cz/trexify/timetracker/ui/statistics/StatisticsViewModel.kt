package cz.trexify.timetracker.ui.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.trexify.timetracker.ui.UiText
import cz.trexify.timetracker.ui.errorMessage
import cz.trexify.timetracker.data.StatisticsRepository
import cz.trexify.timetracker.data.TimeEntry
import cz.trexify.timetracker.data.TimeSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

enum class FiltrationTimePeriod {
    TODAY,
    YESTERDAY,
    LAST_7_DAYS,
    LAST_30_DAYS,
    LAST_90_DAYS
}

data class StatisticsUiState(
    val filteredProjectId: Long? = null,
    val filteredTimePeriod: FiltrationTimePeriod = FiltrationTimePeriod.LAST_90_DAYS,

    val timeEntries: List<TimeEntry> = emptyList(),
    val summary: TimeSummary? = null,
    val isLoadingSummary: Boolean = false,
    val summaryError: UiText? = null,

    val requiresRefresh: Boolean = true,
    val isLoadingEntries: Boolean = false,
    val entriesError: UiText? = null,
)

class StatisticsViewModel(
    private val repository: StatisticsRepository,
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
                mutableState.update { it.copy(summaryError = errorMessage(error), isLoadingSummary = false) }
            }
        }
    }

    fun setFiltration(timePeriod: FiltrationTimePeriod, projectId: Long?) {
        mutableState.update { it.copy(filteredTimePeriod = timePeriod, filteredProjectId = projectId) }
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
                requiresRefresh = true,
            )
        }

        entriesJob = viewModelScope.launch {
            try {
                val entries = repository.entries(period.start, period.endInclusive, filters.filteredProjectId)
                currentCoroutineContext().ensureActive()
                mutableState.update {
                    it.copy(timeEntries = entries, isLoadingEntries = false, requiresRefresh = false)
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
    val from = when (this) {
        FiltrationTimePeriod.TODAY, FiltrationTimePeriod.YESTERDAY -> to
        FiltrationTimePeriod.LAST_7_DAYS -> to.minusDays(6)
        FiltrationTimePeriod.LAST_30_DAYS -> to.minusDays(29)
        FiltrationTimePeriod.LAST_90_DAYS -> to.minusDays(89)
    }
    return from..to
}
