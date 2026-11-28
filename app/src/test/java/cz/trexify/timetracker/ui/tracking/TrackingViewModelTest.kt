package cz.trexify.timetracker.ui.tracking

import cz.trexify.timetracker.data.NewTimeEntry
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.data.StartTimeEntry
import cz.trexify.timetracker.data.TimeEntry
import cz.trexify.timetracker.data.TrackingApi
import cz.trexify.timetracker.data.TrackingMetadata
import cz.trexify.timetracker.data.TrackingRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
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
class TrackingViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val api = FakeTrackingApi()
    private lateinit var model: TrackingViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        model = TrackingViewModel(TrackingRepository(api))
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun refreshesTrackingAndCanRetryAfterNetworkFailure() = runTest(dispatcher) {
        api.fail = true
        model.refreshTracking()
        advanceUntilIdle()

        assertFalse(model.state.value.isRefreshing)
        assertNotNull(model.state.value.refreshError)

        api.fail = false
        model.refreshTracking()
        advanceUntilIdle()

        assertNull(model.state.value.refreshError)
        assertFalse(model.state.value.requiresRefresh)
    }

    @Test
    fun failedSaveDoesNotReportSuccessAndAllowsExplicitRetry() = runTest(dispatcher) {
        model.refreshTracking()
        advanceUntilIdle()
        api.fail = true
        model.save(draft)
        advanceUntilIdle()

        assertFalse(model.state.value.isSaving)
        assertNotNull(model.state.value.saveError)
        assertNull(model.state.value.savedEntry)

        api.fail = false
        model.save(draft)
        advanceUntilIdle()

        assertNull(model.state.value.saveError)
        assertEquals(draft.title, model.state.value.savedEntry?.title)
        assertEquals(2, api.saveCalls)

        model.acknowledgeSave()
        assertNull(model.state.value.savedEntry)
    }

    @Test
    fun doubleTapWhileSavingCreatesOnlyOneRequest() = runTest(dispatcher) {
        model.refreshTracking()
        advanceUntilIdle()
        api.gate = CompletableDeferred()
        model.save(draft)
        model.save(draft)
        advanceUntilIdle()

        assertTrue(model.state.value.isSaving)
        assertEquals(1, api.saveCalls)

        api.gate?.complete(Unit)
        advanceUntilIdle()

        assertFalse(model.state.value.isSaving)
        assertNotNull(model.state.value.savedEntry)

        model.save(draft)
        advanceUntilIdle()
        assertEquals(1, api.saveCalls)
    }

    @Test
    fun invalidDraftIsRejectedBeforeSendingRequest() = runTest(dispatcher) {
        model.refreshTracking()
        advanceUntilIdle()
        model.save(draft.copy(durationMinutes = 0))
        advanceUntilIdle()

        assertEquals(0, api.saveCalls)
        assertNotNull(model.state.value.saveError)
    }

    @Test
    fun newViewModelRestoresAndStopsExistingServerTimer() = runTest(dispatcher) {
        model.refreshTracking()
        advanceUntilIdle()
        model.start(StartTimeEntry(1, "Práce", null))
        advanceUntilIdle()
        assertTrue(model.state.value.activeTimer?.isRunning == true)

        val reopened = TrackingViewModel(TrackingRepository(api))
        reopened.refreshTracking()
        advanceUntilIdle()
        assertEquals(model.state.value.activeTimer, reopened.state.value.activeTimer)

        reopened.stop()
        advanceUntilIdle()
        assertNull(reopened.state.value.activeTimer)
        assertEquals(43L, reopened.state.value.savedEntry?.id)
        assertEquals(1, api.startCalls)
    }

    @Test
    fun lostStartResponseRestoresCreatedTimerWithoutStartingAnother() = runTest(dispatcher) {
        model.refreshTracking()
        advanceUntilIdle()
        api.loseStartResponse = true
        model.start(StartTimeEntry(1, "Práce", null))
        advanceUntilIdle()

        assertEquals(43L, model.state.value.activeTimer?.id)
        assertFalse(model.state.value.requiresRefresh)
        model.start(StartTimeEntry(1, "Druhá práce", null))
        assertEquals(1, api.startCalls)
    }

    @Test
    fun lostStopResponseFindsCompletedEntry() = runTest(dispatcher) {
        model.refreshTracking()
        advanceUntilIdle()
        model.start(StartTimeEntry(1, "Práce", null))
        advanceUntilIdle()
        api.loseStopResponse = true
        model.stop()
        advanceUntilIdle()

        assertNull(model.state.value.activeTimer)
        assertEquals(43L, model.state.value.savedEntry?.id)
        assertFalse(model.state.value.requiresRefresh)
    }

    @Test
    fun offlineStartRequiresSuccessfulRefreshBeforeAnotherAttempt() = runTest(dispatcher) {
        model.refreshTracking()
        advanceUntilIdle()
        api.fail = true
        model.start(StartTimeEntry(1, "Práce", null))
        advanceUntilIdle()
        assertTrue(model.state.value.requiresRefresh)

        model.start(StartTimeEntry(1, "Práce", null))
        assertEquals(1, api.startCalls)

        api.fail = false
        model.refreshTracking()
        advanceUntilIdle()
        assertFalse(model.state.value.requiresRefresh)
    }

    private val draft = NewTimeEntry(1, "Práce", "Popis", "2026-11-22T10:00:00", 45)

    private class FakeTrackingApi : TrackingApi {
        var fail = false
        var active: TimeEntry? = null
        var stopped: TimeEntry? = null
        var loseStartResponse = false
        var loseStopResponse = false
        var startCalls = 0
        var saveCalls = 0
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun metadata(): TrackingMetadata {
            if (fail) throw IOException("Offline")

            return TrackingMetadata(
                listOf(
                    Project(1, "Web", true),
                    Project(2, "Aplikace", true),
                    Project(3, "Archiv", false),
                ),
                active,
            )
        }

        override suspend fun start(entry: StartTimeEntry): TimeEntry {
            startCalls++
            if (fail) throw IOException("Offline")

            val timer = TimeEntry(43, entry.projectId, "Web", entry.title, entry.note, "2026-11-25T10:00:00", 0, true)
            active = timer
            if (loseStartResponse) throw IOException("Odpověď nedoručena")

            return timer
        }

        override suspend fun stop(id: Long, body: Map<String, String>): TimeEntry {
            if (fail) throw IOException("Offline")

            val timer = requireNotNull(active).copy(isRunning = false, durationMinutes = 10)
            active = null
            stopped = timer
            if (loseStopResponse) throw IOException("Odpověď nedoručena")

            return timer
        }

        override suspend fun listEntries(
            from: String,
            to: String,
            page: Int,
            limit: Int,
            projectId: Long?,
        ): cz.trexify.timetracker.data.TimeEntriesPage = error("Not used")

        override suspend fun entries(from: String, to: String, projectId: Long?): List<TimeEntry> =
            listOfNotNull(stopped, active).filter { projectId == null || it.projectId == projectId }

        override suspend fun createEntry(entry: NewTimeEntry): TimeEntry {
            saveCalls++
            gate?.await()
            if (fail) throw IOException("Offline")

            return TimeEntry(42, entry.projectId, "Web", entry.title, entry.note, entry.startedAt, entry.durationMinutes)
        }
    }
}
