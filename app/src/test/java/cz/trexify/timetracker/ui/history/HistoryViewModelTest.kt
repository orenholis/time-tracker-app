package cz.trexify.timetracker.ui.history

import cz.trexify.timetracker.data.HistoryRepository
import cz.trexify.timetracker.data.NewTimeEntry
import cz.trexify.timetracker.data.StartTimeEntry
import cz.trexify.timetracker.data.TimeEntriesPage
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
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val api = FakeApi()
    private lateinit var model: HistoryViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        model = HistoryViewModel(HistoryRepository(api))
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun defaultsToCurrentMonthAndStartsNewFiltersAtPageOne() = runTest(dispatcher) {
        model.loadEntries()
        advanceUntilIdle()
        val today = LocalDate.now(ZoneId.of("Europe/Prague"))
        assertEquals(Query(today.withDayOfMonth(1).toString(), today.toString(), 1, 100, null), api.query)

        model.loadEntries(page = 2)
        advanceUntilIdle()
        assertEquals(2, model.state.value.page)

        model.setFiltration(LocalDate.parse("2025-06-01"), LocalDate.parse("2025-06-30"), 2)
        assertNull(model.state.value.timeEntries)
        assertTrue(model.state.value.isLoadingEntries)
        advanceUntilIdle()
        assertEquals(Query("2025-06-01", "2025-06-30", 1, 100, 2), api.query)
        assertEquals(1, model.state.value.page)
        assertFalse(model.state.value.requiresRefresh)
    }

    @Test
    fun invalidDatesAndPageAreReportedWithoutSendingRequest() = runTest(dispatcher) {
        model.setFiltration(LocalDate.parse("2025-06-30"), LocalDate.parse("2025-06-01"), null)
        advanceUntilIdle()
        assertNotNull(model.state.value.entriesError)
        assertFalse(model.state.value.isLoadingEntries)
        assertTrue(model.state.value.requiresRefresh)
        assertNull(api.query)

        model.setFiltration(null, null, null)
        advanceUntilIdle()
        api.query = null
        model.loadEntries(page = 0)
        advanceUntilIdle()
        assertNotNull(model.state.value.entriesError)
        assertNull(api.query)
    }

    @Test
    fun retriesTheSamePageAfterNetworkFailure() = runTest(dispatcher) {
        api.fail = true
        model.loadEntries(page = 2)
        advanceUntilIdle()
        assertNotNull(model.state.value.entriesError)
        assertFalse(model.state.value.isLoadingEntries)

        api.fail = false
        model.loadEntries()
        advanceUntilIdle()
        assertEquals(2, model.state.value.timeEntries?.page)
        assertNull(model.state.value.entriesError)
    }

    @Test
    fun cancelsPreviousSearchWhenFiltersChange() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        api.gate = gate
        model.setFiltration(null, null, 1)
        runCurrent()

        api.gate = null
        model.setFiltration(null, null, 2)
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(2L, model.state.value.timeEntries?.items?.single()?.projectId)
        assertFalse(model.state.value.isLoadingEntries)
        assertNull(model.state.value.entriesError)
    }

    @Test
    fun appendsNextPageOnlyOnceAndStopsAtEnd() = runTest(dispatcher) {
        model.loadEntries()
        advanceUntilIdle()

        model.loadNextPage()
        model.loadNextPage()
        assertEquals(listOf(1L), model.state.value.timeEntries?.items?.map { it.id })
        assertTrue(model.state.value.isLoadingEntries)
        advanceUntilIdle()
        assertEquals(listOf(1L, 2L), model.state.value.timeEntries?.items?.map { it.id })
        assertEquals(2, model.state.value.page)
        assertEquals(false, model.state.value.timeEntries?.hasNext)
        assertEquals(2, api.calls)

        model.loadNextPage()
        advanceUntilIdle()
        assertEquals(2, api.calls)

        model.setFiltration(null, null, 2)
        assertNull(model.state.value.timeEntries)
        advanceUntilIdle()
        assertEquals(listOf(1L), model.state.value.timeEntries?.items?.map { it.id })
        assertEquals(1, model.state.value.page)
    }

    @Test
    fun failedNextPageKeepsRowsAndCanRetryWithoutDuplicates() = runTest(dispatcher) {
        model.loadEntries()
        advanceUntilIdle()

        api.fail = true
        model.loadNextPage()
        advanceUntilIdle()
        assertNotNull(model.state.value.entriesError)
        assertFalse(model.state.value.isLoadingEntries)
        assertEquals(1, model.state.value.page)
        assertEquals(listOf(1L), model.state.value.timeEntries?.items?.map { it.id })

        api.fail = false
        model.loadNextPage()
        advanceUntilIdle()
        assertEquals(2, api.query?.page)
        assertEquals(listOf(1L, 2L), model.state.value.timeEntries?.items?.map { it.id })
        assertNull(model.state.value.entriesError)
    }

    private data class Query(val from: String, val to: String, val page: Int, val limit: Int, val projectId: Long?)

    private class FakeApi : TrackingApi {
        var query: Query? = null
        var gate: CompletableDeferred<Unit>? = null
        var fail = false
        var calls = 0

        override suspend fun listEntries(from: String, to: String, page: Int, limit: Int, projectId: Long?): TimeEntriesPage {
            calls++
            query = Query(from, to, page, limit, projectId)
            gate?.await()
            if (fail) throw IOException("Offline")
            val item = TimeEntry(page.toLong(), projectId, "Projekt", "Práce", null, "${from}T10:00:00", 30)
            return TimeEntriesPage(listOf(item), page, limit, 2, 2, page < 2)
        }

        override suspend fun metadata(): TrackingMetadata = error("Not used")
        override suspend fun entries(from: String, to: String, projectId: Long?): List<TimeEntry> = error("Not used")
        override suspend fun start(entry: StartTimeEntry): TimeEntry = error("Not used")
        override suspend fun stop(id: Long, body: Map<String, String>): TimeEntry = error("Not used")
        override suspend fun createEntry(entry: NewTimeEntry): TimeEntry = error("Not used")
    }
}
