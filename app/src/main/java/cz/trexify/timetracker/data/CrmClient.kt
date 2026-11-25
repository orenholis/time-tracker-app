package cz.trexify.timetracker.data

import cz.trexify.timetracker.BuildConfig
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class CrmClient(baseUrl: String) {
    val cookies = SessionCookies()
    val url = baseUrl.toHttpUrl()

    val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(url)
        .client(
            OkHttpClient.Builder()
                .cookieJar(cookies)
                .callTimeout(20, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()
        )
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    companion object {
        val shared: CrmClient by lazy { CrmClient(BuildConfig.API_BASE_URL) }
    }
}
