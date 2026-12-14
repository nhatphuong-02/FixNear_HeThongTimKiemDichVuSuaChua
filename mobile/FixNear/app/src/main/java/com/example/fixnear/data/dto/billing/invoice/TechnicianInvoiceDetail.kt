package com.example.fixnear.data.dto.billing.invoice

data class TechnicianInvoiceDetail(
    val invoiceDetailId: Int,
    val description: String?,
    val quantity: Double,
    val unitPrice: Double,
    val amount: Double,
)
