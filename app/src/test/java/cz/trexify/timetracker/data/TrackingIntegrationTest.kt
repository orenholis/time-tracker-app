package cz.trexify.timetracker.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

class TrackingIntegrationTest {
    @Test
    fun sharedSessionLoadsProjectsSavesEntriesAndStopsWorkingAfterLogout() = runBlocking {
        val baseUrl = System.getProperty("mockApiUrl").orEmpty()
        assumeTrue("Vyžaduje -PmockApiUrl=http://127.0.0.1:PORT/api/", baseUrl.isNotBlank())

        val client = CrmClient(baseUrl)
        val auth = client.retrofit.create(AuthApi::class.java)
        val tracking = TrackingRepository(client.retrofit.create(TrackingApi::class.java))
        val projectRepository = ProjectsRepository(client.retrofit.create(TrackingApi::class.java))
        val entries = client.retrofit.create(EntriesApi::class.java)
        val createdIds = mutableListOf<Long>()

        auth.login(Credentials("demo@example.test", "demo1234"))

        try {
            val projects = projectRepository.projects().filter { it.isActive }
            assertTrue(projects.isNotEmpty())
            assertTrue(projects.all { it.isActive })

            val api = client.retrofit.create(TrackingApi::class.java)
            val active = tracking.start(StartTimeEntry(projects.first().id, "Obnovení timeru", "Test pádu aplikace"))
            createdIds.add(active.id)
            assertTrue(active.isRunning)
            assertEquals(active.id, api.metadata().activeTimer?.id)

            val reopened = CrmClient(baseUrl)
            reopened.cookies.restore(reopened.url, client.cookies.snapshot())
            val reopenedApi = reopened.retrofit.create(TrackingApi::class.java)
            assertEquals(active, reopenedApi.metadata().activeTimer)

            val stopped = reopenedApi.stop(active.id)
            assertEquals(active.id, stopped.id)
            assertTrue(!stopped.isRunning)
            assertEquals(null, reopenedApi.metadata().activeTimer)

            val drafts = listOf(
                NewTimeEntry(projects.first().id, "Integrační test – ručně", "Popis práce", "2026-11-22T00:00:00", 90),
                NewTimeEntry(projects.last().id, "Integrační test – časovač", null, "2026-11-22T14:35:12", 2),
            )

            for (draft in drafts) {
                val saved = tracking.save(draft)
                createdIds.add(saved.id)

                assertEquals(draft.projectId, saved.projectId)
                assertEquals(draft.title, saved.title)
                assertEquals(draft.note, saved.note)
                assertEquals(draft.startedAt, saved.startedAt)
                assertEquals(draft.durationMinutes, saved.durationMinutes)

                val stored = entries.list("2026-11-22", "2026-11-22").single { it.id == saved.id }
                assertEquals(saved, stored)
            }
        } finally {
            createdIds.forEach { entries.delete(it) }
            auth.logout()
        }

        try {
            projectRepository.projects()
            throw AssertionError("Po odhlášení API nesmí přijmout požadavek.")
        } catch (error: HttpException) {
            assertEquals(401, error.code())
        }
    }

    interface EntriesApi {
        @GET("crm/time-entries")
        suspend fun list(@Query("from") from: String, @Query("to") to: String): List<TimeEntry>

        @DELETE("crm/time-entries/{id}")
        suspend fun delete(@Path("id") id: Long): Map<String, Boolean>
    }
}
