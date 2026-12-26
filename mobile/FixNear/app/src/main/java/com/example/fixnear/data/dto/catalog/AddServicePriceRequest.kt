package com.example.fixnear.data.dto.catalog

data class AddServicePriceRequest(
    val shopServiceId: Int,
    val price: Double,
    val minPrice: Double?,
    val maxPrice: Double?,
    val priceUnit: String?,
)
