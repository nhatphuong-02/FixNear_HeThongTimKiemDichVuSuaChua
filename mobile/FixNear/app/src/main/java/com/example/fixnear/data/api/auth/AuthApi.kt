package com.example.fixnear.data.api.auth

import com.example.fixnear.data.api.customer.*
import com.example.fixnear.data.api.manager.*
import com.example.fixnear.data.api.shared.*
import com.example.fixnear.data.api.technician.*
import com.example.fixnear.data.dto.auth.LoginRequest
import com.example.fixnear.data.dto.auth.LoginResponse
import com.example.fixnear.data.dto.auth.RegisterRequest
import com.example.fixnear.data.dto.auth.RegisterShopRequest
import com.example.fixnear.data.dto.auth.RegisterTechnicianRequest
import com.example.fixnear.data.dto.auth.ResendOtpRequest
import com.example.fixnear.data.dto.auth.VerifyEmailRequest
import com.example.fixnear.data.dto.common.ApiResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApi {
    @POST("api/auth/logout") suspend fun logout(@Body request: RefreshInput): Response<Unit>

    @POST("api/auth/register/partner")
    suspend fun registerPartner(
        @Body request: com.example.fixnear.data.dto.auth.RegisterPartnerRequest
    ): Response<ApiResponse<Any>>

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<ApiResponse<LoginResponse>>

    @POST("api/auth/register/customer")
    suspend fun register(@Body request: RegisterRequest): Response<ApiResponse<Any>>

    @POST("api/auth/register/shop")
    suspend fun registerShop(@Body request: RegisterShopRequest): Response<ApiResponse<Any>>

    @POST("api/auth/register/technician")
    suspend fun registerTechnician(
        @Body request: RegisterTechnicianRequest
    ): Response<ApiResponse<Any>>

    @POST("api/auth/verify-email")
    suspend fun verifyEmail(@Body request: VerifyEmailRequest): Response<ApiResponse<Any>>

    @POST("api/auth/resend-otp")
    suspend fun resendOtp(@Body request: ResendOtpRequest): Response<ApiResponse<Any>>
}

data class RefreshInput(val refreshToken: String)
