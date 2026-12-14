package com.example.fixnear.data.dto.catalog

data class ShopServiceItem(
    val shopServiceId: Int,
    val serviceId: Int,
    val serviceName: String,
    val categoryId: Int,
    val categoryName: String?,
    val serviceDescription: String?,
    val shopDescription: String?,
    val currentPrice: CurrentPrice?,
)
