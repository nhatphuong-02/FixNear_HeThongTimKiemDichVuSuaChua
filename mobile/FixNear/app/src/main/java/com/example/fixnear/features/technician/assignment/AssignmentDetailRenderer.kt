package com.example.fixnear.features.technician.assignment

import androidx.core.content.ContextCompat
import com.example.fixnear.R
import com.example.fixnear.core.constants.repair.RepairStatus
import com.example.fixnear.data.dto.repair.TechnicianAssignment
import com.example.fixnear.databinding.ActivityAssignmentDetailBinding

internal class AssignmentDetailRenderer(private val binding: ActivityAssignmentDetailBinding) {
    fun bindAssignmentData(assignment: TechnicianAssignment) {

        binding.tvRepairRequestId.text = "#${assignment.repairRequestId}"

        binding.tvDetailCustomerName.text = assignment.customerName.ifBlank { "Khách hàng" }

        binding.tvDetailShopName.text = assignment.shopName.ifBlank { "Chưa có thông tin cửa hàng" }

        binding.tvDetailServices.text =
            assignment.services
                .joinToString(", ") { it.serviceName }
                .ifBlank { "Chưa có thông tin dịch vụ" }

        binding.tvDetailRepairType.text =
            when (assignment.repairMethod) {
                1 -> "Sửa chữa tại nhà"

                2 -> "Sửa chữa tại cửa hàng"

                else -> "Chưa xác định"
            }

        binding.tvDetailDescription.text =
            assignment.description?.takeIf { it.isNotBlank() } ?: "Không có mô tả"

        binding.tvDetailNote.text =
            assignment.note?.takeIf { it.isNotBlank() } ?: "Không có ghi chú"

        val date =
            assignment.preferredDate
                ?.takeIf { it.isNotBlank() }
                ?.substringBefore("T")
                ?.split("-")
                ?.let { parts ->
                    if (parts.size == 3) {

                        "${parts[2]}/${parts[1]}/${parts[0]}"
                    } else {

                        assignment.preferredDate
                    }
                } ?: "Chưa xác định ngày"

        val from = assignment.preferredTimeFrom?.takeIf { it.isNotBlank() }?.take(5)

        val to = assignment.preferredTimeTo?.takeIf { it.isNotBlank() }?.take(5)

        binding.tvDetailAppointment.text = buildString {
            append(date)

            if (from != null) {

                append(" • ")

                append(from)

                if (to != null) {

                    append(" - ")

                    append(to)
                }
            }
        }
    }

    // ====================================
    // REPAIR STATUS
    // ====================================

    fun getRepairStatusText(status: Int): String {

        return when (status) {
            1 -> "Chờ cửa hàng tiếp nhận"

            2 -> "Đã tiếp nhận"

            3 -> "Yêu cầu bị từ chối"

            RepairStatus.ASSIGNED -> "Đã phân công"

            RepairStatus.INSPECTING -> "Đang khảo sát"

            RepairStatus.QUOTED -> "Đã gửi báo giá"

            RepairStatus.QUOTE_APPROVED -> "Đã duyệt báo giá"

            RepairStatus.REPAIRING -> "Đang sửa chữa"

            RepairStatus.COMPLETED -> "Hoàn thành"

            10 -> "Đã thanh toán"

            11 -> "Đã hủy"

            else -> "Trạng thái $status"
        }
    }

    fun bindRepairStatus(status: Int) {

        binding.tvAssignmentDetailStatus.text = getRepairStatusText(status)

        val colorRes =
            when (status) {
                1,
                2 -> R.color.status_pending

                3,
                11 -> R.color.status_cancelled

                RepairStatus.ASSIGNED,
                RepairStatus.INSPECTING,
                RepairStatus.QUOTED,
                RepairStatus.REPAIRING -> R.color.status_processing

                RepairStatus.QUOTE_APPROVED,
                RepairStatus.COMPLETED,
                10 -> R.color.status_completed

                else -> R.color.accent_brown
            }

        binding.tvAssignmentDetailStatus.setTextColor(
            ContextCompat.getColor(binding.root.context, colorRes)
        )
    }

    // ====================================
    // ACTION VISIBILITY BY BACKEND STATUS
    // ====================================

}
