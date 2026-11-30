package cz.trexify.timetracker.data

import java.time.LocalDate

class StatisticsRepository(
    private val api: TrackingApi,
) {
    suspend fun summary(): TimeSummary = api.summary()

    suspend fun entries(
        from: LocalDate,
        to: LocalDate,
        projectId: Long? = null,
    ): List<TimeEntry> {
        require(!to.isBefore(from)) { "Konec období nesmí být před začátkem." }
        require(projectId == null || projectId > 0) { "Neplatný projekt." }

        return api.entries(from.toString(), to.toString(), projectId)
    }
}
