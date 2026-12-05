package cz.trexify.timetracker.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import cz.trexify.timetracker.R
import cz.trexify.timetracker.data.ValidationException
import java.io.IOException
import retrofit2.HttpException

sealed interface UiText {
    data class Resource(@StringRes val id: Int, val arguments: List<Any> = emptyList()) : UiText

    data class Dynamic(val value: String) : UiText

    @Composable
    fun asString(): String =
        when (this) {
            is Resource -> stringResource(id, *arguments.toTypedArray())
            is Dynamic -> value
        }
}

internal fun errorMessage(error: Exception): UiText =
    when (error) {
        is HttpException ->
            when (error.code()) {
                401,
                403 -> UiText.Resource(R.string.error_session_expired)
                400 -> UiText.Resource(R.string.error_request_rejected)
                404 -> UiText.Resource(R.string.error_entry_unavailable)
                else -> UiText.Resource(R.string.error_api_retry, listOf(error.code()))
            }

        is IOException -> UiText.Resource(R.string.error_connection)
        is ValidationException -> UiText.Resource(error.messageId)
        is IllegalArgumentException ->
            error.message?.let { UiText.Dynamic(it) }
                ?: UiText.Resource(R.string.error_invalid_input)
        else -> UiText.Resource(R.string.error_operation_retry)
    }
