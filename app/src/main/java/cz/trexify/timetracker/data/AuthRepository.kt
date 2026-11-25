package cz.trexify.timetracker.data

import android.content.Context
import retrofit2.HttpException

class AuthRepository(context: Context) {
    private val store = SessionStore(context.applicationContext)
    private val client = CrmClient.shared
    private val cookies = client.cookies
    private val url = client.url
    private val api = client.retrofit.create(AuthApi::class.java)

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
