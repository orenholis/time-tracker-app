package cz.trexify.timetracker.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import cz.trexify.timetracker.ui.auth.AuthViewModel
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.ui.components.AppFooter
import cz.trexify.timetracker.ui.components.AppHeader
import cz.trexify.timetracker.ui.components.AppHeaderContent
import cz.trexify.timetracker.ui.tracking.TrackingScreen
import cz.trexify.timetracker.ui.tracking.TrackingUiState

@Composable
fun MainScreen(auth: AuthViewModel, content: @Composable () -> Unit) {
    MainScreenLayout(header = { AppHeader(auth) }, content = content)
}

@Composable
internal fun MainScreenLayout(
    header: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                header()
            }
        },
        bottomBar = {
            AppFooter()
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
    MaterialTheme {
        MainScreenLayout(header = { AppHeaderContent(email = "demo@example.test") }) {
            TrackingScreen(
                state = TrackingUiState(
                    projects = listOf(Project(1, "Ukázkový web", true)),
                    requiresRefresh = false,
                ),
            )
        }
    }
}
