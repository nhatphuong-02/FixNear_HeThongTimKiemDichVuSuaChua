package com.example.fixnear.data.dto.chat

data class ChatPage<T>(
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val totalPages: Int,
    val data: List<T>,
)
