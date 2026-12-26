package com.example.fixnear.data.dto.quote

data class QuoteHistoryItem(
    val quoteHistoryId: Int,
    val changedByUserId: Int?,
    val oldStatus: Int?,
    val newStatus: Int?,
    val changeNote: String?,
    val snapshotTotalAmount: Double?,
    val createdAt: String,
)
