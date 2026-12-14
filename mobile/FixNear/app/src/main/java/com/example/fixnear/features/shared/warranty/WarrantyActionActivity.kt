package com.example.fixnear.features.shared.warranty

import android.os.Bundle
import android.text.InputType
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.*
import com.example.fixnear.data.dto.customer.address.CustomerAddress
import com.example.fixnear.data.dto.warranty.*
import java.time.OffsetDateTime

/** Các form nghiệp vụ tách khỏi danh sách/chi tiết, tránh một Activity chứa toàn bộ quy trình. */
class WarrantyActionActivity : FeatureScreen() {
    private val api
        get() = RetrofitClient.warrantyApi

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val operation =
            intent.getStringExtra("action")
                ?: run {
                    finish()
                    return
                }
        val id = intent.getIntExtra("id", 0)
        val shopId = intent.getIntExtra("shop", 0)
        val scheduleId = intent.getIntExtra("schedule", 0)
        heading(
            actionTitle(operation),
            "Kiểm tra thông tin trước khi xác nhận. Lịch sử thao tác sẽ được lưu trong hồ sơ.",
        )
        when (operation) {
            "claim" -> claim(id)
            "policy" -> policy(shopId)
            "schedule" -> {
                val start =
                    DateTimeField(
                        this,
                        "Bắt đầu",
                        OffsetDateTime.now().plusDays(1).withSecond(0).withNano(0),
                    )
                val end = DateTimeField(this, "Kết thúc", start.value.plusHours(1))
                action("Gửi đề xuất lịch", primary = true) {
                    if (
                        start.value <= OffsetDateTime.now() ||
                            end.value <= start.value ||
                            java.time.Duration.between(start.value, end.value) >
                                java.time.Duration.ofHours(24)
                    ) {
                        message("Chọn lịch trong tương lai, kéo dài tối đa 24 giờ.")
                        return@action
                    }
                    request({
                        api.schedule(
                            id,
                            WarrantyScheduleInput(start.value.toString(), end.value.toString()),
                        )
                    }) {
                        message("Đã gửi lịch, chờ khách xác nhận.")
                        finish()
                    }
                }
            }
            else -> {
                var technicians = emptyList<WarrantyTechnician>()
                val tech =
                    if (operation == "assign")
                        selector("Kỹ thuật viên", listOf("Chọn kỹ thuật viên"))
                    else null
                if (tech != null)
                    loadOptions({ api.technicians(shopId) }) { list ->
                        technicians = list.data
                        tech.adapter =
                            android.widget.ArrayAdapter(
                                this,
                                com.example.fixnear.R.layout.item_role_location,
                                listOf("Chọn kỹ thuật viên") + technicians.map { it.fullName },
                            )
                        if (technicians.isEmpty())
                            message("Cửa hàng chưa có kỹ thuật viên đang hoạt động.")
                    }
                val decision =
                    if (operation in listOf("inspection", "feedback"))
                        selector(
                            if (operation == "inspection") "Kết luận kiểm tra"
                            else "Ý kiến của bạn",
                            if (operation == "inspection")
                                listOf("Đủ điều kiện bảo hành", "Không đủ điều kiện bảo hành")
                            else listOf("Đồng ý kết quả", "Chưa đồng ý kết quả"),
                        )
                    else null
                val note =
                    field(
                        if (operation == "feedback") "Ghi chú (bắt buộc khi chưa đồng ý)"
                        else "Nội dung / lý do (3–500 ký tự)",
                        multiline = true,
                    )
                action("Xác nhận", primary = true) {
                    val text = note.text.toString().trim()
                    val accepted = decision?.selectedItemPosition == 0
                    if (
                        text.length > 500 ||
                            (operation != "feedback" && text.length < 3) ||
                            (operation == "feedback" && !accepted && text.isBlank())
                    ) {
                        note.error = "Kiểm tra nội dung và độ dài ghi chú"
                        return@action
                    }
                    val technician =
                        technicians.getOrNull((tech?.selectedItemPosition ?: 0) - 1)?.technicianId
                    if (operation == "assign" && technician == null) {
                        message("Chọn kỹ thuật viên trước.")
                        return@action
                    }
                    request({
                        when (operation) {
                            "inspection" -> api.inspect(id, WarrantyInspection(accepted, text))
                            "feedback" ->
                                api.feedback(
                                    id,
                                    WarrantyFeedback(accepted, text.takeIf { it.isNotBlank() }),
                                )
                            "acceptSchedule",
                            "declineSchedule" ->
                                api.respond(
                                    id,
                                    scheduleId,
                                    WarrantyScheduleResponse(operation == "acceptSchedule", text),
                                )
                            "cancelSchedule" ->
                                api.cancelSchedule(id, scheduleId, WarrantyAction(text))
                            else -> api.action(id, operation, WarrantyAction(text, technician))
                        }
                    }) {
                        message("Đã cập nhật hồ sơ bảo hành.")
                        finish()
                    }
                }
            }
        }
    }

    private fun claim(id: Int) {
        val issue = field("Mô tả sự cố (10–2.000 ký tự)", multiline = true)
        val method = selector("Hình thức bảo hành", listOf("Tại nhà", "Tại cửa hàng"))
        var addresses = emptyList<CustomerAddress>()
        val address = selector("Địa chỉ (khi bảo hành tại nhà)", listOf("Chọn địa chỉ"))
        loadOptions({
            RetrofitClient.customerAddressApi.getAddresses(
                "Bearer " + SessionManager(this).getToken().orEmpty().removePrefix("Bearer ")
            )
        }) { rows ->
            addresses = rows.filter { !it.isLocked }
            address.adapter =
                android.widget.ArrayAdapter(
                    this,
                    com.example.fixnear.R.layout.item_role_location,
                    listOf("Chọn địa chỉ") + addresses.map { "${it.addressLine}, ${it.wardName}" },
                )
        }
        action("Gửi yêu cầu bảo hành", primary = true) {
            val description = issue.text.toString().trim()
            val selected = addresses.getOrNull(address.selectedItemPosition - 1)?.addressId
            if (description.length !in 10..2000) {
                issue.error = "Mô tả từ 10–2.000 ký tự"
                return@action
            }
            if (method.selectedItemPosition == 0 && selected == null) {
                message("Chọn địa chỉ bảo hành tại nhà.")
                return@action
            }
            request({
                api.claim(
                    id,
                    WarrantyClaim(
                        description,
                        method.selectedItemPosition + 1,
                        if (method.selectedItemPosition == 0) selected else null,
                    ),
                )
            }) {
                message("Đã gửi yêu cầu bảo hành.")
                finish()
            }
        }
    }

    private fun policy(shopId: Int) {
        val days =
            field("Số ngày bảo hành (0–3.650)", input = InputType.TYPE_CLASS_NUMBER).apply {
                setText(intent.getIntExtra("days", 0).toString())
            }
        val terms =
            field("Điều khoản bảo hành (tối đa 2.000 ký tự)", multiline = true).apply {
                setText(intent.getStringExtra("terms"))
            }
        action("Lưu chính sách", primary = true) {
            val value = days.text.toString().toIntOrNull()
            val text = terms.text.toString().trim()
            if (
                value == null ||
                    value !in 0..3650 ||
                    text.length > 2000 ||
                    value > 0 && text.isBlank()
            ) {
                message("Kiểm tra số ngày và điều khoản bảo hành.")
                return@action
            }
            request({
                api.policy(
                    shopId,
                    intent.getIntExtra("kind", 1),
                    intent.getIntExtra("catalog", 0),
                    WarrantyPolicyInput(value, text.takeIf { value > 0 }),
                )
            }) {
                message("Đã lưu chính sách.")
                finish()
            }
        }
    }
}
