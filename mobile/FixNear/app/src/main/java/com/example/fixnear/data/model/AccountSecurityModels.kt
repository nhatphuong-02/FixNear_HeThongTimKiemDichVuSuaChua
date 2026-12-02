package com.example.fixnear.data.model

// Phan hoi chung
data class AccountSecurityResponse(
    val message: String?
)

// Doi mat khau
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String,
    val otp: String
)

// Yeu cau OTP doi email
data class RequestChangeEmailOtp(
    val newEmail: String
)

// Doi email
data class ChangeEmailRequest(
    val newEmail: String,
    val otp: String
)

// Doi so dien thoai
data class ChangePhoneRequest(
    val newPhone: String,
    val otp: String
)