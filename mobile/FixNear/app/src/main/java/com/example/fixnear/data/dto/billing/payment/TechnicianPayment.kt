package com.example.fixnear.data.dto.billing.payment

data class TechnicianPayment(
    val paymentId: Int,
    val invoiceId: Int,
    val invoiceNumber: String,
    val paymentMethod: Int,
    val amount: Double,
    val status: Int,
    val paidAt: String?,
    val createdAt: String?,
    val updatedAt: String?,
    val transactions: List<TechnicianPaymentTransaction> = emptyList(),
)
