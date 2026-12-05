package cz.trexify.timetracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cz.trexify.timetracker.R

enum class AppScreen(val route: String) {
    Tracking("tracking"),
    History("history"),
    Statistics("statistics"),
}

@Composable
private fun RowScope.AppScreenNavigationIcon(
    title: String,
    icon: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val color = Color.White.copy(alpha = if (selected) 1f else 0.72f)

    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
        Column(
            modifier =
                Modifier.widthIn(min = 80.dp)
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (selected) Color.White.copy(alpha = 0.18f) else Color.Transparent
                    )
                    .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(if (selected) 28.dp else 24.dp),
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AppFooter(
    selectedScreen: AppScreen,
    onScreenSelected: (AppScreen) -> Unit,
) {
    Surface(color = Color(0xff2e6a4f), contentColor = Color.White) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                    )
                    .heightIn(min = 64.dp)
                    .selectableGroup()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppScreenNavigationIcon(
                title = stringResource(R.string.navigation_statistics),
                icon = R.drawable.ic_statistics,
                selected = selectedScreen == AppScreen.Statistics,
                onClick = { onScreenSelected(AppScreen.Statistics) },
            )

            AppScreenNavigationIcon(
                title = stringResource(R.string.navigation_tracking),
                icon = R.drawable.ic_timer,
                selected = selectedScreen == AppScreen.Tracking,
                onClick = { onScreenSelected(AppScreen.Tracking) },
            )

            AppScreenNavigationIcon(
                title = stringResource(R.string.navigation_history),
                icon = R.drawable.ic_history,
                selected = selectedScreen == AppScreen.History,
                onClick = { onScreenSelected(AppScreen.History) },
            )
        }
    }
}

@Preview(name = "Spodní navigace", showBackground = true, widthDp = 390)
@Preview(
    name = "Spodní navigace na menším displeji",
    showBackground = true,
    widthDp = 320,
    fontScale = 1.3f,
)
@Composable
private fun AppFooterPreview() {
    var currentScreen by rememberSaveable { mutableStateOf(AppScreen.Tracking) }

    MaterialTheme {
        AppFooter(
            selectedScreen = currentScreen,
            onScreenSelected = { currentScreen = it },
        )
    }
}
