package cz.trexify.timetracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonParser
import cz.trexify.timetracker.data.AuthRepository
import cz.trexify.timetracker.data.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

data class AuthUiState(
    val user: User? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AuthRepository(application)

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
        require(email.isNotBlank() && password.isNotBlank()) {
            "Vyplňte e-mail a heslo."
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

    private fun errorMessage(error: Exception): String = when (error) {
        is HttpException -> {
            if (error.code() == 401) "Nesprávný e-mail nebo heslo."
            else runCatching {
                JsonParser
                    .parseString(error.response()?.errorBody()?.string())
                    .asJsonObject["error"]
                    .asString
            }.getOrNull() ?: "Chyba API (${error.code()})."
        }

        is IOException -> "API není dostupné. Zkontrolujte připojení a spuštění mock serveru."

        is IllegalArgumentException -> error.message ?: "Zkontrolujte zadané údaje."

        else -> "Operace se nezdařila. Zkuste ji znovu."
    }
}
