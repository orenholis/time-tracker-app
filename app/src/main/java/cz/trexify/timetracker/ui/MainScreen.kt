package cz.trexify.timetracker.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cz.trexify.timetracker.AppContainer
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.data.TimeEntry
import cz.trexify.timetracker.ui.auth.AuthUiState
import cz.trexify.timetracker.ui.components.AppFooter
import cz.trexify.timetracker.ui.components.AppHeaderContent
import cz.trexify.timetracker.ui.components.AppScreen
import cz.trexify.timetracker.ui.history.HistoryScreen
import cz.trexify.timetracker.ui.projects.ProjectsUiState
import cz.trexify.timetracker.ui.projects.ProjectsViewModel
import cz.trexify.timetracker.ui.statistics.StatisticsRoute
import cz.trexify.timetracker.ui.statistics.StatisticsScreen
import cz.trexify.timetracker.ui.statistics.StatisticsUiState
import cz.trexify.timetracker.ui.tracking.TrackingRoute
import cz.trexify.timetracker.ui.tracking.TrackingScreen
import cz.trexify.timetracker.ui.tracking.TrackingUiState

@Composable
fun MainScreen(
    container: AppContainer,
    authState: AuthUiState,
    onLogout: () -> Unit = {},
) {
    var currentScreen by rememberSaveable { mutableStateOf(AppScreen.Tracking) }
    val screens = rememberSaveableStateHolder()
    val userId = authState.user?.id ?: return
    val projectsFactory = remember(container) {
        viewModelFactory { initializer { ProjectsViewModel(container.projectsRepository) } }
    }
    val projects: ProjectsViewModel = viewModel(key = "projects:$userId", factory = projectsFactory)

    LaunchedEffect(projects, currentScreen) {
        if (currentScreen != AppScreen.History) projects.loadProjects()
    }

    MainScreenLayout(
        header = {
            AppHeaderContent(
                email = authState.user?.email.orEmpty(),
                logoutEnabled = !authState.isLoading,
                onLogout = onLogout,
            )
        },
        selectedScreen = currentScreen,
        onScreenSelected = { currentScreen = it },
    ) {
        screens.SaveableStateProvider(currentScreen.name) {
            when (currentScreen) {
                AppScreen.Tracking -> TrackingRoute(
                    container = container,
                    userId = userId,
                    projectsViewModel = projects,
                    isLoading = authState.isLoading,
                    error = authState.error,
                )
                AppScreen.History -> HistoryScreen()
                AppScreen.Statistics -> StatisticsRoute(container, userId, projects)
            }
        }
    }
}

@Composable
private fun MainScreenLayout(
    header: @Composable () -> Unit,
    selectedScreen: AppScreen,
    onScreenSelected: (AppScreen) -> Unit,
    content: @Composable () -> Unit,
) {
    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                header()
            }
        },
        bottomBar = {
            AppFooter(
                selectedScreen = selectedScreen,
                onScreenSelected = onScreenSelected,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
        ) {
            content()
        }
    }
}

@Composable
internal fun MainScreenPreviewContent(initialScreen: AppScreen = AppScreen.Tracking) {
    var currentScreen by rememberSaveable { mutableStateOf(initialScreen) }
    var statisticsState by remember { mutableStateOf(StatisticsUiState(requiresRefresh = false)) }
    val statisticsEntries = remember {
        listOf(
            TimeEntry(1, 1, "Ukázkový web", "Návrh", null, "2026-11-26T09:00:00", 65),
            TimeEntry(2, 1, "Ukázkový web", "Vývoj", null, "2026-11-26T11:00:00", 120),
            TimeEntry(3, 2, "Dlouhý název archivovaného projektu", "Úpravy", null, "2026-11-25T14:00:00", 45),
        )
    }

    MaterialTheme {
        MainScreenLayout(
            header = { AppHeaderContent(email = "demo@example.test") },
            selectedScreen = currentScreen,
            onScreenSelected = { currentScreen = it },
        ) {
            when (currentScreen) {
                AppScreen.Tracking -> TrackingScreen(
                    state = TrackingUiState(
                        requiresRefresh = false,
                    ),
                    projectsState = ProjectsUiState(
                        projects = listOf(Project(1, "Ukázkový web", true)),
                        isLoaded = true,
                    ),
                )
                AppScreen.History -> HistoryScreen()
                AppScreen.Statistics -> StatisticsScreen(
                    state = statisticsState.copy(
                        timeEntries = statisticsEntries.filter {
                            statisticsState.filteredProjectId == null || it.projectId == statisticsState.filteredProjectId
                        },
                    ),
                    projectsState = ProjectsUiState(
                        projects = listOf(
                            Project(1, "Ukázkový web", true),
                            Project(2, "Dlouhý název archivovaného projektu", false),
                        ),
                        isLoaded = true,
                    ),
                    onFiltrationChange = { period, projectId ->
                        statisticsState = statisticsState.copy(
                            filteredTimePeriod = period,
                            filteredProjectId = projectId,
                        )
                    },
                )
            }
        }
    }
}

@Preview(name = "Hlavička", showBackground = true, widthDp = 390)
@Composable
private fun AppHeaderPreview() {
    MaterialTheme {
        AppHeaderContent(email = "demo@example.test")
    }
}

@Preview(name = "Celá aplikace", showBackground = true, showSystemUi = true, widthDp = 390, heightDp = 844, apiLevel = 35)
@Composable
private fun MainScreenPreview() {
    MainScreenPreviewContent()
}
