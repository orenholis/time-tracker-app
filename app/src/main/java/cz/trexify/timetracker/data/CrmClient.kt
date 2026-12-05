package cz.trexify.timetracker.data

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class CrmClient(baseUrl: String) {
    val cookies = SessionCookies()
    val url = baseUrl.toHttpUrl()

    val retrofit: Retrofit =
        Retrofit.Builder()
            .baseUrl(url)
            .client(
                OkHttpClient.Builder()
                    .cookieJar(cookies)
                    .callTimeout(20, TimeUnit.SECONDS)
                    .retryOnConnectionFailure(false)
                    .addInterceptor { chain ->
                        val request = chain.request()
                        try {
                            chain.proceed(request)
                        } catch (error: IOException) {
                            if (request.method != "GET" || chain.call().isCanceled()) throw error

                            chain.proceed(request)
                        }
                    }
                    .build()
            )
            .addConverterFactory(GsonConverterFactory.create())
            .build()
}
