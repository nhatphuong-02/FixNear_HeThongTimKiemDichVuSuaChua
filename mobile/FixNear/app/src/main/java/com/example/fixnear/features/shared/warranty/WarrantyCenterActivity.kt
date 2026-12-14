package com.example.fixnear.features.shared.warranty

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.assistant.AssistantShop
import com.example.fixnear.data.dto.warranty.*
import java.time.OffsetDateTime

class WarrantyCenterActivity : FeatureScreen() {
    private val api
        get() = RetrofitClient.warrantyApi

    private var page = 1
    private lateinit var rows: LinearLayout
    private lateinit var nextButton: com.google.android.material.button.MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading(
            "Bảo hành & hậu mãi",
            "Phiếu bảo hành, tiến độ xử lý và lịch hẹn được theo dõi tại một nơi.",
        )
        val role = SessionManager(this).getRoleType()
        val modes =
            if (role == 3) listOf("requests", "schedules")
            else if (role == 2) listOf("warranties", "requests", "schedules", "policies")
            else listOf("warranties", "requests", "schedules")
        val titles =
            mapOf(
                "warranties" to "Phiếu bảo hành",
                "requests" to "Yêu cầu bảo hành",
                "schedules" to "Lịch bảo hành",
                "policies" to "Chính sách cửa hàng",
            )
        val mode = selector("Bạn muốn xem", modes.map { titles.getValue(it) })
        val filter =
            selector(
                "Trạng thái yêu cầu",
                listOf("Tất cả") + (1..7).map { WarrantyRules.status(it) },
            )
        val active = selector("Hiệu lực phiếu", listOf("Tất cả", "Còn hiệu lực", "Hết hiệu lực"))
        var shops = emptyList<AssistantShop>()
        val shop =
            if (role == 2) selector("Cửa hàng", listOf("Tất cả cửa hàng được phép")) else null
        if (shop != null)
            loadOptions({ RetrofitClient.assistantApi.context() }) { ctx ->
                shops = ctx.shops
                shop.adapter =
                    android.widget.ArrayAdapter(
                        this,
                        com.example.fixnear.R.layout.item_role_location,
                        listOf("Tất cả cửa hàng được phép") + shops.map { it.shopName },
                    )
            }
        val kind =
            if (role == 2)
                selector("Loại chính sách", listOf("Dịch vụ", "Hạng mục sửa chữa", "Linh kiện"))
            else null
        var from = OffsetDateTime.now().withHour(0).withMinute(0).withSecond(0).withNano(0)
        var to = from.plusDays(30)
        val dates = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        content.addView(
            dates,
            spaced().apply {
                topMargin = dp(16)
                bottomMargin = dp(4)
            },
        )
        val start = action("Từ: ${from.toLocalDate()}", dates) {}
        start.setOnClickListener {
            date(from) {
                from = it
                start.text = "Từ: ${from.toLocalDate()}"
            }
        }
        val end = action("Đến: ${to.toLocalDate()}", dates) {}
        end.setOnClickListener {
            date(to) {
                to = it
                end.text = "Đến: ${to.toLocalDate()}"
            }
        }
        listOf(start, end).forEachIndexed { index, it ->
            it.layoutParams =
                LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (index == 0) marginEnd = dp(6) else marginStart = dp(6)
                }
            it.textSize = 12f
        }
        rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var appliedKey: String? = null
        fun load(requestedPage: Int) {
            val selected = modes[mode.selectedItemPosition]
            val shopId =
                shops.getOrNull((shop?.selectedItemPosition ?: 0) - 1)?.shopId
                    ?: intent.getIntExtra("SHOP_ID", 0).takeIf { it > 0 }
            val key =
                "$selected|$shopId|${filter.selectedItemPosition}|${active.selectedItemPosition}|${kind?.selectedItemPosition}|$from|$to"
            val next = if (appliedKey == key) requestedPage else 1
            if (next == 1) rows.removeAllViews()
            fun count(total: Int, size: Int, pageSize: Int) {
                nextButton.visibility =
                    if (size > 0 && next * pageSize < total) android.view.View.VISIBLE
                    else android.view.View.GONE
                page = next
                appliedKey = key
                state.text =
                    if (total == 0) "Chưa có dữ liệu phù hợp."
                    else "${titles[selected]} · $total hồ sơ${if(size==0) " · Đã tải hết" else ""}"
            }
            when (selected) {
                "warranties" ->
                    request({
                        api.warranties(
                            next,
                            shopId,
                            when (active.selectedItemPosition) {
                                1 -> true
                                2 -> false
                                else -> null
                            },
                        )
                    }) { result ->
                        count(result.total, result.items.size, result.pageSize)
                        result.items.forEach { w ->
                            val panel = card(rows)
                            cardText(
                                panel,
                                w.warrantyCode,
                                "${if(w.isActive) "Còn hiệu lực" else "Hết hiệu lực"}\n${w.startDate} – ${w.endDate}\n${w.terms.orEmpty()}",
                            )
                            action("Xem phiếu & yêu cầu hỗ trợ", panel, true) {
                                detail("warranty", w.warrantyId)
                            }
                        }
                    }
                "requests" ->
                    request({
                        api.requests(next, shopId, filter.selectedItemPosition.takeIf { it > 0 })
                    }) { result ->
                        count(result.total, result.items.size, result.pageSize)
                        result.items.forEach { r ->
                            val panel = card(rows)
                            cardText(
                                panel,
                                "Yêu cầu #${r.warrantyRequestId}",
                                "${WarrantyRules.status(r.status)}\n${r.issueDescription}",
                            )
                            action("Theo dõi & xử lý", panel, true) {
                                detail("request", r.warrantyRequestId)
                            }
                        }
                    }
                "schedules" -> {
                    if (to <= from || java.time.Duration.between(from, to).toDays() > 93) {
                        message("Khoảng xem lịch phải lớn hơn 0 và tối đa 93 ngày.")
                        return
                    }
                    request({ api.schedules(from.toString(), to.toString(), next, shopId) }) {
                        result ->
                        count(result.total, result.items.size, result.pageSize)
                        result.items.forEach { s ->
                            val panel = card(rows)
                            cardText(
                                panel,
                                "Lịch bảo hành #${s.warrantyScheduleId}",
                                "${time(s.startTime)} – ${time(s.endTime)}\n${if(s.customerConfirmedAt!=null) "Khách đã xác nhận" else "Chờ khách xác nhận"}",
                            )
                            action("Mở yêu cầu", panel) { detail("request", s.warrantyRequestId) }
                        }
                    }
                }
                "policies" -> {
                    if (shopId == null) {
                        message("Chọn một cửa hàng trước khi xem chính sách.")
                        return
                    }
                    val policyKind = (kind?.selectedItemPosition ?: 0) + 1
                    request({ api.policies(shopId, policyKind, next) }) { result ->
                        count(result.total, result.items.size, result.pageSize)
                        result.items.forEach { p ->
                            val panel = card(rows)
                            cardText(
                                panel,
                                p.name,
                                "${p.warrantyDays} ngày\n${p.warrantyTerms ?: "Chưa có điều khoản"}",
                            )
                            if (p.isActive)
                                action("Cập nhật chính sách", panel) {
                                    startActivity(
                                        Intent(this, WarrantyActionActivity::class.java)
                                            .putExtra("action", "policy")
                                            .putExtra("shop", shopId)
                                            .putExtra("kind", policyKind)
                                            .putExtra("catalog", p.catalogId)
                                            .putExtra("days", p.warrantyDays)
                                            .putExtra("terms", p.warrantyTerms)
                                    )
                                }
                        }
                    }
                }
            }
        }
        action("Tra cứu", primary = true) { load(1) }
        content.addView(rows)
        nextButton =
            action("Xem thêm kết quả") { load(page + 1) }
                .apply { visibility = android.view.View.GONE }
        refreshOnReturn = { load(1) }
        load(1)
    }

    private fun detail(kind: String, id: Int) {
        startActivity(
            Intent(this, WarrantyDetailActivity::class.java)
                .putExtra("kind", kind)
                .putExtra("id", id)
        )
    }

    private fun date(value: OffsetDateTime, done: (OffsetDateTime) -> Unit) {
        android.app
            .DatePickerDialog(
                this,
                { _, y, m, d ->
                    done(value.withDayOfMonth(1).withYear(y).withMonth(m + 1).withDayOfMonth(d))
                },
                value.year,
                value.monthValue - 1,
                value.dayOfMonth,
            )
            .show()
    }
}

internal fun time(value: String) =
    runCatching {
            java.time.Instant.parse(
                    if (value.endsWith("Z") || value.contains('+')) value else value + "Z"
                )
                .atZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))
                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
        }
        .getOrDefault(value.replace('T', ' ').take(16))
