package com.example.fixnear.data.dto.catalog

data class UpdateServicePriceRequest(
    val price: Double,
    val minPrice: Double?,
    val maxPrice: Double?,
    val priceUnit: String?,
)
