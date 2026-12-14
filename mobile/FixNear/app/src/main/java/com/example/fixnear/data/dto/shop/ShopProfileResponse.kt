package com.example.fixnear.data.dto.shop

import com.example.fixnear.core.constants.shop.*

data class ShopProfileResponse(
    val shopId: Int,
    val managerId: Int,
    val addressId: Int,
    val shopName: String,
    val description: String?,
    val phone: String?,
    val email: String?,
    val logoUrl: String?,
    val taxCode: String?,
    val ratingAverage: Double,
    val status: Int,
    val isVerified: Boolean,
    val currentUserRole: Int,
)
