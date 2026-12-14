package com.example.fixnear.data.dto.quote

data class QuoteDetailRequest(
    val itemType: Int,
    val serviceRefId: Int? = null,
    val repairItemRefId: Int? = null,
    val repairPartRefId: Int? = null,
    val description: String? = null,
    val quantity: Double,
)
