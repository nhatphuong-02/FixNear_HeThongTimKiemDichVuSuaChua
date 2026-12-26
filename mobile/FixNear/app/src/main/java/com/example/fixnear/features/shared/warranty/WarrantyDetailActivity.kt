package com.example.fixnear.features.shared.warranty

import android.content.Intent
import android.os.Bundle
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.warranty.*

class WarrantyDetailActivity : FeatureScreen() {
    private val api
        get() = RetrofitClient.warrantyApi

    private val id
        get() = intent.getIntExtra("id", 0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading("Hồ sơ bảo hành", "Theo dõi thông tin, lịch hẹn và lịch sử xử lý.")
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun form(action: String, shop: Int = 0, schedule: Int = 0) {
        startActivity(
            Intent(this, WarrantyActionActivity::class.java)
                .putExtra("action", action)
                .putExtra("id", id)
                .putExtra("shop", shop)
                .putExtra("schedule", schedule)
        )
    }

    private fun load() {
        while (content.childCount > 2) content.removeViewAt(2)
        action("Tải lại hồ sơ") { load() }
        val role = SessionManager(this).getRoleType()
        if (intent.getStringExtra("kind") == "warranty")
            request({ api.warranty(id) }) { d ->
                val w = d.warranty
                cardText(
                    card(),
                    w.warrantyCode,
                    "${if(w.isActive) "Còn hiệu lực" else "Hết hiệu lực"}\n${w.startDate} – ${w.endDate}\n${d.covered?.description.orEmpty()}\n${w.terms.orEmpty()}",
                )
                if (role == 1 && w.isActive && d.requests.none { it.status in 1..4 })
                    action("Yêu cầu bảo hành", primary = true) { form("claim") }
                section("Yêu cầu liên quan")
                d.requests.forEach { r ->
                    val panel = card()
                    cardText(
                        panel,
                        "#${r.warrantyRequestId} · ${WarrantyRules.status(r.status)}",
                        r.issueDescription,
                    )
                    action("Xem tiến độ", panel) {
                        startActivity(
                            Intent(this, WarrantyDetailActivity::class.java)
                                .putExtra("kind", "request")
                                .putExtra("id", r.warrantyRequestId)
                        )
                    }
                }
            }
        else
            request({ api.request(id) }) { d ->
                val r = d.request
                cardText(
                    card(),
                    "Yêu cầu #$id",
                    "${WarrantyRules.status(r.status)}\n${r.issueDescription}\n${d.covered?.description.orEmpty()}\n${d.address?.addressLine ?: "Bảo hành tại cửa hàng"}",
                )
                if (r.inspectionCovered != null)
                    cardText(
                        card(),
                        "Kết quả kiểm tra",
                        "${if(r.inspectionCovered) "Đủ điều kiện" else "Không đủ điều kiện"}\n${r.inspectionNote.orEmpty()}",
                    )
                if (r.customerRespondedAt != null)
                    cardText(
                        card(),
                        "Phản hồi khách hàng",
                        "${if(r.customerAccepted==true) "Đồng ý" else "Chưa đồng ý"}\n${r.customerFeedback.orEmpty()}",
                    )
                val actions =
                    WarrantyRules.actions(
                        role,
                        r.status,
                        r.inspectionCovered,
                        r.customerRespondedAt != null,
                    )
                actions.forEach { a ->
                    action(actionTitle(a), primary = true) { form(a, r.shopId) }
                }
                section("Lịch hẹn bảo hành")
                d.schedules.forEach { s ->
                    val panel = card()
                    cardText(
                        panel,
                        "Lịch #${s.warrantyScheduleId}",
                        "${time(s.startTime)} – ${time(s.endTime)}\n${if(!s.isCurrent) "Lịch đã kết thúc / hủy" else if(s.customerConfirmedAt!=null) "Khách đã xác nhận" else "Chờ khách xác nhận"}",
                    )
                    if (
                        s.isCurrent && role == 1 && s.customerConfirmedAt == null && r.status == 2
                    ) {
                        action("Xác nhận lịch", panel, true) {
                            form("acceptSchedule", schedule = s.warrantyScheduleId)
                        }
                        action("Từ chối lịch", panel) {
                            form("declineSchedule", schedule = s.warrantyScheduleId)
                        }
                    }
                    if (s.isCurrent && role == 2 && r.status == 2)
                        action("Hủy lịch này", panel) {
                            form("cancelSchedule", schedule = s.warrantyScheduleId)
                        }
                }
                section("Lịch sử xử lý")
                d.history.forEach { h ->
                    cardText(
                        card(),
                        time(h.createdAt),
                        "${WarrantyRules.status(h.oldStatus)} → ${WarrantyRules.status(h.newStatus)}\n${h.note}",
                    )
                }
            }
    }
}

internal fun actionTitle(action: String) =
    mapOf(
            "claim" to "Yêu cầu bảo hành",
            "assign" to "Phân công kỹ thuật viên",
            "schedule" to "Đề xuất lịch hẹn",
            "start" to "Bắt đầu bảo hành",
            "inspection" to "Ghi kết quả kiểm tra",
            "complete" to "Báo cáo hoàn thành",
            "resolve" to "Nghiệm thu bảo hành",
            "reject" to "Từ chối yêu cầu",
            "cancel" to "Hủy yêu cầu",
            "feedback" to "Phản hồi kết quả",
            "acceptSchedule" to "Xác nhận lịch hẹn",
            "declineSchedule" to "Từ chối lịch hẹn",
            "cancelSchedule" to "Hủy lịch hẹn",
            "policy" to "Cập nhật chính sách",
        )
        .getValue(action)
