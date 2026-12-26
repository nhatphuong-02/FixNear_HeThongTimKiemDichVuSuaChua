package com.example.fixnear.data.dto.auth

data class RegisterShopRequest(
    val fullName: String,
    val email: String,
    val phone: String?,
    val password: String,
    val shopName: String,
    val description: String? = null,
    val shopPhone: String? = null,
    val shopEmail: String? = null,
    val taxCode: String? = null,
    val provinceId: Int,
    val wardId: Int,
    val addressLine: String,
    val recipientName: String?,
    val recipientPhone: String?,
)
