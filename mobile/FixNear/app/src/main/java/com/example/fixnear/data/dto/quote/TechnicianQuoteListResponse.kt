package com.example.fixnear.data.dto.quote

data class TechnicianQuoteListResponse(
    val message: String?,
    val data: List<TechnicianQuoteSummary>,
    val travelFee: Double? = null,
    val platformFee: Double? = null,
)
