package cz.trexify.timetracker.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.trexify.timetracker.R

@Composable
fun AuthScreen(viewModel: AuthViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    AuthContent(
        state = state,
        onLogin = viewModel::login,
        onRestoreSession = viewModel::restoreSession,
    )
}

@Composable
fun AuthContent(
    state: AuthUiState,
    onLogin: (String, String) -> Unit = { _, _ -> },
    onRestoreSession: () -> Unit = {},
) {
    Column(
        modifier =
            Modifier.fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)

        LoginForm(state.isLoading, onLogin)

        if (state.isLoading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        val message = state.error

        if (message != null) {
            Text(message.asString(), color = MaterialTheme.colorScheme.error)

            TextButton(
                onClick = onRestoreSession,
                enabled = !state.isLoading,
            ) {
                Text(stringResource(R.string.restore_session))
            }
        }
    }
}

@Composable
private fun LoginForm(
    isLoading: Boolean,
    onLogin: (String, String) -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Text(stringResource(R.string.login_title), style = MaterialTheme.typography.titleLarge)

    OutlinedTextField(
        value = email,
        onValueChange = { email = it },
        label = { Text(stringResource(R.string.email_label)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        singleLine = true,
        enabled = !isLoading,
        modifier = Modifier.fillMaxWidth(),
    )

    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text(stringResource(R.string.password_label)) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        singleLine = true,
        enabled = !isLoading,
        modifier = Modifier.fillMaxWidth(),
    )

    Button(
        onClick = { onLogin(email, password) },
        enabled = !isLoading && email.isNotBlank() && password.isNotBlank(),
    ) {
        Text(stringResource(R.string.login))
    }
}

@Preview(name = "Přihlášení", showBackground = true, widthDp = 390, heightDp = 844, apiLevel = 35)
@Composable
private fun LoginPreview() {
    MaterialTheme {
        AuthContent(AuthUiState())
    }
}
