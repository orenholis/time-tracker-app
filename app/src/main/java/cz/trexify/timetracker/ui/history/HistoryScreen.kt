package cz.trexify.timetracker.ui.history
import androidx.compose.ui.tooling.preview.Preview
import cz.trexify.timetracker.ui.MainScreenPreviewContent
import cz.trexify.timetracker.ui.components.AppScreen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun HistoryScreen() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier=Modifier.fillMaxWidth()
    ) {
        Text("Will be added")
    }
}

@Preview(name = "Historie s hlavičkou a navigací", showBackground = true, showSystemUi = true, widthDp = 390, heightDp = 844, apiLevel = 35)
@Composable
private fun HistoryPreview() {
    MainScreenPreviewContent(AppScreen.History)
}
