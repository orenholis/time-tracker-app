package cz.trexify.timetracker.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST

data class User(
    val id: Long,
    val email: String,
    val name: String?,
    val surname: String?
)

data class Session(val user: User)

data class Credentials(
    val email: String,
    val password: String
)

interface AuthApi {
    @POST("session")
    suspend fun login(@Body credentials: Credentials): Session

    @GET("session")
    suspend fun session(): Session

    @DELETE("session")
    suspend fun logout(): Response<Unit>
}
