package com.example.fixnear.data.api.partner

import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.*

/** Các thao tác sở hữu cửa hàng dùng hợp đồng hiện tại của backend web. */
interface PartnerApi {
    @POST("api/partner-workflow/technician/verification")
    suspend fun verifyTechnician(): Response<JsonObject>

    @Multipart
    @POST("api/partner-workflow/technicians/specializations")
    suspend fun specializations(
        @Part services: List<okhttp3.MultipartBody.Part>,
        @Part("experienceYears") years: okhttp3.RequestBody?,
        @Part("introduction") introduction: okhttp3.RequestBody?,
        @Part evidence: List<okhttp3.MultipartBody.Part>,
    ): Response<JsonObject>

    @GET("api/partner-workflow/shops/{id}/application")
    suspend fun application(@Path("id") id: Int): Response<JsonObject>

    @PUT("api/partner-workflow/shops/{id}/application")
    suspend fun editApplication(@Path("id") id: Int, @Body body: JsonObject): Response<JsonObject>

    @GET("api/partner-workflow/requests/{id}")
    suspend fun requestDetail(@Path("id") id: Int): Response<JsonObject>

    @POST("api/partner-workflow/requests/{id}/{action}")
    suspend fun requestAction(
        @Path("id") id: Int,
        @Path("action") action: String,
    ): Response<JsonObject>

    @Multipart
    @POST("api/partner-workflow/requests/{id}/documents")
    suspend fun uploadDocument(
        @Path("id") id: Int,
        @Part("documentType") type: okhttp3.RequestBody,
        @Part file: okhttp3.MultipartBody.Part,
    ): Response<JsonObject>

    @GET("api/partner-workflow/documents/{id}")
    suspend fun document(@Path("id") id: Int): Response<okhttp3.ResponseBody>

    @POST("api/partner-workflow/shops/{id}/managers/owner-create")
    suspend fun createManager(@Path("id") id: Int, @Body body: JsonObject): Response<JsonObject>

    @POST("api/partner-workflow/shops/{id}/managers/{userId}/owner-activate")
    suspend fun activateManager(
        @Path("id") id: Int,
        @Path("userId") userId: Int,
        @Body body: JsonObject,
    ): Response<JsonObject>

    @POST("api/partner-workflow/shops/{id}/managers/{userId}/owner-resend")
    suspend fun resendManager(
        @Path("id") id: Int,
        @Path("userId") userId: Int,
    ): Response<JsonObject>

    @POST("api/partners/shops") suspend fun create(@Body body: JsonObject): Response<JsonObject>

    @GET("api/partner-workflow/me") suspend fun identity(): Response<JsonObject>

    @GET("api/partners/shops")
    suspend fun shops(
        @Query("page") page: Int,
        @Query("pageSize") size: Int = 20,
    ): Response<JsonObject>

    @GET("api/partner-workflow/requests")
    suspend fun requests(
        @Query("page") page: Int = 1,
        @Query("pageSize") size: Int = 20,
    ): Response<JsonObject>

    @POST("api/partner-workflow/shops/{id}/verification")
    suspend fun verify(@Path("id") id: Int): Response<JsonObject>

    @PUT("api/partner-workflow/shops/{id}/operational")
    suspend fun operational(@Path("id") id: Int, @Body active: Boolean): Response<JsonObject>

    @POST("api/partner-workflow/shops/{id}/closure")
    suspend fun close(@Path("id") id: Int, @Body body: JsonObject): Response<JsonObject>

    @POST("api/partner-workflow/shops/{id}/transfer")
    suspend fun transfer(@Path("id") id: Int, @Body body: JsonObject): Response<JsonObject>
}
