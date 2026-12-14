package com.example.fixnear.data.dto.billing

import java.math.BigDecimal

data class BillingEnvelope(val data: BillingRecord?)

data class BillingRecord(
    val invoiceId: Int,
    val invoiceNumber: String,
    val totalAmount: BigDecimal,
    val travelFee: BigDecimal?,
    val platformFee: BigDecimal?,
    val status: Int,
    val paidAt: String?,
    val paymentId: Int?,
    val payment: PaymentRecord?,
    val details: List<BillLine>?,
    val issuedAt: String? = null,
)

data class BillLine(
    val description: String,
    val quantity: BigDecimal,
    val unitPrice: BigDecimal,
    val amount: BigDecimal,
)

data class PaymentEnvelope(val data: PaymentRecord?)

data class PaymentRecord(
    val paymentId: Int,
    val paymentMethod: Int,
    val status: Int,
    val amount: BigDecimal,
)

data class CreateBill(val repairRequestId: Int, val quoteId: Int)

data class CreatePayment(val invoiceId: Int, val paymentMethod: Int)

data class ConfirmTransfer(val bankTransactionCode: String)

data class QuoteChoices(val data: List<QuoteChoice>, val totalPages: Int)

data class QuoteChoice(
    val quoteId: Int,
    val quoteNumber: String,
    val totalAmount: BigDecimal,
    val status: Int,
    val isSupplemental: Boolean,
    val travelFee: BigDecimal? = null,
    val platformFee: BigDecimal? = null,
)

data class BankTransfer(
    val bankBin: String,
    val bankAccountNo: String,
    val bankAccountName: String,
    val paymentReference: String,
    val qrUrl: String,
    val totalAmount: BigDecimal,
)
