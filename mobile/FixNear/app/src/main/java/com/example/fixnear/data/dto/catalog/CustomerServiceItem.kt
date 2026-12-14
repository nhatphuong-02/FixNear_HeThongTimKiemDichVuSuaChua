package com.example.fixnear.data.dto.catalog

data class CustomerServiceItem(
    val serviceId: Int,
    val categoryId: Int,
    val categoryName: String,
    val serviceName: String,
    val description: String?,
)
