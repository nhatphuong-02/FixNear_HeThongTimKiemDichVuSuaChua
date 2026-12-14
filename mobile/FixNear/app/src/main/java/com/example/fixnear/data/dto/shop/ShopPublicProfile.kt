package com.example.fixnear.data.dto.shop

import com.example.fixnear.core.constants.shop.*

data class ShopPublicProfile(
    val shopId: Int,
    val shopName: String,
    val description: String?,
    val phone: String?,
    val email: String?,
    val logoUrl: String?,
    val ratingAverage: Double,
    val isVerified: Boolean,
    val address: ShopPublicAddress?,
    val images: List<ShopPublicImage>,
    val serviceCount: Int,
)
