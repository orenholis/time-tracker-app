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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.data.User
import cz.trexify.timetracker.ui.auth.AuthUiState
import cz.trexify.timetracker.ui.components.AppFooter
import cz.trexify.timetracker.ui.components.AppHeaderContent
import cz.trexify.timetracker.ui.components.AppScreen
import cz.trexify.timetracker.ui.history.HistoryScreen
import cz.trexify.timetracker.ui.statistics.StatisticsScreen
import cz.trexify.timetracker.ui.tracking.TrackingScreen
import cz.trexify.timetracker.ui.tracking.TrackingUiState

@Composable
fun MainScreen(
    authState: AuthUiState,
    onLogout: () -> Unit = {},
    initialScreen: AppScreen = AppScreen.Tracking,
    trackingContent: @Composable () -> Unit,
) {
    var currentScreen by rememberSaveable { mutableStateOf(initialScreen) }
    val screens = rememberSaveableStateHolder()

    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                AppHeaderContent(
                    email = authState.user?.email.orEmpty(),
                    logoutEnabled = !authState.isLoading,
                    onLogout = onLogout,
                )
            }
        },
        bottomBar = {
            AppFooter(
                selectedScreen = currentScreen,
                onScreenSelected = { currentScreen = it },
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
            screens.SaveableStateProvider(currentScreen.name) {
                when (currentScreen) {
                    AppScreen.Tracking -> trackingContent()
                    AppScreen.History -> HistoryScreen()
                    AppScreen.Statistics -> StatisticsScreen()
                }
            }
        }
    }
}

@Composable
internal fun MainScreenPreviewContent(initialScreen: AppScreen = AppScreen.Tracking) {
    MaterialTheme {
        MainScreen(
            authState = AuthUiState(user = User(1, "demo@example.test", "Demo", "Uživatel")),
            initialScreen = initialScreen,
            trackingContent = {
                TrackingScreen(
                    state = TrackingUiState(
                        projects = listOf(Project(1, "Ukázkový web", true)),
                        requiresRefresh = false,
                    ),
                )
            },
        )
    }
}

@Preview(showBackground = true, widthDp = 390)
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
