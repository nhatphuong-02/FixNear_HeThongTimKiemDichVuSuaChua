package com.example.fixnear.data.api.shared

import com.example.fixnear.data.dto.warranty.*
import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.*

interface WarrantyApi {
    @GET("api/warranties")
    suspend fun warranties(
        @Query("page") page: Int,
        @Query("shopId") shopId: Int? = null,
        @Query("active") active: Boolean? = null,
    ): Response<WarrantyPage<WarrantyRecord>>

    @GET("api/warranties/{id}") suspend fun warranty(@Path("id") id: Int): Response<WarrantyDetail>

    @POST("api/warranties/{id}/requests")
    suspend fun claim(@Path("id") id: Int, @Body input: WarrantyClaim): Response<JsonObject>

    @GET("api/warranty-requests")
    suspend fun requests(
        @Query("page") page: Int,
        @Query("shopId") shopId: Int? = null,
        @Query("status") status: Int? = null,
    ): Response<WarrantyPage<WarrantyRequest>>

    @GET("api/warranty-requests/{id}")
    suspend fun request(@Path("id") id: Int): Response<WarrantyRequestDetail>

    @POST("api/warranty-requests/{id}/{action}")
    suspend fun action(
        @Path("id") id: Int,
        @Path("action") action: String,
        @Body input: WarrantyAction,
    ): Response<JsonObject>

    @POST("api/warranty-requests/{id}/inspection")
    suspend fun inspect(@Path("id") id: Int, @Body input: WarrantyInspection): Response<JsonObject>

    @POST("api/warranty-requests/{id}/feedback")
    suspend fun feedback(@Path("id") id: Int, @Body input: WarrantyFeedback): Response<JsonObject>

    @POST("api/warranty-requests/{id}/schedules")
    suspend fun schedule(
        @Path("id") id: Int,
        @Body input: WarrantyScheduleInput,
    ): Response<JsonObject>

    @POST("api/warranty-requests/{id}/schedules/{scheduleId}/respond")
    suspend fun respond(
        @Path("id") id: Int,
        @Path("scheduleId") schedule: Int,
        @Body input: WarrantyScheduleResponse,
    ): Response<JsonObject>

    @POST("api/warranty-requests/{id}/schedules/{scheduleId}/cancel")
    suspend fun cancelSchedule(
        @Path("id") id: Int,
        @Path("scheduleId") schedule: Int,
        @Body input: WarrantyAction,
    ): Response<JsonObject>

    @GET("api/warranty-schedules")
    suspend fun schedules(
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("page") page: Int,
        @Query("shopId") shopId: Int? = null,
    ): Response<WarrantyPage<WarrantySchedule>>

    @GET("api/shops/{id}/warranty-policies")
    suspend fun policies(
        @Path("id") shop: Int,
        @Query("kind") kind: Int,
        @Query("page") page: Int,
    ): Response<WarrantyPage<WarrantyPolicy>>

    @PUT("api/shops/{id}/warranty-policies/{kind}/{catalog}")
    suspend fun policy(
        @Path("id") shop: Int,
        @Path("kind") kind: Int,
        @Path("catalog") catalog: Int,
        @Body input: WarrantyPolicyInput,
    ): Response<JsonObject>

    @GET("api/shops/{id}/technicians")
    suspend fun technicians(@Path("id") shop: Int): Response<WarrantyTechnicians>
}
