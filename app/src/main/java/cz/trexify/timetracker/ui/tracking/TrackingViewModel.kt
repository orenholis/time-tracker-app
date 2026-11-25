package cz.trexify.timetracker.ui.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.trexify.timetracker.data.NewTimeEntry
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.data.StartTimeEntry
import cz.trexify.timetracker.data.TimeEntry
import cz.trexify.timetracker.data.TrackingRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

data class TrackingUiState(
    val projects: List<Project> = emptyList(),
    val activeTimer: TimeEntry? = null,
    val requiresRefresh: Boolean = true,
    val isLoadingProjects: Boolean = false,
    val projectsError: String? = null,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val savedEntry: TimeEntry? = null,
    val lastSavedEntry: TimeEntry? = null,
)

class TrackingViewModel(
    private val repository: TrackingRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(TrackingUiState())
    val state = mutableState.asStateFlow()

    fun loadProjects() {
        if (mutableState.value.isLoadingProjects || mutableState.value.isSaving) return

        mutableState.update { it.copy(isLoadingProjects = true, projectsError = null) }

        viewModelScope.launch {
            try {
                refreshMetadata()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableState.update { it.copy(projectsError = errorMessage(error), requiresRefresh = true) }
            } finally {
                mutableState.update { it.copy(isLoadingProjects = false) }
            }
        }
    }

    fun start(entry: StartTimeEntry) {
        if (state.value.activeTimer != null || state.value.requiresRefresh) return

        runOperation(reconcileTimer = true) {
            val active = repository.start(entry)
            mutableState.update { it.copy(activeTimer = active) }
        }
    }

    fun stop() {
        val active = state.value.activeTimer ?: return
        if (state.value.requiresRefresh) return

        runOperation(reconcileTimer = true) {
            val saved = repository.stop(active.id)
            mutableState.update { it.copy(activeTimer = null, savedEntry = saved, lastSavedEntry = saved) }
        }
    }

    fun save(entry: NewTimeEntry) {
        if (state.value.activeTimer != null || state.value.requiresRefresh) return

        runOperation {
            val saved = repository.save(entry)
            mutableState.update { it.copy(savedEntry = saved, lastSavedEntry = saved) }
        }
    }

    fun acknowledgeSave() {
        mutableState.update { it.copy(savedEntry = null) }
    }

    private fun runOperation(reconcileTimer: Boolean = false, action: suspend () -> Unit) {
        val current = state.value
        if (current.isSaving || current.isLoadingProjects || current.savedEntry != null) return

        mutableState.update { it.copy(isSaving = true, saveError = null) }

        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableState.update { it.copy(saveError = errorMessage(error)) }

                if (reconcileTimer) {
                    try {
                        refreshMetadata()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        mutableState.update { it.copy(requiresRefresh = true) }
                    }
                }
            } finally {
                mutableState.update { it.copy(isSaving = false) }
            }
        }
    }

    private suspend fun refreshMetadata() {
        val previous = state.value.activeTimer
        val metadata = repository.metadata()
        val stopped = if (previous != null && metadata.activeTimer == null) {
            repository.findEntry(previous)?.takeUnless { it.isRunning }
        } else {
            null
        }

        mutableState.update {
            it.copy(
                projects = metadata.projects,
                activeTimer = metadata.activeTimer,
                requiresRefresh = false,
                projectsError = null,
                savedEntry = stopped ?: it.savedEntry,
                lastSavedEntry = stopped ?: it.lastSavedEntry,
                saveError = if (stopped != null) null else it.saveError,
            )
        }
    }

    private fun errorMessage(error: Exception): String = when (error) {
        is HttpException -> when (error.code()) {
            401, 403 -> "Relace vypršela nebo nemáš oprávnění. Přihlas se znovu."
            400 -> "API odmítlo požadavek. Zkontroluj údaje a aktuální stav měření."
            404 -> "Projekt nebo záznam už není dostupný."
            else -> "Chyba API (${error.code()}). Zkus akci zopakovat."
        }

        is IOException -> "Nepodařilo se připojit. Zkontroluj připojení k internetu."
        is IllegalArgumentException -> error.message ?: "Zkontroluj vyplněné údaje."
        else -> "Operace se nezdařila. Zkus ji zopakovat."
    }
}
