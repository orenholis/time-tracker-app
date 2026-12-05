package cz.trexify.timetracker.data

import cz.trexify.timetracker.R
import java.time.LocalDate

class StatisticsRepository(private val api: TrackingApi) {
    suspend fun summary(): TimeSummary = api.summary()

    suspend fun entries(
        from: LocalDate,
        to: LocalDate,
        projectId: Long? = null,
    ): List<TimeEntry> {
        if (to.isBefore(from)) throw ValidationException(R.string.validation_period)
        if (projectId != null && projectId <= 0)
            throw ValidationException(R.string.validation_project)

        return api.entries(from.toString(), to.toString(), projectId)
    }
}
