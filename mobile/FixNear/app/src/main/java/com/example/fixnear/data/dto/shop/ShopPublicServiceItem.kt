package com.example.fixnear.data.dto.shop

import com.example.fixnear.core.constants.shop.*

data class ShopPublicServiceItem(
    val shopServiceId: Int,
    val serviceId: Int,
    val serviceName: String,
    val categoryId: Int,
    val categoryName: String,
    val serviceDescription: String?,
    val shopDescription: String?,
    val currentPrice: ShopPublicServicePrice?,
)
