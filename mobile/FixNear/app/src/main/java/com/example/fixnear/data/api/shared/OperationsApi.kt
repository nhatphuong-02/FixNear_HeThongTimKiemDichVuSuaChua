package com.example.fixnear.data.api.shared

import com.example.fixnear.data.dto.operations.*
import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.*

interface OperationsApi {
    @GET("api/fees/preview")
    suspend fun previewFees(
        @Query("shopId") shop: Int,
        @Query("repairMethod") method: Int,
    ): Response<com.example.fixnear.data.dto.repair.BookingFees>

    @GET("api/shops/{id}/payment-account")
    suspend fun bank(@Path("id") shop: Int): Response<BankSnapshot>

    @GET("api/work-shifts")
    suspend fun shifts(
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("shopId") shop: Int? = null,
    ): Response<ShiftCalendar>

    @POST("api/work-shifts/shops/{id}")
    suspend fun shift(@Path("id") shop: Int, @Body input: ShiftInput): Response<JsonObject>

    @DELETE("api/work-shifts/shops/{shop}/{id}")
    suspend fun cancelShift(@Path("shop") shop: Int, @Path("id") id: Int): Response<Unit>

    @GET("api/revenue")
    suspend fun revenue(
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("shopId") shop: Int?,
    ): Response<RevenueReport>

    @GET("api/fees/shops/{id}") suspend fun fee(@Path("id") shop: Int): Response<TravelFee>

    @PUT("api/fees/shops/{id}")
    suspend fun fee(@Path("id") shop: Int, @Body input: FeeInput): Response<TravelFee>

    @GET("api/fees/settlements")
    suspend fun settlements(
        @Query("shopId") shop: Int?,
        @Query("page") page: Int,
        @Query("settled") settled: Boolean? = null,
    ): Response<PageResult<FeeSettlement>>

    @PUT("api/shops/{id}/payment-account")
    suspend fun bank(@Path("id") shop: Int, @Body input: BankInput): Response<JsonObject>

    @GET("api/complaints")
    suspend fun complaints(
        @Query("page") page: Int,
        @Query("shopId") shop: Int? = null,
    ): Response<PageResult<ComplaintRecord>>

    @GET("api/complaints/{id}")
    suspend fun complaint(@Path("id") id: Int): Response<ComplaintDetail>

    @POST("api/complaints") suspend fun complain(@Body input: ComplaintInput): Response<JsonObject>

    @POST("api/complaints/{id}/reply")
    suspend fun reply(@Path("id") id: Int, @Body input: NoteInput): Response<JsonObject>

    @GET("api/catalog-proposals")
    suspend fun proposals(
        @Query("page") page: Int,
        @Query("shopId") shop: Int?,
    ): Response<PageResult<CatalogProposal>>

    @GET("api/catalog-proposals/{id}")
    suspend fun proposal(@Path("id") id: Int): Response<ProposalDetail>

    @POST("api/catalog-proposals/shops/{id}")
    suspend fun propose(
        @Path("id") shop: Int,
        @Body input: ProposalInput,
    ): Response<CatalogProposal>

    @PUT("api/catalog-proposals/{id}")
    suspend fun revise(@Path("id") id: Int, @Body input: ProposalInput): Response<CatalogProposal>

    @POST("api/catalog-proposals/{id}/cancel")
    suspend fun cancelProposal(@Path("id") id: Int): Response<Unit>
}
