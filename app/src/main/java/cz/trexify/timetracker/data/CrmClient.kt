package cz.trexify.timetracker.data

import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okio.BufferedSink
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
                    .retryOnConnectionFailure(true)
                    .addInterceptor { chain ->
                        val request = chain.request()
                        val body = request.body
                        if (body == null) {
                            chain.proceed(request)
                        } else {
                            val oneShotBody =
                                object : RequestBody() {
                                    override fun contentType() = body.contentType()
                                    override fun contentLength() = body.contentLength()
                                    override fun writeTo(sink: BufferedSink) = body.writeTo(sink)
                                    override fun isOneShot() = true
                                }
                            chain.proceed(
                                request.newBuilder().method(request.method, oneShotBody).build()
                            )
                        }
                    }
                    .build()
            )
            .addConverterFactory(GsonConverterFactory.create())
            .build()
}
