package com.example.fixnear.ui.assignment
data class TechnicianPaymentResponse(
    val message: String?,
    val data: TechnicianPayment? = null
)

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
    val transactions: List<TechnicianPaymentTransaction> = emptyList()
)

data class TechnicianPaymentTransaction(
    val paymentTransactionId: Int,
    val transactionCode: String?,
    val status: Int,
    val message: String?,
    val createdAt: String?
)
