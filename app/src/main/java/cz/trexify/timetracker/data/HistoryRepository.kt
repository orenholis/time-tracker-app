package cz.trexify.timetracker.data

import cz.trexify.timetracker.R
import java.time.LocalDate

class HistoryRepository(private val api: TrackingApi) {
    suspend fun entries(
        from: LocalDate,
        to: LocalDate,
        page: Int = 1,
        limit: Int = 100,
        projectId: Long? = null,
    ): TimeEntriesPage {
        if (to.isBefore(from)) throw ValidationException(R.string.validation_period)
        if (page < 1) throw ValidationException(R.string.validation_page)
        if (limit !in 1..100) throw ValidationException(R.string.validation_limit)
        if (projectId != null && projectId <= 0)
            throw ValidationException(R.string.validation_project)

        return api.listEntries(from.toString(), to.toString(), page, limit, projectId)
    }
}
