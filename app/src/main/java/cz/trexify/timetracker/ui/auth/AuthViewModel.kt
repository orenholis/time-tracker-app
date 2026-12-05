package cz.trexify.timetracker.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonParser
import cz.trexify.timetracker.R
import cz.trexify.timetracker.data.AuthRepository
import cz.trexify.timetracker.data.User
import cz.trexify.timetracker.data.ValidationException
import cz.trexify.timetracker.ui.UiText
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class AuthUiState(
    val user: User? = null,
    val isLoading: Boolean = false,
    val error: UiText? = null,
)

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    private val mutableState = MutableStateFlow(AuthUiState())
    val state = mutableState.asStateFlow()

    init {
        restoreSession()
    }

    fun restoreSession() = runRequest {
        val user = repository.restoreSession()

        mutableState.update { it.copy(user = user) }
    }

    fun login(email: String, password: String) = runRequest {
        if (email.isBlank() || password.isBlank()) {
            throw ValidationException(R.string.error_credentials_required)
        }

        val user = repository.login(email.trim(), password)

        mutableState.update { it.copy(user = user) }
    }

    fun logout() = runRequest {
        repository.logout()

        mutableState.update { it.copy(user = null) }
    }

    private fun runRequest(action: suspend () -> Unit) {
        if (mutableState.value.isLoading) return

        mutableState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableState.update { it.copy(error = errorMessage(error)) }
            } finally {
                mutableState.update { it.copy(isLoading = false) }
            }
        }
    }

    private fun errorMessage(error: Exception): UiText =
        when (error) {
            is HttpException -> {
                if (error.code() == 401) UiText.Resource(R.string.error_wrong_credentials)
                else
                    runCatching {
                        JsonParser.parseString(error.response()?.errorBody()?.string())
                            .asJsonObject["error"]
                            .asString
                    }
                        .getOrNull()
                        ?.let { UiText.Dynamic(it) }
                        ?: UiText.Resource(R.string.error_auth_api, listOf(error.code()))
            }

            is IOException -> UiText.Resource(R.string.error_auth_connection)

            is ValidationException -> UiText.Resource(error.messageId)
            is IllegalArgumentException ->
                error.message?.let { UiText.Dynamic(it) }
                    ?: UiText.Resource(R.string.error_auth_input)

            else -> UiText.Resource(R.string.error_auth_retry)
        }
}
