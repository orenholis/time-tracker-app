package cz.trexify.timetracker.ui.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.trexify.timetracker.R
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.data.ProjectsRepository
import cz.trexify.timetracker.ui.UiText
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class ProjectsUiState(
    val projects: List<Project> = emptyList(),
    val isLoading: Boolean = false,
    val isLoaded: Boolean = false,
    val error: UiText? = null,
)

class ProjectsViewModel(private val repository: ProjectsRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(ProjectsUiState())
    val state = mutableState.asStateFlow()

    fun loadProjects(force: Boolean = false) {
        if (state.value.isLoading || (state.value.isLoaded && !force)) return

        mutableState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            try {
                val projects = repository.projects()
                mutableState.update { it.copy(projects = projects, isLoaded = true) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val message =
                    when (error) {
                        is HttpException ->
                            if (error.code() in listOf(401, 403)) {
                                UiText.Resource(R.string.error_session_expired)
                            } else {
                                UiText.Resource(R.string.error_projects_api, listOf(error.code()))
                            }
                        is IOException -> UiText.Resource(R.string.error_connection)
                        else -> UiText.Resource(R.string.error_projects_retry)
                    }
                mutableState.update { it.copy(error = message) }
            } finally {
                mutableState.update { it.copy(isLoading = false) }
            }
        }
    }
}
