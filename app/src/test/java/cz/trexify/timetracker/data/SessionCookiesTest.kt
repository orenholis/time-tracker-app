package cz.trexify.timetracker.data

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionCookiesTest {
    private val url = "https://crm.example.test/api/session".toHttpUrl()

    @Test
    fun receivedCookieIsSentOnlyToMatchingHostPathAndProtocol() {
        val jar = SessionCookies()

        jar.saveFromResponse(url, listOf(Cookie.parse(url, "sid=demo; Path=/api; Secure; HttpOnly")!!))

        assertEquals("demo", jar.loadForRequest(url).single().value)
        assertTrue(jar.loadForRequest("https://other.example.test/api/session".toHttpUrl()).isEmpty())
        assertTrue(jar.loadForRequest("https://crm.example.test/public".toHttpUrl()).isEmpty())
        assertTrue(jar.loadForRequest("http://crm.example.test/api/session".toHttpUrl()).isEmpty())
    }

    @Test
    fun snapshotRestoresSessionCookieAfterAppRestart() {
        val beforeRestart = SessionCookies()

        beforeRestart.saveFromResponse(url, listOf(Cookie.parse(url, "sid=demo; Path=/api; HttpOnly")!!))

        val afterRestart = SessionCookies()
        afterRestart.restore(url, beforeRestart.snapshot())

        assertEquals("demo", afterRestart.loadForRequest(url).single().value)
        assertTrue(afterRestart.loadForRequest(url).single().httpOnly)

        afterRestart.clear()

        assertTrue(afterRestart.loadForRequest(url).isEmpty())
        assertNull(afterRestart.snapshot())
    }

    @Test
    fun serverCanReplaceAndDeleteSessionCookie() {
        val jar = SessionCookies()

        jar.saveFromResponse(url, listOf(Cookie.parse(url, "sid=old; Path=/api")!!))
        jar.saveFromResponse(url, listOf(Cookie.parse(url, "sid=new; Path=/api")!!))

        assertEquals("new", jar.loadForRequest(url).single().value)

        jar.saveFromResponse(url, listOf(Cookie.parse(url, "sid=; Path=/api; Max-Age=0")!!))

        assertTrue(jar.loadForRequest(url).isEmpty())
        assertNull(jar.snapshot())
    }

    @Test
    fun expiredOrUnrelatedStoredCookieIsNotRestored() {
        val jar = SessionCookies()

        jar.restore(url, "sid=old; Path=/api; Expires=Thu, 01 Jan 1970 00:00:00 GMT")
        assertTrue(jar.loadForRequest(url).isEmpty())

        jar.restore(url, "unrelated=value; Path=/api")
        assertNull(jar.snapshot())
    }
}
