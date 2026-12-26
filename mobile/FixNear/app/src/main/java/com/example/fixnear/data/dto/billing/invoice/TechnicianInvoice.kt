package com.example.fixnear.data.dto.billing.invoice

data class TechnicianInvoice(
    val invoiceId: Int,
    val repairRequestId: Int,
    val invoiceNumber: String,
    val customerId: Int,
    val shopId: Int,
    val totalAmount: Double,
    val status: Int,
    val issuedAt: String?,
    val paidAt: String?,
    val details: List<TechnicianInvoiceDetail> = emptyList(),
)
