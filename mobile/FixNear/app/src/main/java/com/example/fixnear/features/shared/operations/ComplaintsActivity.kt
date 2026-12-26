package com.example.fixnear.features.shared.operations

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.operations.*

class ComplaintsActivity : FeatureScreen() {
    private val api
        get() = RetrofitClient.operationsApi

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading(
            "Khiếu nại & phản hồi",
            "Trao đổi với cửa hàng và theo dõi việc giải quyết của hệ thống.",
        )
        val repair = intent.getIntExtra("REPAIR_REQUEST_ID", 0)
        val id = intent.getIntExtra("id", 0)
        when {
            repair > 0 -> {
                cardText(
                    card(),
                    "Yêu cầu sửa chữa #$repair",
                    "Mỗi đơn chỉ có một khiếu nại đang được xử lý.",
                )
                val subject = field("Tiêu đề (tối đa 200 ký tự)")
                val description = field("Nội dung (tối đa 2.000 ký tự)", multiline = true)
                action("Gửi khiếu nại", primary = true) {
                    val title = subject.text.toString().trim()
                    val body = description.text.toString().trim()
                    if (title.length !in 1..200 || body.length !in 1..2000) {
                        message("Nhập tiêu đề và nội dung trong giới hạn cho phép.")
                        return@action
                    }
                    request({ api.complain(ComplaintInput(repair, title, body)) }) {
                        message("Đã gửi khiếu nại.")
                        finish()
                    }
                }
            }
            id > 0 -> {
                val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                content.addView(rows)
                fun load() {
                    request({ api.complaint(id) }) { d ->
                        rows.removeAllViews()
                        cardText(
                            card(rows),
                            d.complaint.subject,
                            "${complaintState(d.complaint.state)}\n${d.complaint.description}",
                        )
                        d.events.forEach { e ->
                            cardText(
                                card(rows),
                                com.example.fixnear.features.shared.warranty.time(e.createdAt),
                                e.note,
                            )
                        }
                    }
                }
                val note = field("Phản hồi bổ sung", multiline = true)
                action("Gửi phản hồi", primary = true) {
                    val value = note.text.toString().trim()
                    if (value.length !in 1..2000) {
                        note.error = "Nội dung từ 1–2.000 ký tự"
                        return@action
                    }
                    request({ api.reply(id, NoteInput(value)) }) {
                        note.text.clear()
                        load()
                    }
                }
                action("Tải lại") { load() }
                load()
            }
            else -> {
                val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                fun load() {
                    request({
                        val shop = intent.getIntExtra("SHOP_ID", 0).takeIf { it > 0 }
                        val first = api.complaints(1, shop)
                        if (!first.isSuccessful) return@request first
                        val firstPage = first.body() ?: return@request first
                        val all = firstPage.items.toMutableList()
                        var page = 2
                        while (all.size < firstPage.total) {
                            val response = api.complaints(page++, shop)
                            if (!response.isSuccessful) return@request response
                            val items = response.body()?.items.orEmpty()
                            if (items.isEmpty()) break
                            all.addAll(items)
                        }
                        retrofit2.Response.success(firstPage.copy(items = all.distinctBy { it.id }))
                    }) { result ->
                        rows.removeAllViews()
                        state.text =
                            if (result.total == 0) "Chưa có khiếu nại."
                            else "${result.total} khiếu nại"
                        result.items.forEach { c ->
                            val panel = card(rows)
                            cardText(
                                panel,
                                c.subject,
                                "${complaintState(c.state)}\n${c.description}",
                            )
                            action("Xem lịch sử & phản hồi", panel, true) {
                                startActivity(
                                    Intent(this, ComplaintsActivity::class.java)
                                        .putExtra("id", c.id)
                                )
                            }
                        }
                    }
                }
                if (com.example.fixnear.core.session.SessionManager(this).getRoleType() == 1)
                    action("Chọn đơn cần phản ánh") {
                        startActivity(
                            Intent(
                                this,
                                com.example.fixnear.features.customer.repair
                                        .CustomerRepairRequestsActivity::class
                                    .java,
                            )
                        )
                    }
                action("Tải lại") { load() }
                content.addView(rows)
                load()
            }
        }
    }
}

private fun complaintState(state: Int) =
    listOf("Không xác định", "Mới tiếp nhận", "Đang xem xét", "Đã giải quyết", "Từ chối").getOrElse(
        state
    ) {
        "Không xác định"
    }
