package com.example.fixnear.data.dto.assistant

data class Conversation(val aiConversationId: Int, val title: String, val updatedAt: String)

data class ConversationInput(val title: String)

data class AssistantMessage(
    val aiMessageId: Int,
    val role: Int,
    val content: String,
    val createdAt: String,
    val result: AssistantAnswer?,
)

data class AssistantTurn(val userMessage: AssistantMessage, val assistantMessage: AssistantMessage)

data class AssistantInput(
    val message: String,
    val lookupType: String = "auto",
    val lookupId: Int? = null,
    val shopId: Int? = null,
    val from: String? = null,
    val to: String? = null,
    val useAi: Boolean = false,
)

data class AssistantAnswer(
    val reply: String,
    val source: String,
    val suggestions: List<ServiceSuggestion>? = emptyList(),
    val records: List<AssistantRecord>? = emptyList(),
    val nearbyMessage: String?,
    val lookupAsOfUtc: String?,
    val hasMore: Boolean = false,
)

data class AssistantRecord(
    val id: Int,
    val title: String,
    val shopName: String?,
    val statusLabel: String?,
    val target: String,
    val targetId: Int,
    val shopId: Int?,
    val repairRequestId: Int,
)

data class AssistantContext(
    val assistantRole: String,
    val shops: List<AssistantShop>,
    val hasMore: Boolean,
)

data class AssistantShop(val shopId: Int, val shopName: String)

data class DiagnosisInput(
    val query: String,
    val categoryId: Int? = null,
    val useAi: Boolean = false,
)

data class DiagnosisResult(
    val source: String,
    val needInspection: Boolean,
    val message: String,
    val suggestions: List<ServiceSuggestion>,
)

data class ServiceSuggestion(
    val serviceId: Int,
    val categoryId: Int,
    val serviceName: String,
    val categoryName: String,
    val description: String?,
    val reason: String?,
    val matchingShopCount: Int = 0,
)
