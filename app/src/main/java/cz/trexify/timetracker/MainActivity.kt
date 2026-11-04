package cz.trexify.timetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import cz.trexify.timetracker.ui.AuthContent
import cz.trexify.timetracker.ui.AuthScreen
import cz.trexify.timetracker.ui.AuthUiState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            MaterialTheme {
                Surface {
                    AuthScreen()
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
