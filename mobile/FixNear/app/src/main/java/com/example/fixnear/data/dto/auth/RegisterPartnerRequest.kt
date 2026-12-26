package com.example.fixnear.data.dto.auth

/** Tạo tài khoản chủ sở hữu trước, đăng ký cửa hàng sau khi xác thực email. */
data class RegisterPartnerRequest(
    val fullName: String,
    val email: String,
    val phone: String?,
    val password: String,
)
