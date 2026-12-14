package com.example.fixnear.data.dto.operations

data class PageResult<T>(val total: Int, val items: List<T>)

data class WorkShift(
    val id: Int,
    val shopId: Int,
    val technicianId: Int,
    val startUtc: String,
    val endUtc: String,
)

data class ShiftCalendar(val shifts: List<WorkShift>, val appointments: List<ShiftAppointment>)

data class ShiftAppointment(
    val repairRequestId: Int,
    val startTime: String,
    val endTime: String,
    val isCustomerConfirmed: Boolean,
)

data class ShiftInput(val technicianId: Int, val start: String, val end: String)

data class TravelFee(val travelFee: Long)

data class FeeInput(val amount: Long)

data class BankInput(val bankBin: String, val bankAccountNo: String, val bankAccountName: String)

data class BankSnapshot(
    val bankBin: String?,
    val bankAccountNo: String?,
    val bankAccountName: String?,
)

data class RevenueReport(
    val received: java.math.BigDecimal,
    val travelFees: java.math.BigDecimal,
    val platformFees: java.math.BigDecimal,
    val shopAmountAfterPlatformFee: java.math.BigDecimal,
    val paymentCount: Int,
    val shops: List<ShopRevenue>,
)

data class ShopRevenue(
    val shopName: String,
    val received: java.math.BigDecimal,
    val shopAmountAfterPlatformFee: java.math.BigDecimal,
    val paymentCount: Int,
)

data class FeeSettlement(
    val invoiceId: Int,
    val invoiceNumber: String,
    val platformFee: java.math.BigDecimal,
    val paidAt: String?,
    val settlement: SettlementRecord?,
)

data class SettlementRecord(val reference: String?, val confirmedAt: String?)

data class ComplaintRecord(
    val id: Int,
    val repairRequestId: Int,
    val subject: String,
    val description: String,
    val state: Int,
    val isOpen: Boolean,
)

data class ComplaintDetail(val complaint: ComplaintRecord, val events: List<WorkflowEvent>)

data class ComplaintInput(val repairRequestId: Int, val subject: String, val description: String)

data class WorkflowEvent(val note: String, val createdAt: String)

data class NoteInput(val note: String)

data class CatalogProposal(
    val id: Int,
    val shopId: Int,
    val kind: Int,
    val categoryId: Int?,
    val name: String,
    val code: String?,
    val unit: String?,
    val description: String,
    val suggestedPrice: java.math.BigDecimal,
    val state: Int,
    val reviewNote: String?,
)

data class ProposalDetail(val proposal: CatalogProposal, val events: List<WorkflowEvent>)

data class ProposalInput(
    val kind: Int,
    val categoryId: Int?,
    val name: String,
    val code: String?,
    val unit: String?,
    val description: String,
    val suggestedPrice: java.math.BigDecimal,
)
