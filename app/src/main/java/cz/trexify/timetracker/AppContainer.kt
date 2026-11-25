package cz.trexify.timetracker

import android.content.Context
import cz.trexify.timetracker.data.AuthRepository
import cz.trexify.timetracker.data.CrmClient
import cz.trexify.timetracker.data.SessionStore
import cz.trexify.timetracker.data.TrackingApi
import cz.trexify.timetracker.data.TrackingRepository

class AppContainer(context: Context) {
    private val client = CrmClient(BuildConfig.API_BASE_URL)
    private val sessionStore = SessionStore(context.applicationContext)

    val authRepository = AuthRepository(sessionStore, client)
    val trackingRepository = TrackingRepository(client.retrofit.create(TrackingApi::class.java))
}
