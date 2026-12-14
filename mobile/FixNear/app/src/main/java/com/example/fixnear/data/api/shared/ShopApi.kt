package com.example.fixnear.data.api.shared

import com.example.fixnear.data.api.auth.*
import com.example.fixnear.data.api.customer.*
import com.example.fixnear.data.api.manager.*
import com.example.fixnear.data.api.technician.*
import com.example.fixnear.data.dto.common.ApiResponse
import com.example.fixnear.data.dto.shop.ShopListResponse
import com.example.fixnear.data.dto.shop.ShopProfileResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path

interface ShopApi {

    @GET("api/shops/me")
    suspend fun getMyShops(
        @Header("Authorization") authorization: String
    ): Response<ApiResponse<List<ShopListResponse>>>

    @GET("api/shops/{shopId}/profile")
    suspend fun getShopProfile(
        @Header("Authorization") authorization: String,
        @Path("shopId") shopId: Int,
    ): Response<ApiResponse<ShopProfileResponse>>
}
