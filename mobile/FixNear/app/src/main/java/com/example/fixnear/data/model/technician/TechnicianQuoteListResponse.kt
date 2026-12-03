package com.example.fixnear.data.model.technician

data class TechnicianQuoteListResponse(
    val message: String?,
    val data: List<TechnicianQuoteSummary>
)

data class TechnicianQuoteSummary(
    val quoteId: Int,
    val repairRequestId: Int,
    val status: Int,
    val customerResponse: Int?,
    val isSupplemental: Boolean
)