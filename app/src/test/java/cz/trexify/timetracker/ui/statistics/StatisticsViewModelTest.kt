package cz.trexify.timetracker.ui.statistics

import cz.trexify.timetracker.data.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val api = FakeApi()
    private lateinit var model: StatisticsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        model = StatisticsViewModel(StatisticsRepository(api))
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun appliesInclusivePeriodsAndProjectFilter() = runTest(dispatcher) {
        val today = LocalDate.now(ZoneId.of("Europe/Prague"))
        for ((period, days) in listOf(
            FiltrationTimePeriod.TODAY to 0L,
            FiltrationTimePeriod.YESTERDAY to 0L,
            FiltrationTimePeriod.LAST_7_DAYS to 6L,
            FiltrationTimePeriod.LAST_30_DAYS to 29L,
            FiltrationTimePeriod.LAST_90_DAYS to 89L,
        )) {
            model.setFiltration(period, 2)
            assertTrue(model.state.value.isLoadingEntries)
            advanceUntilIdle()
            val to = if (period == FiltrationTimePeriod.YESTERDAY) today.minusDays(1) else today
            assertEquals(Triple(to.minusDays(days).toString(), to.toString(), 2L), api.query)
            assertFalse(model.state.value.requiresRefresh)
            assertFalse(model.state.value.isLoadingEntries)
        }
    }

    @Test
    fun retriesEntriesAfterFailure() = runTest(dispatcher) {
        api.fail = true
        model.loadEntries()
        advanceUntilIdle()
        assertNotNull(model.state.value.entriesError)
        assertTrue(model.state.value.requiresRefresh)
        assertFalse(model.state.value.isLoadingEntries)

        api.fail = false
        model.loadEntries()
        advanceUntilIdle()
        assertNull(model.state.value.entriesError)
        assertFalse(model.state.value.requiresRefresh)
        assertEquals(1, model.state.value.timeEntries.size)
    }

    @Test
    fun cancelsPreviousFilterRequest() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        api.gate = gate
        model.setFiltration(FiltrationTimePeriod.TODAY, 1)
        runCurrent()

        api.gate = null
        model.setFiltration(FiltrationTimePeriod.TODAY, 2)
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(2L, model.state.value.timeEntries.single().projectId)
        assertNull(model.state.value.entriesError)
        assertFalse(model.state.value.isLoadingEntries)
    }

    private class FakeApi : TrackingApi {
        var fail = false
        var gate: CompletableDeferred<Unit>? = null
        var query: Triple<String, String, Long?>? = null

        override suspend fun metadata(): TrackingMetadata {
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

        override suspend fun entries(from: String, to: String, projectId: Long?): List<TimeEntry> {
            query = Triple(from, to, projectId)
            gate?.await()
            if (fail) throw IOException("Offline")
            return listOf(TimeEntry(1, projectId, "Projekt", "Práce", null, "${from}T10:00:00", 30))
        }

        override suspend fun start(entry: StartTimeEntry): TimeEntry = error("Not used")
        override suspend fun stop(id: Long, body: Map<String, String>): TimeEntry = error("Not used")
        override suspend fun createEntry(entry: NewTimeEntry): TimeEntry = error("Not used")
    }
}
