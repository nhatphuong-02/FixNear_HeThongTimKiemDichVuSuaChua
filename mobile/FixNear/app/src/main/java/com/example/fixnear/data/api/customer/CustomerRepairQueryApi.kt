package com.example.fixnear.data.api.customer

import com.example.fixnear.data.api.auth.*
import com.example.fixnear.data.api.manager.*
import com.example.fixnear.data.api.shared.*
import com.example.fixnear.data.api.technician.*
import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface CustomerRepairQueryApi {
    @retrofit2.http.POST("api/customers/me/repair-requests/{request}/schedules/{schedule}/respond")
    suspend fun respondSchedule(
        @Header("Authorization") token: String,
        @Path("request") request: Int,
        @Path("schedule") schedule: Int,
        @retrofit2.http.Body input: com.google.gson.JsonObject,
    ): Response<JsonObject>

    @GET("api/customers/me/repair-requests")
    suspend fun getRequests(
        @Header("Authorization") token: String,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 10,
        @Query("status") status: Int? = null,
        @Query("keyword") keyword: String? = null,
    ): Response<JsonObject>

    @GET("api/customers/me/repair-requests/{repairRequestId}")
    suspend fun getDetail(
        @Header("Authorization") token: String,
        @Path("repairRequestId") id: Int,
    ): Response<JsonObject>

    @GET("api/customers/me/upcoming-schedules")
    suspend fun getUpcoming(@Header("Authorization") token: String): Response<JsonObject>
}
