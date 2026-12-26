package com.example.fixnear.features.shared.operations

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.core.ui.SectionTabs

/** Hai tab độc lập như Dịch vụ & Bảng giá; danh mục bổ sung nằm trong popup Thêm. */
class ShopCatalogActivity : FeatureScreen() {
    private var shop = 0
    private var page = 1
    private lateinit var tabs: SectionTabs
    private lateinit var rows: LinearLayout
    private lateinit var add: com.google.android.material.button.MaterialButton
    private lateinit var more: com.google.android.material.button.MaterialButton
    private lateinit var query: android.widget.EditText
    private var appliedKey = ""
    private var generation = 0
    private val kind
        get() = if (tabs.selected == 0) "repair-items" else "repair-parts"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shop = intent.getIntExtra("SHOP_ID", 0)
        heading(
            "Hạng mục & linh kiện",
            "Quản lý danh mục, giá và trạng thái kinh doanh tại cửa hàng.",
        )
        tabs =
            SectionTabs(this, listOf("Hạng mục", "Linh kiện")) {
                add.text = if (it == 0) "Thêm hạng mục" else "Thêm linh kiện"
                rows.removeAllViews()
                load(1)
            }
        query = field("Tìm theo tên")
        val toolbar = LinearLayout(this)
        action("Tìm kiếm", toolbar) { load(1) }.layoutParams =
            LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) }
        add =
            action("Thêm hạng mục", toolbar, true) { editor(null) }
                .apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        content.addView(toolbar, spaced())
        rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(rows)
        more = action("Xem thêm") { load(page + 1) }.apply { visibility = View.GONE }
        refreshOnReturn = { load(1) }
        load(1)
    }

    private fun editor(row: com.example.fixnear.data.dto.operations.ShopCatalogRow?) {
        if (shop > 0) showShopCatalogDialog(this, shop, kind, row) { load(1) }
    }

    private fun load(requested: Int) {
        if (shop <= 0) {
            state.text = "Vui lòng chọn cửa hàng trước."
            return
        }
        val filter = query.text.toString().trim().takeIf { it.isNotEmpty() }
        if ((filter?.length ?: 0) > 100) {
            query.error = "Tối đa 100 ký tự"
            return
        }
        val currentGeneration = ++generation
        val requestedKind = kind
        val key = requestedKind + "|" + filter
        val next = if (key == appliedKey) requested else 1
        loadOptions({
            RetrofitClient.shopCatalogApi.configured(shop, requestedKind, next, filter)
        }) { result ->
            // Bỏ response cũ khi người dùng chuyển tab trong lúc đang tải.
            if (requestedKind != kind || currentGeneration != generation) return@loadOptions
            if (next == 1) rows.removeAllViews()
            page = next
            appliedKey = key
            state.text =
                if (tabs.selected == 0) "Hạng mục sửa chữa · " + result.total + " mục"
                else "Linh kiện · " + result.total + " mục"
            more.visibility =
                if (result.data.isNotEmpty() && page < result.totalPages) View.VISIBLE
                else View.GONE
            if (result.data.isEmpty() && next == 1)
                cardText(
                    card(rows),
                    "Chưa có dữ liệu",
                    "Thêm danh mục để cấu hình bảng giá của cửa hàng.",
                )
            result.data.forEach { row ->
                val panel = card(rows)
                cardText(panel, row.name, row.description.orEmpty())
                panel.addView(
                    label(
                        money(row.price) + row.unit?.let { " / " + it }.orEmpty(),
                        22f,
                        true,
                        false,
                    ),
                    spaced(),
                )
                panel.addView(
                    label(if (row.isActive) "Đang kinh doanh" else "Tạm ngừng", 12f, light = false),
                    spaced(),
                )
                action("Điều chỉnh giá", panel) { editor(row) }
            }
        }
    }
}
