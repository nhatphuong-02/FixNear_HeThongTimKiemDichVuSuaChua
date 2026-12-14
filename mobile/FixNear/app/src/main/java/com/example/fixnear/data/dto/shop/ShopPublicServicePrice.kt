package com.example.fixnear.data.dto.shop

import com.example.fixnear.core.constants.shop.*

data class ShopPublicServicePrice(
    val price: Double?,
    val minPrice: Double?,
    val maxPrice: Double?,
    val priceUnit: String?,
)
