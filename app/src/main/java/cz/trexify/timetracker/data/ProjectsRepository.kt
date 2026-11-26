package cz.trexify.timetracker.data

class ProjectsRepository(
    private val api: TrackingApi,
) {
    suspend fun projects(): List<Project> = api.metadata().projects.sortedBy { it.name.lowercase() }
}
