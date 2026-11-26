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
import cz.trexify.timetracker.ui.tracking.TrackingViewModel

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
        val trackingFactory = remember(container) {
            viewModelFactory { initializer { TrackingViewModel(container.trackingRepository) } }
        }
        val tracking: TrackingViewModel = viewModel(
            key = "tracking:${user.id}",
            factory = trackingFactory,
        )

        MainScreen(auth) {
            TrackingRoute(
                email = user.email,
                isLoading = state.isLoading,
                error = state.error,
                onLogout = auth::logout,
                viewModel = tracking,
            )
        }
    }
}
