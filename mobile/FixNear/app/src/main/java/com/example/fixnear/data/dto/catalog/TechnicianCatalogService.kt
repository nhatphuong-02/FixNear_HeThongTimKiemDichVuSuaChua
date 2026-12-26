package com.example.fixnear.data.dto.catalog

data class TechnicianCatalogService(
    val serviceId: Int,
    val categoryId: Int,
    val categoryName: String,
    val serviceName: String,
    val description: String? = null,
)
