package com.example.fixnear.data.api.customer

import com.example.fixnear.data.api.auth.*
import com.example.fixnear.data.api.manager.*
import com.example.fixnear.data.api.shared.*
import com.example.fixnear.data.api.technician.*
import com.example.fixnear.data.dto.customer.profile.CustomerProfileResponse
import com.example.fixnear.data.dto.customer.profile.UpdateCustomerProfileRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PUT

interface CustomerApi {

    @GET("api/customers/me/profile")
    suspend fun getProfile(
        @Header("Authorization") token: String
    ): Response<CustomerProfileResponse>

    @PUT("api/customers/me/profile")
    suspend fun updateProfile(
        @Header("Authorization") token: String,
        @Body request: UpdateCustomerProfileRequest,
    ): Response<okhttp3.ResponseBody>
}
