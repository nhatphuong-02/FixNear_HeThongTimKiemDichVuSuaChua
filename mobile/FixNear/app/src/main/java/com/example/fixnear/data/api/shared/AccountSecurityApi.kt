package com.example.fixnear.data.api.shared

import com.example.fixnear.data.api.auth.*
import com.example.fixnear.data.api.customer.*
import com.example.fixnear.data.api.manager.*
import com.example.fixnear.data.api.technician.*
import com.example.fixnear.data.dto.account.AccountSecurityResponse
import com.example.fixnear.data.dto.account.ChangeEmailRequest
import com.example.fixnear.data.dto.account.ChangePasswordRequest
import com.example.fixnear.data.dto.account.ChangePhoneRequest
import com.example.fixnear.data.dto.account.RequestChangeEmailOtp
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.PUT

interface AccountSecurityApi {

    // =====================================
    // DOI MAT KHAU
    // =====================================

    @POST("api/account-security/password/request-otp")
    suspend fun requestChangePasswordOtp(): Response<AccountSecurityResponse>

    @PUT("api/account-security/password")
    suspend fun changePassword(
        @Body request: ChangePasswordRequest
    ): Response<AccountSecurityResponse>

    // =====================================
    // DOI EMAIL
    // =====================================

    @POST("api/account-security/email/request-otp")
    suspend fun requestChangeEmailOtp(
        @Body request: RequestChangeEmailOtp
    ): Response<AccountSecurityResponse>

    @PUT("api/account-security/email")
    suspend fun changeEmail(@Body request: ChangeEmailRequest): Response<AccountSecurityResponse>

    // =====================================
    // DOI SO DIEN THOAI
    // =====================================

    @POST("api/account-security/phone/request-otp")
    suspend fun requestChangePhoneOtp(): Response<AccountSecurityResponse>

    @PUT("api/account-security/phone")
    suspend fun changePhone(@Body request: ChangePhoneRequest): Response<AccountSecurityResponse>
}
