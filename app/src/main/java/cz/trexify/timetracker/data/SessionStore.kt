package cz.trexify.timetracker.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cz.trexify.timetracker.BuildConfig
import kotlinx.coroutines.flow.first

private val Context.settings by preferencesDataStore("session")

class SessionStore(private val context: Context) {
    private val key = stringPreferencesKey("session_cookie:${BuildConfig.API_BASE_URL}")

    suspend fun read(): String? = context.settings.data.first()[key]

    suspend fun save(cookie: String?) {
        context.settings.edit { preferences ->
            if (cookie == null) preferences.remove(key) else preferences[key] = cookie
        }
    }
}
