package com.example.fixnear.ui.assignment

data class TechnicianServiceCatalogResponse(

    val page: Int,

    val pageSize: Int,

    val total: Int,

    val totalPages: Int,

    val data: List<TechnicianCatalogService>
)

data class TechnicianCatalogService(

    val serviceId: Int,

    val categoryId: Int,

    val categoryName: String,

    val serviceName: String,

    val description: String? = null
)