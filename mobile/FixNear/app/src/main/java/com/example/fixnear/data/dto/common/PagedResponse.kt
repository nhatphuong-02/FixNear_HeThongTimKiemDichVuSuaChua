package com.example.fixnear.data.dto.common

data class PagedResponse<T>(
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val totalPages: Int,
    val data: List<T>,
)
