package cz.trexify.timetracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.trexify.timetracker.ui.auth.AuthViewModel
import cz.trexify.timetracker.R
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.ui.tracking.TrackingScreen
import cz.trexify.timetracker.ui.tracking.TrackingUiState

@Composable
private fun AppHeader(auth: AuthViewModel) {
    val state by auth.state.collectAsStateWithLifecycle()

    AppHeaderContent(
        email = state.user?.email.orEmpty(),
        logoutEnabled = !state.isLoading,
        onLogout = auth::logout,
    )
}

@Composable
internal fun AppHeaderContent(
    email: String,
    logoutEnabled: Boolean = true,
    onLogout: () -> Unit = {},
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(color = Color(0xff2e6a4f))
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Time Tracking App",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
            color = Color.White,
        )

        Box {
            IconButton(onClick = { expanded = !expanded }) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = "Uživatelský účet",
                    tint = Color.White,
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                Text(
                    text = email,
                    modifier = Modifier.padding(
                        horizontal = 16.dp,
                        vertical = 12.dp,
                    ),
                )

                DropdownMenuItem(
                    text = { Text("Odhlásit se") },
                    enabled = logoutEnabled,
                    onClick = {
                        expanded = false
                        onLogout()
                    },
                )
            }
        }
    }
}

@Composable
private fun AppFooter() {
    Surface(color = Color(0xff2e6a4f), contentColor = Color.White) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                )
                .selectableGroup()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 88.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.18f))
                    .selectable(selected = true, role = Role.Tab, onClick = {})
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_timer),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                )

                Text("Měření", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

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
