package com.example.fixnear.data.dto.account

data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String,
    val otp: String,
)

// Yeu cau OTP doi email
