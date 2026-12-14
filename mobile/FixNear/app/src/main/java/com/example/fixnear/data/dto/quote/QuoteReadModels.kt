package com.example.fixnear.data.dto.quote

import java.math.BigDecimal

data class QuoteReadEnvelope(val data: QuoteReadRecord)

data class QuoteReadRecord(
    val quoteId: Int,
    val quoteNumber: String,
    val status: Int,
    val totalAmount: BigDecimal,
    val travelFee: BigDecimal,
    val platformFee: BigDecimal,
    val isSupplemental: Boolean,
    val validUntil: String?,
    val details: List<QuoteReadLine>,
    val history: List<QuoteReadHistory>?,
)

data class QuoteReadLine(
    val description: String?,
    val quantity: BigDecimal,
    val unitPrice: BigDecimal,
    val amount: BigDecimal,
    val warrantyDays: Int,
    val warrantyTerms: String?,
    val itemName: String? = null,
)

data class QuoteReadHistory(val changeNote: String?, val createdAt: String)

data class QuoteVersionEnvelope(val total: Int, val items: List<QuoteVersionSnapshot>)

data class QuoteVersionSnapshot(
    val versionNo: Int,
    val createdAt: String,
    val reason: String?,
    val snapshot: QuoteReadRecord,
)
