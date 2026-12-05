package cz.trexify.timetracker.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import cz.trexify.timetracker.AppContainer
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.data.TimeEntriesPage
import cz.trexify.timetracker.data.TimeEntry
import cz.trexify.timetracker.data.TimeSummary
import cz.trexify.timetracker.ui.auth.AuthUiState
import cz.trexify.timetracker.ui.components.AppFooter
import cz.trexify.timetracker.ui.components.AppHeaderContent
import cz.trexify.timetracker.ui.components.AppScreen
import cz.trexify.timetracker.ui.history.HistoryRoute
import cz.trexify.timetracker.ui.history.HistoryScreen
import cz.trexify.timetracker.ui.history.HistoryUiState
import cz.trexify.timetracker.ui.projects.ProjectsUiState
import cz.trexify.timetracker.ui.projects.ProjectsViewModel
import cz.trexify.timetracker.ui.statistics.StatisticsRoute
import cz.trexify.timetracker.ui.statistics.StatisticsScreen
import cz.trexify.timetracker.ui.statistics.StatisticsUiState
import cz.trexify.timetracker.ui.statistics.calculateStatistics
import cz.trexify.timetracker.ui.statistics.dateRange
import cz.trexify.timetracker.ui.tracking.TrackingRoute
import cz.trexify.timetracker.ui.tracking.TrackingScreen
import cz.trexify.timetracker.ui.tracking.TrackingUiState
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun MainScreen(
    container: AppContainer,
    authState: AuthUiState,
    onLogout: () -> Unit = {},
) {
    val userId = authState.user?.id ?: return
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentScreen =
        AppScreen.entries.find { it.route == backStackEntry?.destination?.route }
            ?: AppScreen.Tracking
    val projectsFactory =
        remember(container) {
            viewModelFactory { initializer { ProjectsViewModel(container.projectsRepository) } }
        }
    val projects: ProjectsViewModel = viewModel(key = "projects:$userId", factory = projectsFactory)

    LaunchedEffect(projects, currentScreen) {
        projects.loadProjects()
    }

    MainScreenLayout(
        header = {
            Column {
                AppHeaderContent(
                    email = authState.user?.email.orEmpty(),
                    logoutEnabled = !authState.isLoading,
                    onLogout = onLogout,
                )
                authState.error?.let { message ->
                    Text(
                        text = message.asString(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier =
                            Modifier.fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        selectedScreen = currentScreen,
        onScreenSelected = { screen ->
            if (screen != currentScreen) {
                navController.navigate(screen.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        },
    ) {
        NavHost(
            navController = navController,
            startDestination = AppScreen.Tracking.route,
            modifier = Modifier.fillMaxSize(),
        ) {
            composable(AppScreen.Tracking.route) {
                TrackingRoute(
                    container = container,
                    userId = userId,
                    projectsViewModel = projects,
                    isLoading = authState.isLoading,
                )
            }
            composable(AppScreen.History.route) {
                HistoryRoute(container, userId, projects)
            }
            composable(AppScreen.Statistics.route) {
                StatisticsRoute(container, userId, projects)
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
            modifier =
                Modifier.fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
        ) {
            content()
        }
    }
}

@Composable
internal fun MainScreenPreviewContent(initialScreen: AppScreen = AppScreen.Tracking) {
    var currentScreen by rememberSaveable { mutableStateOf(initialScreen) }
    var statisticsState by remember { mutableStateOf(StatisticsUiState(requiresRefresh = false)) }
    val previewToday = LocalDate.now(ZoneId.of("Europe/Prague"))
    val statisticsPeriod = statisticsState.filteredTimePeriod.dateRange(previewToday)
    val statisticsEntries =
        remember(previewToday) {
            listOf(
                TimeEntry(1, 1, "Ukázkový web", "Návrh", null, "${previewToday}T09:00:00", 65),
                TimeEntry(2, 1, "Ukázkový web", "Vývoj", null, "${previewToday}T11:00:00", 120),
                TimeEntry(
                    3,
                    2,
                    "Dlouhý název archivovaného projektu",
                    "Úpravy",
                    null,
                    "${previewToday.minusDays(1)}T14:00:00",
                    45,
                ),
            )
        }
    val filteredStatisticsEntries = statisticsEntries.filter {
        LocalDate.parse(it.startedAt.take(10)) in statisticsPeriod &&
            (statisticsState.filteredProjectId == null ||
                it.projectId == statisticsState.filteredProjectId)
    }
    val previewStatistics =
        remember(filteredStatisticsEntries, statisticsState.filteredTimePeriod, previewToday) {
            calculateStatistics(
                filteredStatisticsEntries,
                statisticsState.filteredTimePeriod,
                previewToday,
            )
        }
    val historyEntries = remember {
        listOf(
            TimeEntry(
                101,
                1,
                "Ukázkový web",
                "Úpravy přihlašovací obrazovky",
                "Rozpracované úpravy podle zpětné vazby.",
                "2026-11-28T10:15:00",
                0,
                true,
            ),
            TimeEntry(
                102,
                1,
                "Ukázkový web",
                "Nasazení nové verze",
                null,
                "2026-11-28T09:00:00",
                65,
            ),
            TimeEntry(
                103,
                2,
                "Mobilní aplikace",
                "Návrh historie a zobrazení delšího názvu záznamu na menším displeji",
                "Sjednocení odsazení, formátu času a zobrazení projektů.",
                "2026-11-27T14:30:00",
                150,
            ),
            TimeEntry(
                104,
                null,
                null,
                "Administrativa",
                "Kontrola podkladů a příprava dalších úkolů.",
                "2026-11-27T11:00:00",
                25,
            ),
            TimeEntry(
                105,
                2,
                "Mobilní aplikace",
                "Testování na telefonu",
                null,
                "2026-11-26T16:00:00",
                45,
            ),
            TimeEntry(106, 1, "Ukázkový web", "Konzultace", null, "2026-11-25T10:00:00", 90),
        )
    }
    var historyVisibleCount by remember { mutableStateOf(4) }
    var historyState by remember {
        mutableStateOf(
            HistoryUiState(
                from = LocalDate.of(2026, 11, 1),
                to = LocalDate.of(2026, 11, 28),
                limit = 4,
                requiresRefresh = false,
            )
        )
    }
    val historyTo = historyState.to ?: LocalDate.now(ZoneId.of("Europe/Prague"))
    val historyFrom = historyState.from ?: historyTo.withDayOfMonth(1)
    val filteredHistoryEntries = historyEntries.filter { entry ->
        val date = LocalDate.parse(entry.startedAt.take(10))
        !date.isBefore(historyFrom) &&
            !date.isAfter(historyTo) &&
            (historyState.filteredProjectId == null ||
                entry.projectId == historyState.filteredProjectId)
    }

    MaterialTheme {
        MainScreenLayout(
            header = { AppHeaderContent(email = "demo@example.test") },
            selectedScreen = currentScreen,
            onScreenSelected = { currentScreen = it },
        ) {
            when (currentScreen) {
                AppScreen.Tracking ->
                    TrackingScreen(
                        state = TrackingUiState(requiresRefresh = false),
                        projectsState =
                            ProjectsUiState(
                                projects = listOf(Project(1, "Ukázkový web", true)),
                                isLoaded = true,
                            ),
                    )
                AppScreen.History ->
                    HistoryScreen(
                        state =
                            historyState.copy(
                                timeEntries =
                                    TimeEntriesPage(
                                        items = filteredHistoryEntries.take(historyVisibleCount),
                                        page = (historyVisibleCount + 3) / 4,
                                        limit = 4,
                                        total = filteredHistoryEntries.size,
                                        totalPages = (filteredHistoryEntries.size + 3) / 4,
                                        hasNext = historyVisibleCount < filteredHistoryEntries.size,
                                    )
                            ),
                        projectsState =
                            ProjectsUiState(
                                projects =
                                    listOf(
                                        Project(1, "Ukázkový web", true),
                                        Project(2, "Mobilní aplikace", true),
                                    ),
                                isLoaded = true,
                            ),
                        onLoadMore = {
                            historyVisibleCount =
                                (historyVisibleCount + 4).coerceAtMost(filteredHistoryEntries.size)
                        },
                        onFiltrationChange = { from, to, projectId ->
                            historyState =
                                historyState.copy(
                                    from = from,
                                    to = to,
                                    filteredProjectId = projectId,
                                )
                            historyVisibleCount = 4
                        },
                    )
                AppScreen.Statistics ->
                    StatisticsScreen(
                        state =
                            statisticsState.copy(
                                summary =
                                    TimeSummary(
                                        previewToday.toString(),
                                        "Europe/Prague",
                                        185,
                                        230,
                                        230,
                                    ),
                                timeEntries = filteredStatisticsEntries,
                                statistics = previewStatistics,
                            ),
                        projectsState =
                            ProjectsUiState(
                                projects =
                                    listOf(
                                        Project(1, "Ukázkový web", true),
                                        Project(2, "Dlouhý název archivovaného projektu", false),
                                    ),
                                isLoaded = true,
                            ),
                        onFiltrationChange = { period, projectId ->
                            statisticsState =
                                statisticsState.copy(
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

@Preview(
    name = "Celá aplikace",
    showBackground = true,
    showSystemUi = true,
    widthDp = 390,
    heightDp = 844,
    apiLevel = 35,
)
@Composable
private fun MainScreenPreview() {
    MainScreenPreviewContent()
}
