package cz.trexify.timetracker.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cz.trexify.timetracker.AppContainer
import cz.trexify.timetracker.ui.auth.AuthScreen
import cz.trexify.timetracker.ui.auth.AuthViewModel
import cz.trexify.timetracker.ui.tracking.TrackingRoute

@Composable
fun AppRoot(container: AppContainer) {
    val authFactory = remember(container) {
        viewModelFactory { initializer { AuthViewModel(container.authRepository) } }
    }
    val auth: AuthViewModel = viewModel(factory = authFactory)
    val state by auth.state.collectAsStateWithLifecycle()
    val user = state.user

    if (user == null) {
        AuthScreen(auth)
    } else {
        MainScreen(authState = state, onLogout = auth::logout) {
            TrackingRoute(
                userId = user.id,
                repository = container.trackingRepository,
                isLoading = state.isLoading,
                error = state.error,
            )
        }
    }
}
