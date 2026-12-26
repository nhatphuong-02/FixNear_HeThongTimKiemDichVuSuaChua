package com.example.fixnear.data.api.shared

import com.example.fixnear.data.dto.operations.*
import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.*

interface ShopCatalogApi {
    @GET("api/shops/{shop}/{kind}")
    suspend fun configured(
        @Path("shop") shop: Int,
        @Path("kind") kind: String,
        @Query("page") page: Int,
        @Query("keyword") keyword: String?,
    ): Response<ShopCatalogPage>

    @GET("api/shops/{shop}/{kind}/catalog")
    suspend fun catalog(
        @Path("shop") shop: Int,
        @Path("kind") kind: String,
        @Query("page") page: Int,
        @Query("keyword") keyword: String?,
        @Query("added") added: Boolean = false,
    ): Response<ShopCatalogPage>

    @POST("api/shops/{shop}/{kind}")
    suspend fun add(
        @Path("shop") shop: Int,
        @Path("kind") kind: String,
        @Body input: AddShopCatalog,
    ): Response<JsonObject>

    @PUT("api/shops/{shop}/{kind}/{id}")
    suspend fun update(
        @Path("shop") shop: Int,
        @Path("kind") kind: String,
        @Path("id") id: Int,
        @Body input: UpdateShopCatalog,
    ): Response<JsonObject>
}
