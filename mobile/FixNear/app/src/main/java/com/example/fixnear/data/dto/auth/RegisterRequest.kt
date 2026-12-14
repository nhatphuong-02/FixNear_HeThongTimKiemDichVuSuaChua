package com.example.fixnear.data.dto.auth

data class RegisterRequest(
    val fullName: String,
    val email: String,
    val phone: String,
    val dateOfBirth: String?,
    val gender: Int?,
    val password: String,
    val provinceId: Int,
    val wardId: Int,
    val addressLine: String,
    val recipientName: String,
    val recipientPhone: String,
)
