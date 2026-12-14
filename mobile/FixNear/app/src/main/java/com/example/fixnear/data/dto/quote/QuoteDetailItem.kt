package com.example.fixnear.data.dto.quote

data class QuoteDetailItem(
    val quoteDetailId: Int,
    val itemType: Int,
    val serviceRefId: Int?,
    val repairItemRefId: Int?,
    val repairPartRefId: Int?,
    val description: String?,
    val quantity: Double,
    val unitPrice: Double,
    val amount: Double,
    val itemName: String? = null,
)
