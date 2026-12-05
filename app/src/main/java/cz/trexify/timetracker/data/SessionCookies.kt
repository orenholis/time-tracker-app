package cz.trexify.timetracker.data

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

class SessionCookies : CookieJar {
    private var sessionCookie: Cookie? = null

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val received = cookies.lastOrNull { it.name == "sid" } ?: return

        sessionCookie = received.takeIf { it.expiresAt > System.currentTimeMillis() }
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        listOfNotNull(
            sessionCookie?.takeIf { it.matches(url) && it.expiresAt > System.currentTimeMillis() }
        )

    @Synchronized
    fun restore(url: HttpUrl, raw: String?) {
        sessionCookie =
            raw?.let { Cookie.parse(url, it) }
                ?.takeIf {
                    it.name == "sid" && it.expiresAt > System.currentTimeMillis()
                }
    }

    @Synchronized
    fun snapshot(): String? =
        sessionCookie?.takeIf { it.expiresAt > System.currentTimeMillis() }?.toString()

    @Synchronized
    fun clear() {
        sessionCookie = null
    }
}
