package cz.trexify.timetracker.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.trexify.timetracker.data.HistoryRepository
import cz.trexify.timetracker.data.TimeEntriesPage
import cz.trexify.timetracker.ui.UiText
import cz.trexify.timetracker.ui.errorMessage
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryUiState(
    val filteredProjectId: Long? = null,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val limit: Int = 100,
    val page: Int = 1,
    val timeEntries: TimeEntriesPage? = null,
    val requiresRefresh: Boolean = true,
    val isLoadingEntries: Boolean = false,
    val entriesError: UiText? = null,
)

class HistoryViewModel(private val repository: HistoryRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(HistoryUiState())
    val state = mutableState.asStateFlow()
    private var entriesJob: Job? = null
    private var needsRefresh = true

    fun loadIfNeeded() {
        if (!needsRefresh) return

        needsRefresh = false
        loadEntries(page = 1)
    }

    fun invalidate() {
        needsRefresh = true
    }

    fun setFiltration(from: LocalDate?, to: LocalDate?, projectId: Long?) {
        mutableState.update {
            it.copy(from = from, to = to, filteredProjectId = projectId, page = 1)
        }
        loadEntries()
    }

    fun loadEntries(page: Int = state.value.page) {
        loadPage(page, append = false)
    }

    fun loadNextPage() {
        val current = state.value
        val entries = current.timeEntries ?: return
        if (current.isLoadingEntries || current.requiresRefresh || !entries.hasNext) return

        loadPage(entries.page + 1, append = true)
    }

    private fun loadPage(page: Int, append: Boolean) {
        entriesJob?.cancel()

        val filters = state.value
        val previousItems = if (append) filters.timeEntries?.items.orEmpty() else emptyList()
        val today = LocalDate.now(ZoneId.of("Europe/Prague"))
        val to = filters.to ?: today
        val from = filters.from ?: to.withDayOfMonth(1)

        mutableState.update {
            it.copy(
                isLoadingEntries = true,
                entriesError = null,
                timeEntries = if (append) it.timeEntries else null,
                page = if (append) it.page else page,
                requiresRefresh = !append,
            )
        }

        entriesJob = viewModelScope.launch {
            try {
                val entries =
                    repository.entries(
                        from = from,
                        to = to,
                        page = page,
                        limit = filters.limit,
                        projectId = filters.filteredProjectId,
                    )
                currentCoroutineContext().ensureActive()
                mutableState.update {
                    it.copy(
                        timeEntries =
                            entries.copy(
                                items =
                                    (previousItems + entries.items).distinctBy { entry -> entry.id }
                            ),
                        page = entries.page,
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
