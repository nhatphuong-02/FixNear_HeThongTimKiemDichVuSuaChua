package com.example.fixnear.data.dto.chat

data class ChatLastMessage(
    val messageId: Int,
    val senderUserId: Int,
    val content: String?,
    val createdAt: String?,
)
