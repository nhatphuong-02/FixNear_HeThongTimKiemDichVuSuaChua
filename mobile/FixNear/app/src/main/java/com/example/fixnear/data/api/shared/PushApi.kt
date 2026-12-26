package com.example.fixnear.data.api.shared

import com.example.fixnear.data.dto.notification.*
import retrofit2.Response
import retrofit2.http.*

interface PushApi {
    @POST("api/push/devices")
    suspend fun register(@Body input: PushDeviceInput): Response<PushDevice>

    @GET("api/push/devices") suspend fun devices(): Response<List<PushDevice>>

    @DELETE("api/push/devices/{id}") suspend fun unregister(@Path("id") id: Int): Response<Unit>

    @GET("api/notifications/me/{id}")
    suspend fun notification(@Path("id") id: Int): Response<NotificationDetail>
}
