package cz.trexify.timetracker

import android.content.Context
import cz.trexify.timetracker.data.AuthRepository
import cz.trexify.timetracker.data.CrmClient
import cz.trexify.timetracker.data.HistoryRepository
import cz.trexify.timetracker.data.ProjectsRepository
import cz.trexify.timetracker.data.SessionStore
import cz.trexify.timetracker.data.StatisticsRepository
import cz.trexify.timetracker.data.TrackingApi
import cz.trexify.timetracker.data.TrackingRepository

class AppContainer(context: Context) {
    private val client = CrmClient(BuildConfig.API_BASE_URL)
    private val sessionStore = SessionStore(context.applicationContext)
    private val trackingApi = client.retrofit.create(TrackingApi::class.java)

    val authRepository = AuthRepository(sessionStore, client)
    val projectsRepository = ProjectsRepository(trackingApi)
    val trackingRepository = TrackingRepository(trackingApi)
    val statisticsRepository = StatisticsRepository(trackingApi)
    val historyRepository = HistoryRepository(trackingApi)
}
