package com.example.fixnear.data.dto.quote

data class CreateQuoteRequest(
    val repairRequestId: Int,
    val validUntil: String? = null,
    val details: List<CreateQuoteDetailRequest>,
)
