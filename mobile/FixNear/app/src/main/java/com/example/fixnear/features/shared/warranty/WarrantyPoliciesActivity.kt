package com.example.fixnear.features.shared.warranty

import android.os.Bundle
import android.text.InputType
import android.widget.*
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.CreamDialogs
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.core.ui.SectionTabs
import com.example.fixnear.data.dto.warranty.WarrantyPolicy
import com.example.fixnear.data.dto.warranty.WarrantyPolicyInput

/** Cấu hình theo đúng danh mục của cửa hàng; tách khỏi tra cứu phiếu của khách hàng. */
class WarrantyPoliciesActivity : FeatureScreen() {
    private var shop = 0
    private lateinit var tabs: SectionTabs
    private lateinit var rows: LinearLayout
    private var generation = 0
    private val api
        get() = RetrofitClient.warrantyApi

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shop = intent.getIntExtra("SHOP_ID", 0)
        heading("Cấu hình bảo hành", "Thiết lập thời hạn và điều khoản cho cửa hàng đã chọn.")
        tabs = SectionTabs(this, listOf("Dịch vụ", "Hạng mục", "Linh kiện")) { load() }
        rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(rows)
        refreshOnReturn = { load() }
        load()
    }

    private fun load() {
        if (shop <= 0) {
            state.text = "Vui lòng chọn cửa hàng trong mục Vận hành."
            return
        }
        val kind = tabs.selected + 1
        val stamp = ++generation
        loadOptions({
            val first = api.policies(shop, kind, 1)
            if (!first.isSuccessful) return@loadOptions first
            val body = first.body() ?: return@loadOptions first
            val all = body.items.toMutableList()
            var page = 2
            while (all.size < body.total) {
                val next = api.policies(shop, kind, page++)
                if (!next.isSuccessful) return@loadOptions next
                val items = next.body()?.items.orEmpty()
                if (items.isEmpty()) break
                all.addAll(items)
            }
            retrofit2.Response.success(body.copy(items = all))
        }) { result ->
            if (generation != stamp) return@loadOptions
            rows.removeAllViews()
            state.text =
                (intent.getStringExtra("SHOP_NAME") ?: "Cửa hàng đã chọn") +
                    " · " +
                    result.total +
                    " mục"
            if (result.items.isEmpty())
                cardText(
                    card(rows),
                    "Chưa có danh mục",
                    "Thêm dịch vụ, hạng mục hoặc linh kiện vào cửa hàng trước khi cấu hình bảo hành.",
                )
            result.items.forEach { policy ->
                val panel = card(rows)
                cardText(
                    panel,
                    policy.name,
                    if (policy.warrantyDays > 0) "Bảo hành " + policy.warrantyDays + " ngày"
                    else "Chưa áp dụng bảo hành",
                )
                if (!policy.warrantyTerms.isNullOrBlank())
                    panel.addView(label(policy.warrantyTerms, 14f, light = false), spaced())
                action(
                        if (policy.isActive) "Cấu hình bảo hành" else "Danh mục đang tạm ngừng",
                        panel,
                    ) {
                        edit(kind, policy)
                    }
                    .isEnabled = policy.isActive
            }
        }
    }

    private fun edit(kind: Int, policy: WarrantyPolicy) {
        val builder = CreamDialogs.builder(this)
        val box =
            LinearLayout(builder.context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(8), dp(20), dp(12))
            }
        box.addView(TextView(builder.context).apply { text = "Thời hạn bảo hành (ngày)" })
        val days =
            EditText(builder.context).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                setText(policy.warrantyDays.toString())
            }
        box.addView(days)
        box.addView(TextView(builder.context).apply { text = "Điều khoản bảo hành" })
        val terms =
            EditText(builder.context).apply {
                minLines = 3
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                setText(policy.warrantyTerms.orEmpty())
            }
        box.addView(terms)
        val dialog =
            builder
                .setTitle(policy.name)
                .setMessage("Đặt 0 ngày để không áp dụng bảo hành.")
                .setView(box)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Lưu cấu hình", null)
                .create()
        dialog.setOnShowListener {
            dialog.getButton(-1).setOnClickListener {
                val value = days.text.toString().toIntOrNull()
                val text = terms.text.toString().trim()
                if (value == null || value !in 0..3650) {
                    days.error = "Từ 0 đến 3.650 ngày"
                    return@setOnClickListener
                }
                if (text.length > 2000 || value > 0 && text.isBlank()) {
                    terms.error = "Nhập điều khoản, tối đa 2.000 ký tự"
                    return@setOnClickListener
                }
                request({
                    api.policy(
                        shop,
                        kind,
                        policy.catalogId,
                        WarrantyPolicyInput(value, text.takeIf { value > 0 }),
                    )
                }) {
                    dialog.dismiss()
                    message("Đã lưu cấu hình bảo hành.")
                    load()
                }
            }
        }
        dialog.show()
    }
}
