package com.example.fixnear.data.api.shared

import com.example.fixnear.data.dto.billing.*
import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.*

interface BillingApi {
    @GET("api/shops/{shop}/repair-requests/{repair}/billing")
    suspend fun manager(
        @Path("shop") shop: Int,
        @Path("repair") repair: Int,
    ): Response<BillingEnvelope>

    @GET("api/customers/me/repair-requests/{repair}/invoice")
    suspend fun customer(@Path("repair") repair: Int): Response<BillingEnvelope>

    @GET("api/invoices/{id}") suspend fun invoice(@Path("id") id: Int): Response<BillingEnvelope>

    @GET("api/payments/{id}") suspend fun payment(@Path("id") id: Int): Response<PaymentEnvelope>

    @GET("api/invoices/{id}/bank-transfer")
    suspend fun transfer(@Path("id") id: Int): Response<BankTransfer>

    @POST("api/invoices") suspend fun createInvoice(@Body input: CreateBill): Response<JsonObject>

    @POST("api/payments")
    suspend fun createPayment(@Body input: CreatePayment): Response<JsonObject>

    @PATCH("api/shops/{shop}/repairs/{repair}/accept-completion")
    suspend fun accept(@Path("shop") shop: Int, @Path("repair") repair: Int): Response<JsonObject>

    @PATCH("api/payments/{id}/confirm-bank-transfer")
    suspend fun confirmTransfer(
        @Path("id") id: Int,
        @Body input: ConfirmTransfer,
    ): Response<JsonObject>

    @PATCH("api/payments/{id}/confirm-cash")
    suspend fun confirmCash(@Path("id") id: Int): Response<JsonObject>

    @GET("api/shops/{shop}/repairs/{repair}/quotes")
    suspend fun quotes(
        @Path("shop") shop: Int,
        @Path("repair") repair: Int,
        @Query("page") page: Int,
    ): Response<QuoteChoices>
}
