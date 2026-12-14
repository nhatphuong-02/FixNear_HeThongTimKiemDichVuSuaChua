package com.example.fixnear.data.dto.repair

import java.math.BigDecimal

/** Snapshot acknowledged by the customer; the server rechecks it at submission. */
data class BookingFees(
    val travelFee: BigDecimal,
    val platformFee: BigDecimal,
    val totalFees: BigDecimal,
)
