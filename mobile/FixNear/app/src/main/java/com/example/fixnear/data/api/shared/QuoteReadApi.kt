package com.example.fixnear.data.api.shared

import com.example.fixnear.data.dto.quote.*
import retrofit2.Response
import retrofit2.http.*

interface QuoteReadApi {
    @PATCH("api/quotes/{id}/send")
    suspend fun send(@Path("id") id: Int): Response<com.google.gson.JsonObject>

    @GET("api/quotes/{id}") suspend fun detail(@Path("id") id: Int): Response<QuoteReadEnvelope>

    @GET("api/quotes/{id}/versions")
    suspend fun versions(
        @Path("id") id: Int,
        @Query("page") page: Int,
    ): Response<QuoteVersionEnvelope>
}
