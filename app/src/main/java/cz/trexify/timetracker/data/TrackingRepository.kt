package cz.trexify.timetracker.data

class TrackingRepository(
    private val api: TrackingApi = CrmClient.shared.retrofit.create(TrackingApi::class.java),
) {
    suspend fun metadata(): TrackingMetadata {
        val metadata = api.metadata()

        return metadata.copy(
            projects = metadata.projects.filter { it.isActive }.sortedBy { it.name.lowercase() }
        )
    }

    suspend fun projects(): List<Project> = metadata().projects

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
        require(entry.durationMinutes in 1..5_256_000) { "Neplatná délka záznamu." }

        return api.createEntry(entry)
    }

    private fun validateDetails(projectId: Long, title: String) {
        require(projectId > 0) { "Vyber projekt." }
        require(title.isNotBlank() && title.length <= 255) { "Název musí mít 1 až 255 znaků." }
    }

}
