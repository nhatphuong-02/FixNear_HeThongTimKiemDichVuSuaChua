package com.example.fixnear.data.model.manager

data class UpdateServicePriceRequest(
    val price: Double,
    val minPrice: Double?,
    val maxPrice: Double?,
    val priceUnit: String?
)
