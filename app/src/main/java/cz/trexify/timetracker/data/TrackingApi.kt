package cz.trexify.timetracker.data

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

data class Project(
    val id: Long,
    val name: String,
    @SerializedName("is_active") val isActive: Boolean,
)

data class TrackingMetadata(
    val projects: List<Project>,
    @SerializedName("active_timer") val activeTimer: TimeEntry? = null,
)

data class StartTimeEntry(
    @SerializedName("project_id") val projectId: Long,
    val title: String,
    val note: String?,
)

data class NewTimeEntry(
    @SerializedName("project_id") val projectId: Long,
    val title: String,
    val note: String?,
    @SerializedName("started_at") val startedAt: String,
    @SerializedName("duration_minutes") val durationMinutes: Long,
)

data class TimeEntry(
    val id: Long,
    @SerializedName("project_id") val projectId: Long?,
    @SerializedName("project_name") val projectName: String?,
    val title: String,
    val note: String?,
    @SerializedName("started_at") val startedAt: String,
    @SerializedName("duration_minutes") val durationMinutes: Long,
    @SerializedName("is_running") val isRunning: Boolean = false,
)

data class TimeEntriesPage(
    val items: List<TimeEntry>,
    val page: Int,
    val limit: Int,
    val total: Int,
    @SerializedName("total_pages") val totalPages: Int,
    @SerializedName("has_next") val hasNext: Boolean,
)

data class TimeSummary(
    val date: String,
    val timezone: String,
    @SerializedName("day_minutes") val dayMinutes: Long,
    @SerializedName("week_minutes") val weekMinutes: Long,
    @SerializedName("month_minutes") val monthMinutes: Long,
)

interface TrackingApi {
    @GET("crm/time-tracking/meta")
    suspend fun metadata(): TrackingMetadata

    @GET("crm/time-tracking/summary")
    suspend fun summary(): TimeSummary

    @POST("crm/time-entries/start")
    suspend fun start(@Body entry: StartTimeEntry): TimeEntry

    @POST("crm/time-entries/{id}/stop")
    suspend fun stop(@Path("id") id: Long, @Body body: Map<String, String> = emptyMap()): TimeEntry

    @GET("crm/time-entries")
    suspend fun entries(
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("project_id") projectId: Long? = null,
    ): List<TimeEntry>

    @GET("crm/time-entries")
    suspend fun listEntries(
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("page") page: Int,
        @Query("limit") limit: Int = 20,
        @Query("project_id") projectId: Long? = null,
    ): TimeEntriesPage

    @POST("crm/time-entries")
    suspend fun createEntry(@Body entry: NewTimeEntry): TimeEntry
}
