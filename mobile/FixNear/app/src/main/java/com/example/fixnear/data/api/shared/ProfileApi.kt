package com.example.fixnear.data.api.shared

import com.example.fixnear.data.dto.profile.*
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.*

interface ProfileApi {
    @GET("api/profile/me") suspend fun me(): Response<PersonalProfile>

    @PUT("api/profile/me")
    suspend fun update(@Body input: PersonalProfileUpdate): Response<PersonalProfile>

    @Multipart
    @POST("api/profile/avatar")
    suspend fun avatar(@Part file: MultipartBody.Part): Response<com.google.gson.JsonObject>

    @DELETE("api/profile/avatar") suspend fun deleteAvatar(): Response<com.google.gson.JsonObject>
}
