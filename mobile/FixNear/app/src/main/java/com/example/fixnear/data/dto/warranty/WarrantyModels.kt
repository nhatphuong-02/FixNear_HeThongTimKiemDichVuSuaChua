package com.example.fixnear.data.dto.warranty

data class WarrantyPage<T>(val page: Int, val pageSize: Int, val total: Int, val items: List<T>)

data class WarrantyRecord(
    val warrantyId: Int,
    val warrantyCode: String,
    val repairRequestId: Int,
    val shopId: Int,
    val startDate: String,
    val endDate: String,
    val terms: String?,
    val status: Int,
    val isActive: Boolean,
)

data class WarrantyRequest(
    val warrantyRequestId: Int,
    val warrantyId: Int,
    val warrantyCode: String?,
    val shopId: Int,
    val customerName: String?,
    val issueDescription: String,
    val repairMethod: Int?,
    val technicianId: Int?,
    val status: Int,
    val inspectionCovered: Boolean?,
    val inspectionNote: String?,
    val customerAccepted: Boolean?,
    val customerFeedback: String?,
    val customerRespondedAt: String?,
    val terms: String?,
    val startDate: String?,
    val endDate: String?,
)

data class WarrantyCovered(
    val description: String?,
    val warrantyDays: Int,
    val warrantyTerms: String?,
)

data class WarrantyDetail(
    val warranty: WarrantyRecord,
    val covered: WarrantyCovered?,
    val requests: List<WarrantyRequest>,
)

data class WarrantyRequestDetail(
    val request: WarrantyRequest,
    val covered: WarrantyCovered?,
    val history: List<WarrantyHistory>,
    val schedules: List<WarrantySchedule>,
    val address: WarrantyAddress?,
)

data class WarrantyAddress(val addressLine: String)

data class WarrantyHistory(
    val note: String,
    val oldStatus: Int,
    val newStatus: Int,
    val createdAt: String,
)

data class WarrantySchedule(
    val warrantyScheduleId: Int,
    val warrantyRequestId: Int,
    val technicianId: Int?,
    val startTime: String,
    val endTime: String,
    val isCurrent: Boolean,
    val customerConfirmedAt: String?,
    val cancelledAt: String?,
    val completedAt: String?,
)

data class WarrantyPolicy(
    val catalogId: Int,
    val name: String,
    val warrantyDays: Int,
    val warrantyTerms: String?,
    val isActive: Boolean,
)

data class WarrantyPolicyInput(val days: Int, val terms: String?)

data class WarrantyClaim(val issueDescription: String, val repairMethod: Int, val addressId: Int?)

data class WarrantyAction(val note: String, val technicianId: Int? = null)

data class WarrantyInspection(val isCovered: Boolean, val note: String)

data class WarrantyFeedback(val accepted: Boolean, val note: String?)

data class WarrantyScheduleInput(val startTime: String, val endTime: String)

data class WarrantyScheduleResponse(val accept: Boolean, val reason: String?)

data class WarrantyTechnician(val technicianId: Int, val fullName: String)

data class WarrantyTechnicians(val data: List<WarrantyTechnician>)

/** Trạng thái cùng hợp đồng backend; máy chủ kiểm tra quyền và điều kiện lần cuối. */
object WarrantyRules {
    fun status(value: Int) =
        listOf(
                "Không xác định",
                "Chờ tiếp nhận",
                "Đã phân công",
                "Đang bảo hành",
                "Chờ nghiệm thu",
                "Đã nghiệm thu",
                "Từ chối",
                "Đã hủy",
            )
            .getOrElse(value) { "Không xác định" }

    fun actions(role: Int, status: Int, covered: Boolean?, responded: Boolean): List<String> =
        when (role) {
            1 ->
                when (status) {
                    1 -> listOf("cancel")
                    5 -> if (!responded) listOf("feedback") else emptyList()
                    else -> emptyList()
                }
            2 ->
                buildList {
                    if (status in 1..3) add("assign")
                    if (status == 2) add("schedule")
                    if (status == 4) add("resolve")
                    if (status in 1..2 || status == 3 && covered == false) add("reject")
                }
            3 ->
                when (status) {
                    2 -> listOf("start")
                    3 ->
                        if (covered == null) listOf("inspection")
                        else if (covered) listOf("complete") else emptyList()
                    else -> emptyList()
                }
            else -> emptyList()
        }
}
