package cz.trexify.timetracker.data

import java.time.LocalDate

class HistoryRepository(
    private val api: TrackingApi,
) {
    suspend fun entries(
        from: LocalDate,
        to: LocalDate,
        page: Int = 1,
        limit: Int = 100,
        projectId: Long? = null,
    ): TimeEntriesPage {
        require(!to.isBefore(from)) { "Konec období nesmí být před začátkem." }
        require(page >= 1) { "Stránka musí být alespoň 1." }
        require(limit in 1..100) { "Limit musí být mezi 1 a 100." }
        require(projectId == null || projectId > 0) { "Neplatný projekt." }

        return api.listEntries(from.toString(), to.toString(), page, limit, projectId)
    }
}
