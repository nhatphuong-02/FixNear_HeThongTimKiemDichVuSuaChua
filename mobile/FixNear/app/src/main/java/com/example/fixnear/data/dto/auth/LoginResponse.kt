package com.example.fixnear.data.dto.auth

class LoginResponse(
    val userId: Int,
    val fullName: String,
    val roleType: Int,
    val token: String? = null,
    val isPartner: Boolean? = null,
    val refreshToken: String? = null,
)
