package com.example.fixnear.data.dto.chat

data class ChatConversationDetail(
    val conversationId: Int,
    val repairRequestId: Int?,
    val members: List<ChatMember>,
)
