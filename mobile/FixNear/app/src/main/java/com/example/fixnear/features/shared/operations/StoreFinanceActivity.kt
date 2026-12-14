package com.example.fixnear.features.shared.operations

import android.os.Bundle
import android.text.InputType
import android.widget.LinearLayout
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.*
import com.example.fixnear.data.dto.operations.*
import java.text.NumberFormat
import java.time.OffsetDateTime
import java.util.Locale

class StoreFinanceActivity : FeatureScreen() {
    private val api
        get() = RetrofitClient.operationsApi

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shop = intent.getIntExtra("SHOP_ID", 0)
        when (intent.getStringExtra("mode")) {
            "fee" -> {
                heading(
                    "Phí di chuyển",
                    "Mức phí áp dụng cho các đơn mới theo chính sách của cửa hàng.",
                )
                val amount =
                    field("Phí di chuyển (VNĐ, 0–10.000.000)", input = InputType.TYPE_CLASS_NUMBER)
                action("Lưu mức phí", primary = true) {
                    val value = amount.text.toString().toLongOrNull()
                    if (value == null || value !in 0..10000000) {
                        amount.error = "Nhập số tiền hợp lệ"
                        return@action
                    }
                    request({ api.fee(shop, FeeInput(value)) }) { message("Đã lưu phí di chuyển.") }
                }
                request({ api.fee(shop) }) { amount.setText(it.travelFee.toString()) }
            }
            "bank" -> bankForm(shop)
            "settlements" -> {
                heading(
                    "Đối soát phí nền tảng",
                    "Theo dõi khoản phí đã được hệ thống xác nhận đối soát.",
                )
                val filter =
                    selector("Trạng thái", listOf("Tất cả", "Chưa đối soát", "Đã đối soát"))
                var page = 1
                val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                fun load(next: Int) {
                    request({
                        api.settlements(
                            shop.takeIf { it > 0 },
                            next,
                            when (filter.selectedItemPosition) {
                                1 -> false
                                2 -> true
                                else -> null
                            },
                        )
                    }) { result ->
                        if (next == 1) rows.removeAllViews()
                        page = next
                        state.text = "${result.total} hóa đơn"
                        result.items.forEach { s ->
                            cardText(
                                card(rows),
                                s.invoiceNumber,
                                "Phí nền tảng: ${money(s.platformFee)}\n${if(s.settlement==null) "Chưa đối soát" else "Đã đối soát · ${s.settlement.reference.orEmpty()}"}",
                            )
                        }
                    }
                }
                action("Áp dụng bộ lọc") { load(1) }
                content.addView(rows)
                action("Trang tiếp theo") { load(page + 1) }
                load(1)
            }
            else -> {
                heading(
                    "Doanh thu cửa hàng",
                    "Tổng hợp các khoản thanh toán thành công theo khoảng thời gian.",
                )
                val start =
                    DateTimeField(
                        this,
                        "Từ",
                        OffsetDateTime.now()
                            .withDayOfMonth(1)
                            .withHour(0)
                            .withMinute(0)
                            .withSecond(0)
                            .withNano(0),
                    )
                val end =
                    DateTimeField(
                        this,
                        "Đến",
                        OffsetDateTime.now()
                            .plusDays(1)
                            .withHour(0)
                            .withMinute(0)
                            .withSecond(0)
                            .withNano(0),
                    )
                val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                fun load() {
                    if (
                        end.value <= start.value ||
                            java.time.Duration.between(start.value, end.value).toDays() > 366
                    ) {
                        message("Khoảng báo cáo tối đa 366 ngày.")
                        return
                    }
                    request({
                        api.revenue(
                            start.value.toString(),
                            end.value.toString(),
                            shop.takeIf { it > 0 },
                        )
                    }) { r ->
                        rows.removeAllViews()
                        cardText(
                            card(rows),
                            money(r.received),
                            "Đã thu từ ${r.paymentCount} giao dịch\nPhí di chuyển: ${money(r.travelFees)}\nPhí nền tảng: ${money(r.platformFees)}\nSau phí nền tảng: ${money(r.shopAmountAfterPlatformFee)}",
                        )
                        rows.addView(
                            label(
                                "Khoản sau phí nền tảng chưa trừ chi phí linh kiện và nhân công.",
                                13f,
                            ),
                            spaced(),
                        )
                        r.shops.forEach { s ->
                            cardText(
                                card(rows),
                                s.shopName,
                                "Đã thu: ${money(s.received)}\nSau phí nền tảng: ${money(s.shopAmountAfterPlatformFee)}\n${s.paymentCount} giao dịch",
                            )
                        }
                    }
                }
                action("Xem báo cáo", primary = true) { load() }
                content.addView(rows)
                load()
            }
        }
    }
}

internal fun money(value: Number) =
    NumberFormat.getCurrencyInstance(Locale.forLanguageTag("vi-VN")).format(value)
