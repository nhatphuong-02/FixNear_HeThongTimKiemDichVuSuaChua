package com.example.fixnear.data.dto.quote

data class QuoteResponse(
    val quoteId: Int,
    val repairRequestId: Int,
    val technicianId: Int,
    val quoteNumber: String,
    val totalAmount: Double,
    val status: Int,
    val isSupplemental: Boolean,
    val customerResponse: Int?,
    val customerResponseAt: String?,
    val validUntil: String?,
    val createdAt: String,
    val details: List<QuoteDetailItem>,
    val history: List<QuoteHistoryItem>,
    val travelFee: Double = 0.0,
    val platformFee: Double = 0.0,
)
