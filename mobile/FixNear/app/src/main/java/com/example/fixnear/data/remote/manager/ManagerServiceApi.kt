package com.example.fixnear.data.remote.manager

import com.example.fixnear.data.model.manager.AddShopServiceRequest
import com.example.fixnear.data.model.manager.AddServicePriceRequest
import com.example.fixnear.data.model.manager.UpdateShopServiceRequest
import com.example.fixnear.data.model.manager.UpdateServicePriceRequest
import com.google.gson.JsonElement
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.PUT

interface ManagerServiceApi {

    @GET("api/manager/services")
    suspend fun getSystemServices(
        @Header("Authorization") token: String
    ): Response<JsonElement>

    @GET("api/manager/shops/{shopId}/services")
    suspend fun getShopServices(
        @Header("Authorization") token: String,
        @Path("shopId") shopId: Int,
        @Query("managerId") managerId: Int
    ): Response<JsonElement>

    @POST("api/manager/shops/{shopId}/services")
    suspend fun addShopService(
        @Header("Authorization") token: String,
        @Path("shopId") shopId: Int,
        @Query("managerId") managerId: Int,
        @Body request: AddShopServiceRequest
    ): Response<JsonElement>

    @PUT("api/manager/shops/{shopId}/services/{shopServiceId}")
    suspend fun updateShopService(
        @Header("Authorization") token: String,
        @Path("shopId") shopId: Int,
        @Path("shopServiceId") shopServiceId: Int,
        @Body request: UpdateShopServiceRequest
    ): Response<JsonElement>

    @GET("api/manager/service-prices")
    suspend fun getServicePrices(
        @Header("Authorization") token: String,
        @Query("managerId") managerId: Int,
        @Query("shopId") shopId: Int,
        @Query("includeHistory") includeHistory: Boolean = false
    ): Response<JsonElement>

    @POST("api/manager/service-prices")
    suspend fun addServicePrice(
        @Header("Authorization") token: String,
        @Query("managerId") managerId: Int,
        @Query("shopId") shopId: Int,
        @Body request: AddServicePriceRequest
    ): Response<JsonElement>

    @PUT("api/manager/service-prices/{servicePriceId}")
    suspend fun updateServicePrice(
        @Header("Authorization") token: String,
        @Path("servicePriceId") servicePriceId: Int,
        @Query("shopId") shopId: Int,
        @Body request: UpdateServicePriceRequest
    ): Response<JsonElement>

    @GET("api/shops/{shopId}/profile")
    suspend fun getShopProfile(
        @Header("Authorization") token: String,
        @Path("shopId") shopId: Int
    ): Response<JsonElement>
}