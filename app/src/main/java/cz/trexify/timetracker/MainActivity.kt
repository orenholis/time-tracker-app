package cz.trexify.timetracker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.InetAddresses
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import cz.trexify.timetracker.ui.AppRoot
import cz.trexify.timetracker.ui.auth.AuthContent
import cz.trexify.timetracker.ui.auth.AuthUiState
import java.net.Inet6Address
import okhttp3.HttpUrl.Companion.toHttpUrl

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            MaterialTheme {
                Surface {
                    LocalNetworkAccess {
                        AppRoot((application as TimeTrackerApplication).container)
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalNetworkAccess(content: @Composable () -> Unit) {
    if (Build.VERSION.SDK_INT < 37 || !usesLocalNetwork()) {
        content()
        return
    }

    val context = LocalContext.current
    val permission = Manifest.permission.ACCESS_LOCAL_NETWORK
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        )
    }
    val requestPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted =
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    if (granted) {
        content()
    } else {
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .safeDrawingPadding()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.local_network_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(stringResource(R.string.local_network_description))
            Button(onClick = { requestPermission.launch(permission) }) {
                Text(stringResource(R.string.local_network_allow))
            }
            TextButton(
                onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            "package:${context.packageName}".toUri(),
                        )
                    )
                }
            ) {
                Text(stringResource(R.string.open_settings))
            }
        }
    }
}

@RequiresApi(37)
private fun usesLocalNetwork(): Boolean {
    val host = BuildConfig.API_BASE_URL.toHttpUrl().host
    if (
        host == "localhost" ||
            host.endsWith(".local") ||
            (!host.contains('.') && !host.contains(':'))
    ) return true

    return runCatching {
            val address = InetAddresses.parseNumericAddress(host)
            address.isSiteLocalAddress ||
                address.isLinkLocalAddress ||
                address.isLoopbackAddress ||
                (address is Inet6Address && (address.address[0].toInt() and 0xfe) == 0xfc)
        }
        .getOrDefault(false)
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844, apiLevel = 35)
@Composable
private fun MainActivityPreview() {
    MaterialTheme {
        AuthContent(AuthUiState())
    }
}
