package com.example.fixnear.features.shared.operations

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.quote.QuoteReadRecord

/** Màn đọc/đối chiếu phiên bản cho mọi vai trò; không trao quyền sửa báo giá cho quản lý. */
class QuoteReadActivity : FeatureScreen() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra("QUOTE_ID", 0)
        heading("Chi tiết báo giá", "Kiểm tra từng hạng mục, phí và điều khoản bảo hành.")
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        if (intent.getBooleanExtra("versions", false)) {
            var page = 1
            fun load(next: Int) {
                request({ RetrofitClient.quoteReadApi.versions(id, next) }) { result ->
                    if (next == 1) rows.removeAllViews()
                    page = next
                    state.text = "${result.total} phiên bản lưu trữ"
                    result.items.forEach { version ->
                        section("Phiên bản ${version.versionNo}", rows)
                        rows.addView(
                            label(
                                "${com.example.fixnear.features.shared.warranty.time(version.createdAt)} · ${version.reason.orEmpty()}",
                                13f,
                            ),
                            spaced(),
                        )
                        render(version.snapshot, rows)
                    }
                }
            }
            refreshShortcut { load(1) }
            content.addView(rows)
            action("Phiên bản trước đó") { load(page + 1) }
            load(1)
        } else {
            action("Lịch sử phiên bản") {
                startActivity(
                    Intent(this, QuoteReadActivity::class.java)
                        .putExtra("QUOTE_ID", id)
                        .putExtra("versions", true)
                )
            }
            fun load() {
                request({ RetrofitClient.quoteReadApi.detail(id) }) { result ->
                    rows.removeAllViews()
                    render(result.data, rows)
                    if (
                        com.example.fixnear.core.session.SessionManager(this).getRoleType() == 2 &&
                            result.data.status == 1
                    ) {
                        action("Gửi báo giá cho khách hàng", rows, true) {
                            com.example.fixnear.core.ui.CreamDialogs.builder(this)
                                .setTitle("Gửi báo giá?")
                                .setMessage(
                                    "Xác nhận đã kiểm tra các hạng mục, chi phí và bảo hành."
                                )
                                .setNegativeButton("Kiểm tra lại", null)
                                .setPositiveButton("Gửi báo giá") { _, _ ->
                                    command({ RetrofitClient.quoteReadApi.send(id) }) { load() }
                                }
                                .show()
                        }
                    }
                    result.data.history.orEmpty().forEach { h ->
                        cardText(
                            card(rows),
                            com.example.fixnear.features.shared.warranty.time(h.createdAt),
                            h.changeNote.orEmpty(),
                        )
                    }
                }
            }
            refreshShortcut { load() }
            content.addView(rows)
            load()
        }
    }

    private fun render(q: QuoteReadRecord, parent: LinearLayout) {
        DocumentDetailsRenderer(this).quote(q, parent)
    }
}
