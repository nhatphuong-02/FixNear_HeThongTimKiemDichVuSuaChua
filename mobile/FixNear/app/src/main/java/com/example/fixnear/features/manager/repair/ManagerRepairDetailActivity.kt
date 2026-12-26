package com.example.fixnear.features.manager.repair

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.*
import com.example.fixnear.data.dto.repair.AcceptRepairRequest
import com.example.fixnear.data.dto.repair.RejectRepairRequest
import com.example.fixnear.databinding.DialogManagerRepairDecisionBinding
import com.example.fixnear.features.customer.repair.*
import com.example.fixnear.features.customer.schedule.ScheduleActions
import com.example.fixnear.features.customer.schedule.ScheduleDisplay
import com.example.fixnear.features.manager.assignment.ManagerAssignActivity
import com.example.fixnear.features.shared.operations.BillingActivity
import com.example.fixnear.features.shared.operations.QuoteReadActivity
import com.google.gson.JsonObject

/** Same foldable detail components as customer; actions follow the server lifecycle. */
class ManagerRepairDetailActivity : FeatureScreen() {
    private val shop
        get() = intent.getIntExtra("SHOP_ID", 0)

    private val repair
        get() = intent.getIntExtra("REPAIR_REQUEST_ID", 0)

    private fun token() =
        "Bearer " + SessionManager(this).getToken().orEmpty().removePrefix("Bearer ")

    private lateinit var rows: LinearLayout
    private val expanded = linkedSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading("Chi tiết yêu cầu", "Kiểm tra thông tin và xử lý theo tiến trình sửa chữa.")
        expanded.addAll(savedInstanceState?.getStringArrayList("expanded").orEmpty())
        action("Làm mới") { load() }
        rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(rows)
        refreshOnReturn = { load() }
        load()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putStringArrayList("expanded", ArrayList(expanded))
        super.onSaveInstanceState(outState)
    }

    private fun items(o: JsonObject, key: String): List<JsonObject> =
        o.get(key)
            ?.takeIf { it.isJsonArray }
            ?.asJsonArray
            ?.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }
            .orEmpty()

    private fun text(o: JsonObject?, key: String) = RepairUi.field(o, key)

    private fun number(o: JsonObject?, key: String) = RepairUi.number(o, key)

    private fun open(target: Class<*>, quote: Int = 0) {
        startActivity(
            Intent(this, target)
                .putExtra("SHOP_ID", shop)
                .putExtra("REPAIR_REQUEST_ID", repair)
                .putExtra("QUOTE_ID", quote)
        )
    }

    private fun load() {
        if (shop <= 0 || repair <= 0) {
            state.text = "Vui lòng chọn yêu cầu trong cửa hàng."
            return
        }
        request({ RetrofitClient.managerRepairApi.getRepairDetail(token(), repair, shop) }) { raw ->
            val root = raw.asJsonObject
            val o = root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: root
            render(o)
        }
    }

    private fun render(o: JsonObject) {
        rows.removeAllViews()
        val status = number(o, "status")
        state.text = RepairUi.status(status)
        val assignments = items(o, "assignments")
        val accepted = assignments.firstOrNull { number(it, "assignmentStatus") == 2 }
        val offered = assignments.any { number(it, "assignmentStatus") == 1 }
        val schedules = items(o, "schedules")
        val currentSchedules =
            schedules.filter { text(it, "isCurrent") == "true" && number(it, "status") in 1..2 }
        val next = card(rows)
        val title =
            when (status) {
                1 -> "Tiếp nhận yêu cầu"
                2 -> if (offered) "Chờ kỹ thuật viên nhận việc" else "Phân công kỹ thuật viên"
                4 ->
                    if (currentSchedules.isEmpty() && accepted != null) "Đề xuất lịch hẹn"
                    else if (currentSchedules.any { text(it, "customerConfirmedAt").isBlank() })
                        "Chờ khách hàng xác nhận lịch"
                    else "Chờ kỹ thuật viên khảo sát"
                5 -> "Kiểm tra báo giá sau khảo sát"
                6 -> "Chờ khách hàng phản hồi báo giá"
                7,
                8 -> "Theo dõi công việc sửa chữa"
                9 -> "Nghiệm thu và thanh toán"
                10 -> "Đã hoàn tất thanh toán"
                else -> "Yêu cầu đã kết thúc"
            }
        val hint =
            when (status) {
                1 -> "Kiểm tra nhu cầu của khách hàng và khả năng phục vụ trước khi phản hồi."
                2 -> "Chọn kỹ thuật viên phù hợp và theo dõi phản hồi nhận việc."
                4 -> "Thống nhất thời gian với khách hàng trước khi khảo sát thiết bị."
                5 -> "Kiểm tra hạng mục, chi phí và bảo hành trước khi gửi báo giá."
                6 -> "Theo dõi phản hồi của khách hàng trước khi tiếp tục sửa chữa."
                7,
                8 -> "Theo dõi công việc theo báo giá đã được khách hàng chấp nhận."
                9 -> "Kiểm tra báo cáo hoàn thành, phát hành hóa đơn và xử lý thanh toán."
                10 -> "Công việc đã hoàn tất. Bạn có thể xem lại hóa đơn và thanh toán."
                else -> "Xem lại thông tin và tiến trình của yêu cầu."
            }
        cardText(next, title, hint)
        if (status == 1) {
            action("Tiếp nhận yêu cầu", next, true) { decide(true) }
            action("Từ chối và ghi lý do", next) { decide(false) }
        }
        if (status == 2 && !offered)
            action("Phân công kỹ thuật viên", next, true) {
                open(ManagerAssignActivity::class.java)
            }
        if (status == 4 && currentSchedules.isEmpty() && accepted != null)
            action("Đề xuất lịch hẹn", next, true) {
                ScheduleActions.propose(this, shop, repair, number(accepted, "technicianId")) {
                    load()
                }
            }
        val overdue =
            currentSchedules.any {
                number(it, "status") == 1 &&
                    text(it, "isCurrent") == "true" &&
                    text(it, "endTime").isNotBlank() &&
                    ScheduleDisplay.isOverdue(text(it, "endTime"))
            }
        if (status == 4 && overdue && accepted != null) {
            cardText(
                next,
                "Lịch hẹn đã quá hạn",
                "Liên hệ khách hàng và đề xuất thời gian mới để tiếp tục công việc.",
            )
            action("Hủy lịch quá hạn và hẹn lại", next, true) {
                val old = currentSchedules.first { ScheduleDisplay.isOverdue(text(it, "endTime")) }
                ScheduleActions.cancel(this, shop, number(old, "repairScheduleId"), onConflict = { load() }) {
                    load()
                    ScheduleActions.propose(this, shop, repair, number(accepted, "technicianId")) {
                        load()
                    }
                }
            }
        }
        val latestQuote = items(o, "quotes").firstOrNull()
        if (status in 5..9 && latestQuote != null) {
            action(
                if (number(latestQuote, "status") == 1) "Xem chi tiết và gửi báo giá"
                else "Xem chi tiết báo giá",
                next,
                true,
            ) {
                open(QuoteReadActivity::class.java, number(latestQuote, "quoteId"))
            }
        }
        if (status in 9..10)
            action("Nghiệm thu, hóa đơn và thanh toán", next, true) {
                open(BillingActivity::class.java)
            }
        val sections = RepairDetailSections(this, rows, expanded)
        sections.progress(repairProgress(status, items(o, "history")))
        sections.add(
            "Thông tin yêu cầu",
            listOf(
                "Cửa hàng: " + text(o, "shopName"),
                "Khách hàng: " + text(o, "customerName"),
                "Ngày tạo: " + RepairUi.date(text(o, "createdAt")),
            ),
        )
        val address = RepairUi.obj(o, "address")
        sections.add(
            "Địa chỉ và hình thức sửa chữa",
            listOf(
                if (number(o, "repairMethod") == 1) "Sửa tại nhà" else "Mang đến cửa hàng",
                listOf("addressLine", "wardName", "provinceName")
                    .map { text(address, it) }
                    .filter { it.isNotBlank() }
                    .joinToString(", "),
            ),
        )
        sections.add(
            "Dịch vụ và tình trạng thiết bị",
            listOf(text(o, "description")) + items(o, "services").map { text(it, "serviceName") },
        )
        sections.body("Hình ảnh thiết bị") { box ->
            val images = items(o, "images")
            if (images.isEmpty()) box.addView(label("Chưa có ảnh đính kèm.", light = false))
            images.forEach {
                RepairRequestPhotos.add(this, box, text(it, "imageUrl"), text(it, "caption"))
            }
        }
        sections.add(
            "Thời gian mong muốn",
            listOf(
                text(o, "preferredDate") +
                    " · " +
                    text(o, "preferredTimeFrom").take(5) +
                    " – " +
                    text(o, "preferredTimeTo").take(5)
            ),
        )
        sections.add(
            "Phân công kỹ thuật viên",
            assignments.map {
                text(it, "technicianName") +
                    " · " +
                    when (number(it, "assignmentStatus")) {
                        1 -> "Chờ nhận việc"
                        2 -> "Đã nhận việc"
                        3 -> "Đã từ chối"
                        4 -> "Đã hủy"
                        else -> "Đang cập nhật"
                    }
            },
        )
        expanded.add("Lịch hẹn sửa chữa hiện tại")
        sections.body("Lịch hẹn sửa chữa hiện tại") { box ->
            if (schedules.isEmpty()) box.addView(label("Chưa có lịch hẹn.", light = false))
            schedules.forEach { schedule ->
                box.addView(
                    label(
                        ScheduleDisplay.time(text(schedule, "startTime")) +
                            "\n" +
                            ScheduleDisplay.time(text(schedule, "endTime")) +
                            "\n" +
                            text(schedule, "technicianName"),
                        light = false,
                    )
                )
                box.addView(
                    label(
                        ScheduleDisplay.status(text(schedule, "status")) +
                            " · " +
                            if (text(schedule, "customerConfirmedAt").isBlank())
                                "Chờ khách xác nhận"
                            else "Khách đã xác nhận",
                        light = false,
                    )
                )
                if (status == 4)
                    action("Hủy lịch để đề xuất lại", box) {
                        ScheduleActions.cancel(this, shop, number(schedule, "repairScheduleId"), onConflict = { load() }) {
                            load()
                        }
                    }
            }
        }
        val quotes = items(o, "quotes")
        if (quotes.isNotEmpty()) {
            section("Báo giá", rows)
            quotes.forEach { q ->
                val panel = card(rows)
                cardText(
                    panel,
                    if (number(q, "status") == 1) "Báo giá cần kiểm tra" else "Báo giá sửa chữa",
                    "Xem chi tiết các hạng mục và chi phí.",
                )
                action(
                    if (number(q, "status") == 1) "Kiểm tra và gửi báo giá" else "Xem báo giá",
                    panel,
                    true,
                ) {
                    open(QuoteReadActivity::class.java, number(q, "quoteId"))
                }
            }
        }
    }

    private fun decide(accept: Boolean) {
        val builder = CreamDialogs.builder(this)
        val form =
            DialogManagerRepairDecisionBinding.inflate(
                android.view.LayoutInflater.from(builder.context)
            )
        form.decisionDescription.text =
            if (accept) "Bạn có thể thêm ghi chú khi tiếp nhận yêu cầu."
            else "Vui lòng nhập lý do để khách hàng biết vì sao yêu cầu bị từ chối."
        val input = form.decisionNote
        val dialog =
            builder
                .setTitle(if (accept) "Tiếp nhận yêu cầu" else "Từ chối yêu cầu")
                .setView(form.root)
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                    if (accept) com.example.fixnear.R.string.repair_decision_accept
                    else com.example.fixnear.R.string.repair_decision_reject,
                    null,
                )
                .create()
        dialog.setOnShowListener {
            // Chữ tối trên nút cam, không dùng màu cam cho cả chữ và nền.
            dialog.getButton(-1).apply {
                text =
                    getString(
                        if (accept) com.example.fixnear.R.string.repair_decision_accept
                        else com.example.fixnear.R.string.repair_decision_reject
                    )
                setTextColor(getColor(com.example.fixnear.R.color.text_primary_card))
                textSize = 14f
                maxLines = 1
                minWidth = dp(96)
            }
            dialog.getButton(-1).setOnClickListener {
                val value = input.text.toString().trim()
                if ((!accept && value.isBlank()) || value.length > 500) {
                    input.error = "Nội dung tối đa 500 ký tự; từ chối cần lý do."
                    return@setOnClickListener
                }
                command({
                    if (accept)
                        RetrofitClient.managerRepairApi.acceptRepair(
                            token(),
                            repair,
                            shop,
                            AcceptRepairRequest(value.ifBlank { null }),
                        )
                    else
                        RetrofitClient.managerRepairApi.rejectRepair(
                            token(),
                            repair,
                            shop,
                            RejectRepairRequest(value),
                        )
                }) {
                    dialog.dismiss()
                    load()
                }
            }
        }
        dialog.show()
    }
}
