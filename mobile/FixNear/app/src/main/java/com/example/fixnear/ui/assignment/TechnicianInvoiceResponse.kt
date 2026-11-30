package com.example.fixnear.ui.assignment
data class TechnicianInvoiceResponse(
    val message: String?,
    val data: TechnicianInvoice? = null
)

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
    val details: List<TechnicianInvoiceDetail> = emptyList()
)

data class TechnicianInvoiceDetail(
    val invoiceDetailId: Int,
    val description: String?,
    val quantity: Double,
    val unitPrice: Double,
    val amount: Double
)
