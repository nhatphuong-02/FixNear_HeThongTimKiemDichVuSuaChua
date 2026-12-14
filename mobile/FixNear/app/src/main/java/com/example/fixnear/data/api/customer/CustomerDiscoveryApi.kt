package com.example.fixnear.data.api.customer

import com.example.fixnear.data.api.auth.*
import com.example.fixnear.data.api.manager.*
import com.example.fixnear.data.api.shared.*
import com.example.fixnear.data.api.technician.*
import com.google.gson.JsonElement
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface CustomerDiscoveryApi {

    @GET("api/services/{serviceId}/shops")
    suspend fun getNearbyShops(
        @Path("serviceId") serviceId: Int,
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("radiusKm") radiusKm: Double = 10.0,
        @Query("keyword") keyword: String? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 10,
    ): Response<JsonElement>
}
