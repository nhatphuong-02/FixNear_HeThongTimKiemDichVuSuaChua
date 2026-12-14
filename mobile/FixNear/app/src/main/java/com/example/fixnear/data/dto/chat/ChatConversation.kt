package com.example.fixnear.data.dto.chat

data class ChatConversation(
    val conversationId: Int,
    val repairRequestId: Int?,
    val createdAt: String?,
    val lastMessage: ChatLastMessage?,
)
