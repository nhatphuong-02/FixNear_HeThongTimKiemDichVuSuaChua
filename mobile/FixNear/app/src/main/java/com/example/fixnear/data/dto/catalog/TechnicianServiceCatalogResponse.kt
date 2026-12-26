package com.example.fixnear.data.dto.catalog

data class TechnicianServiceCatalogResponse(
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val totalPages: Int,
    val data: List<TechnicianCatalogService>,
)
