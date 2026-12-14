package com.example.fixnear.core.network

import com.example.fixnear.core.session.SessionManager
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.util.concurrent.TimeUnit
import okhttp3.*

/**
 * Refresh dùng client riêng để tránh vòng lặp 401; chỉ một request xoay token tại một thời điểm.
 */
class SessionAuthenticator(private val session: () -> SessionManager?) : Authenticator {
    private val refreshLock = Any()
    private val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.priorResponse() != null) return null
        val origin = HttpUrl.parse(ApiConfig.BASE_URL) ?: return null
        val target = response.request().url()
        if (
            target.host() != origin.host() ||
                target.port() != origin.port() ||
                target.scheme() != origin.scheme()
        )
            return null
        val store = session() ?: return null
        return synchronized(refreshLock) {
            val current =
                store.getToken()?.removePrefix("Bearer ")?.takeIf { it.isNotBlank() }
                    ?: return@synchronized null
            // Request khác đã refresh trong lúc request này chờ khóa.
            if (response.request().header("Authorization") != "Bearer $current")
                return@synchronized response
                    .request()
                    .newBuilder()
                    .header("Authorization", "Bearer $current")
                    .build()
            val refresh = store.getRefreshToken() ?: return@synchronized null
            val userId = store.getUserId()
            val role = store.getRoleType()
            try {
                val json = JsonObject().apply { addProperty("refreshToken", refresh) }
                val input = RequestBody.create(MediaType.parse("application/json"), json.toString())
                val request =
                    Request.Builder()
                        .url(ApiConfig.BASE_URL + "api/auth/refresh")
                        .post(input)
                        .build()
                client.newCall(request).execute().use { result ->
                    if (!result.isSuccessful) return@synchronized null
                    val data =
                        JsonParser.parseString(result.body()?.string() ?: "{}")
                            .asJsonObject
                            .getAsJsonObject("data") ?: return@synchronized null
                    val token =
                        data.get("token")?.asString?.takeIf { it.isNotBlank() }
                            ?: return@synchronized null
                    val next =
                        data.get("refreshToken")?.asString?.takeIf { it.isNotBlank() }
                            ?: return@synchronized null
                    if (
                        data.get("userId")?.asInt != userId ||
                            data.get("roleType")?.asInt != role ||
                            !store.rotateSession(refresh, userId, role, token, next)
                    )
                        return@synchronized null
                    response.request().newBuilder().header("Authorization", "Bearer $token").build()
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}
