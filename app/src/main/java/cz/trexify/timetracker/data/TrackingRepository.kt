package cz.trexify.timetracker.data

import cz.trexify.timetracker.R

class TrackingRepository(private val api: TrackingApi) {
    suspend fun metadata(): TrackingMetadata = api.metadata()

    suspend fun start(entry: StartTimeEntry): TimeEntry {
        validateDetails(entry.projectId, entry.title)

        return api.start(entry)
    }

    suspend fun stop(id: Long): TimeEntry = api.stop(id)

    suspend fun findEntry(entry: TimeEntry): TimeEntry? {
        val date = entry.startedAt.take(10)

        return api.entries(date, date).find { it.id == entry.id }
    }

    suspend fun save(entry: NewTimeEntry): TimeEntry {
        validateDetails(entry.projectId, entry.title)
        if (entry.durationMinutes !in 1..5_256_000)
            throw ValidationException(R.string.validation_duration)

        return api.createEntry(entry)
    }

    private fun validateDetails(projectId: Long, title: String) {
        if (projectId <= 0) throw ValidationException(R.string.validation_project_required)
        if (title.isBlank() || title.length > 255)
            throw ValidationException(R.string.validation_title)
    }
}
