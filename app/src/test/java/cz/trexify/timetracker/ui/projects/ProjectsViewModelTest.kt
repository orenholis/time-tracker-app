package cz.trexify.timetracker.ui.projects

import cz.trexify.timetracker.data.NewTimeEntry
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.data.ProjectsRepository
import cz.trexify.timetracker.data.StartTimeEntry
import cz.trexify.timetracker.data.TimeEntry
import cz.trexify.timetracker.data.TrackingApi
import cz.trexify.timetracker.data.TrackingMetadata
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val api = FakeApi()
    private lateinit var model: ProjectsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        model = ProjectsViewModel(ProjectsRepository(api))
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadsAllProjectsAndReusesThemUntilForcedRefresh() = runTest(dispatcher) {
        model.loadProjects()
        model.loadProjects()
        advanceUntilIdle()
        assertEquals(listOf(2L, 1L), model.state.value.projects.map { it.id })
        assertTrue(model.state.value.isLoaded)
        assertEquals(1, api.calls)

        model.loadProjects()
        advanceUntilIdle()
        assertEquals(1, api.calls)

        model.loadProjects(force = true)
        advanceUntilIdle()
        assertEquals(2, api.calls)
    }

    @Test
    fun allowsRetryAfterNetworkFailure() = runTest(dispatcher) {
        api.fail = true
        model.loadProjects()
        advanceUntilIdle()
        assertFalse(model.state.value.isLoading)
        assertFalse(model.state.value.isLoaded)
        assertNotNull(model.state.value.error)

        api.fail = false
        model.loadProjects()
        advanceUntilIdle()
        assertNull(model.state.value.error)
        assertTrue(model.state.value.isLoaded)
    }

    @Test
    fun keepsPreviousProjectsDuringRefreshAndAfterFailure() = runTest(dispatcher) {
        model.loadProjects()
        advanceUntilIdle()
        val previous = model.state.value.projects

        val gate = CompletableDeferred<Unit>()
        api.gate = gate
        api.fail = true
        model.loadProjects(force = true)
        runCurrent()
        assertTrue(model.state.value.isLoading)
        assertEquals(previous, model.state.value.projects)

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(model.state.value.isLoading)
        assertEquals(previous, model.state.value.projects)
        assertNotNull(model.state.value.error)
    }

    private class FakeApi : TrackingApi {
        var calls = 0
        var fail = false
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun metadata(): TrackingMetadata {
            calls++
            gate?.await()
            if (fail) throw IOException("Offline")
            return TrackingMetadata(listOf(Project(1, "Web", true), Project(2, "Archiv", false)))
        }

        override suspend fun listEntries(
            from: String,
            to: String,
            page: Int,
            limit: Int,
            projectId: Long?,
        ): cz.trexify.timetracker.data.TimeEntriesPage = error("Not used")

        override suspend fun entries(from: String, to: String, projectId: Long?): List<TimeEntry> = error("Not used")
        override suspend fun start(entry: StartTimeEntry): TimeEntry = error("Not used")
        override suspend fun stop(id: Long, body: Map<String, String>): TimeEntry = error("Not used")
        override suspend fun createEntry(entry: NewTimeEntry): TimeEntry = error("Not used")
    }
}
