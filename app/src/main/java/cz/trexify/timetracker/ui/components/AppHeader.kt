package cz.trexify.timetracker.ui.components

import androidx.compose.ui.res.stringResource
import cz.trexify.timetracker.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.trexify.timetracker.ui.auth.AuthViewModel

@Composable
fun AppHeader(auth: AuthViewModel) {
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
            text = stringResource(R.string.header_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
            color = Color.White,
        )

        Box {
            IconButton(onClick = { expanded = !expanded }) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = stringResource(R.string.account_description),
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
                    text = { Text(stringResource(R.string.logout)) },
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