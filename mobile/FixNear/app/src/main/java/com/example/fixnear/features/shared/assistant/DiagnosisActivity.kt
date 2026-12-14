package com.example.fixnear.features.shared.assistant

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.LinearLayout
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.assistant.DiagnosisInput

class DiagnosisActivity : FeatureScreen() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading(
            "Thiết bị đang gặp vấn đề gì?",
            "Mô tả dấu hiệu để FixNear gợi ý dịch vụ phù hợp trước khi đặt lịch.",
        )
        cardText(
            card(),
            "Bắt đầu từ triệu chứng",
            "Ví dụ: Máy lạnh vẫn chạy nhưng không mát, phát tiếng ồn khi bật.",
        )
        val query =
            field(
                "Mô tả tình trạng (2–300 ký tự)",
                input = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE,
                multiline = true,
            )
        val ai = check("Cho phép gửi mô tả đến AI để nhận gợi ý. Không nhập thông tin cá nhân.")
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        action("Tìm hướng xử lý", primary = true) {
            val text = query.text.toString().trim()
            if (text.length !in 2..300) {
                query.error = "Mô tả từ 2–300 ký tự"
                return@action
            }
            request({
                RetrofitClient.assistantApi.diagnose(DiagnosisInput(text, useAi = ai.isChecked))
            }) { result ->
                results.removeAllViews()
                cardText(
                    card(results),
                    if (result.source == "ai") "Gợi ý từ AI" else "Gợi ý từ danh mục dịch vụ",
                    result.message,
                )
                result.suggestions.forEach { s ->
                    val panel = card(results)
                    cardText(
                        panel,
                        s.serviceName,
                        "${s.categoryName}\n${s.reason.orEmpty()}\n${s.matchingShopCount} cửa hàng phù hợp",
                    )
                    action("Xem dịch vụ & đặt lịch", panel, true) {
                        startActivity(
                            Intent(
                                    this,
                                    com.example.fixnear.features.customer.catalog
                                            .CustomerCatalogActivity::class
                                        .java,
                                )
                                .putExtra("CATEGORY_ID", s.categoryId)
                                .putExtra("SEARCH_QUERY", s.serviceName)
                        )
                    }
                }
                results.addView(
                    label(
                        "Gợi ý ban đầu cần được kỹ thuật viên kiểm tra thực tế trước khi kết luận.",
                        13f,
                    ),
                    spaced(),
                )
            }
        }
        content.addView(results)
    }
}
