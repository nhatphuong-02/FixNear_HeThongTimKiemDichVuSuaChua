package com.example.fixnear.data.dto.quote

data class TechnicianQuoteSummary(
    val quoteId: Int,
    val repairRequestId: Int,
    val status: Int,
    val customerResponse: Int?,
    val isSupplemental: Boolean,
    val totalAmount: Double? = null,
    val travelFee: Double? = null,
    val platformFee: Double? = null,
)
