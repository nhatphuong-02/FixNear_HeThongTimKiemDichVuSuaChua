package com.example.fixnear.data.dto.billing.payment

data class TechnicianPaymentTransaction(
    val paymentTransactionId: Int,
    val transactionCode: String?,
    val status: Int,
    val message: String?,
    val createdAt: String?,
)
