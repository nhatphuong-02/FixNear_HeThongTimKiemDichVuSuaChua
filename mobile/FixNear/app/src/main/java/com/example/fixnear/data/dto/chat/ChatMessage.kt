package com.example.fixnear.data.dto.chat

data class ChatMessage(
    val messageId: Int,
    val conversationId: Int,
    val senderUserId: Int,
    val senderName: String?,
    val content: String?,
    val createdAt: String?,
    val attachments: List<ChatAttachment>,
)
