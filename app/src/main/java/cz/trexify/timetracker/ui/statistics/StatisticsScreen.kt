package cz.trexify.timetracker.ui.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import cz.trexify.timetracker.ui.MainScreenPreviewContent
import androidx.compose.ui.unit.dp
import cz.trexify.timetracker.ui.components.AppScreen

@Composable
fun StatisticsScreen() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier=Modifier.fillMaxWidth()
    ) {
        Text("Will be added")
    }
}

@Preview(name = "Obrazovka statistiky", showBackground = true, showSystemUi = true, widthDp = 390, heightDp = 844, apiLevel = 35)
@Composable
private fun StatisticsPreview() {
    MainScreenPreviewContent(initialScreen = AppScreen.Statistics)
}
