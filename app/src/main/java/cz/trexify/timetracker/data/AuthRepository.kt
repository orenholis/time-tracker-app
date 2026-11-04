package cz.trexify.timetracker.data

import android.content.Context
import cz.trexify.timetracker.BuildConfig
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class AuthRepository(context: Context) {
    private val store = SessionStore(context.applicationContext)
    private val cookies = SessionCookies()
    private val url = BuildConfig.API_BASE_URL.toHttpUrl()

    private val api = Retrofit.Builder()
        .baseUrl(url)
        .client(
            OkHttpClient.Builder()
                .cookieJar(cookies)
                .callTimeout(20, TimeUnit.SECONDS)
                .build()
        )
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(AuthApi::class.java)

    suspend fun restoreSession(): User? {
        val savedCookie = store.read() ?: return null
        cookies.restore(url, savedCookie)

        return try {
            api.session().user
        } catch (error: HttpException) {
            if (error.code() != 401 && error.code() != 404) throw error

            clearSession()

            null
        }
    }

    suspend fun login(email: String, password: String): User {
        val user = api.login(Credentials(email, password)).user

        store.save(cookies.snapshot())

        return user
    }

    suspend fun logout() {
        val response = api.logout()
        if (!response.isSuccessful) throw HttpException(response)

        clearSession()
    }

    private suspend fun clearSession() {
        cookies.clear()
        store.save(null)
    }
}
