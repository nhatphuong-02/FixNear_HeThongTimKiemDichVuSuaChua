package com.example.fixnear.data.dto.shop

import com.example.fixnear.core.constants.shop.*

data class ShopListResponse(
    val shopId: Int,
    val shopName: String,
    val description: String?,
    val logoUrl: String?,
    val phone: String?,
    val email: String?,
    val isVerified: Boolean,
    val currentUserRole: Int,
)
