package cz.trexify.timetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import cz.trexify.timetracker.ui.AppRoot
import cz.trexify.timetracker.ui.auth.AuthContent
import cz.trexify.timetracker.ui.auth.AuthUiState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            MaterialTheme {
                Surface {
                    AppRoot((application as TimeTrackerApplication).container)
                }
            }
        }
    }
}

@Preview(
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    apiLevel = 35
)
@Composable
private fun MainActivityPreview() {
    MaterialTheme {
        AuthContent(AuthUiState())
    }
}
