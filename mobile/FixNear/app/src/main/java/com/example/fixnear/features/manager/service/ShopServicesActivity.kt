package com.example.fixnear.features.manager.service

import android.os.Bundle
import android.widget.LinearLayout
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.core.ui.SectionTabs
import com.example.fixnear.data.payload.manager.*

/**
 * Chung khung tab, bộ lọc và thẻ với Hạng mục & Linh kiện; giữ các API/editor nghiệp vụ hiện có.
 */
class ShopServicesActivity : FeatureScreen() {
    private var shop = 0
    private var manager = 0
    private var shopName = "Cửa hàng đã chọn"
    private lateinit var tabs: SectionTabs
    private lateinit var rows: LinearLayout
    private lateinit var query: android.widget.EditText
    private lateinit var add: com.google.android.material.button.MaterialButton
    private var generation = 0
    private val token
        get() = SessionManager(this).getToken().orEmpty().removePrefix("Bearer ")

    private val environment by lazy {
        ShopEditorEnvironment(this, { shop }, { manager }, { token }, { load() }, { load() })
    }
    private val serviceEditor by lazy { ShopServiceEditor(environment) }
    private val priceEditor by lazy { ShopPriceEditor(environment) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shop = intent.getIntExtra("SHOP_ID", 0)
        heading("Dịch vụ & bảng giá", "Quản lý dịch vụ và bảng giá tại cửa hàng đã chọn.")
        tabs =
            SectionTabs(this, listOf("Dịch vụ", "Bảng giá")) {
                add.text = if (it == 0) "Thêm dịch vụ" else "Thêm bảng giá"
                rows.removeAllViews()
                load()
            }
        query = field("Tìm theo tên")
        val toolbar = LinearLayout(this)
        action("Tìm kiếm", toolbar) { load() }.layoutParams =
            LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) }
        add =
            action("Thêm dịch vụ", toolbar, true) {
                    if (manager <= 0) {
                        message("Chưa tải xong thông tin cửa hàng.")
                        return@action
                    }
                    if (tabs.selected == 0) serviceEditor.showAddServiceDialog()
                    else priceEditor.showAddPriceDialog()
                }
                .apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(toolbar, spaced())
        content.addView(rows)
        refreshOnReturn = { load() }
        if (shop <= 0) {
            state.text = "Vui lòng chọn cửa hàng trước."
            return
        }
        loadOptions({ RetrofitClient.managerServiceApi.getShopProfile("Bearer " + token, shop) }) {
            response ->
            val data =
                response
                    .takeIf { it.isJsonObject }
                    ?.asJsonObject
                    ?.get("data")
                    ?.takeIf { it.isJsonObject }
                    ?.asJsonObject
            shopName =
                data?.let { getString(it, "shopName") }?.takeIf { it.isNotBlank() } ?: shopName
            manager = data?.let { getInt(it, "managerId") } ?: 0
            if (manager > 0) load() else state.text = "Chưa tải được cấu hình cửa hàng."
        }
    }

    private fun load() {
        if (shop <= 0 || manager <= 0) return
        val index = tabs.selected
        val stamp = ++generation
        val keyword = query.text.toString().trim()
        loadOptions({
            if (index == 0)
                RetrofitClient.managerServiceApi.getShopServices("Bearer " + token, shop, manager)
            else
                RetrofitClient.managerServiceApi.getServicePrices(
                    "Bearer " + token,
                    manager,
                    shop,
                    false,
                )
        }) { response ->
            if (generation != stamp) return@loadOptions
            val items =
                extractItems(response).filter {
                    getString(it, "serviceName").contains(keyword, true)
                }
            rows.removeAllViews()
            state.text =
                shopName +
                    " · " +
                    (if (index == 0) "Dịch vụ" else "Bảng giá") +
                    " · " +
                    items.size +
                    " mục"
            if (items.isEmpty())
                cardText(
                    card(rows),
                    "Chưa có dữ liệu phù hợp",
                    "Thêm dịch vụ và bảng giá để khách hàng có thể đặt sửa chữa.",
                )
            items.forEach { item ->
                val panel = card(rows)
                cardText(
                    panel,
                    getString(item, "serviceName").ifBlank { "Dịch vụ sửa chữa" },
                    if (index == 0) getString(item, "description") else getString(item, "priceUnit"),
                )
                if (index == 0) {
                    panel.addView(
                        label(
                            if (getBoolean(item, "isActive")) "Đang hoạt động" else "Tạm ngừng",
                            13f,
                            light = false,
                        ),
                        spaced(),
                    )
                    action("Điều chỉnh dịch vụ", panel) {
                        serviceEditor.showEditServiceDialog(item)
                    }
                } else {
                    panel.addView(
                        label(formatMoney(getString(item, "price")) + " đ", 22f, true, false),
                        spaced(),
                    )
                    val range =
                        listOf("minPrice" to "Tối thiểu", "maxPrice" to "Tối đa")
                            .mapNotNull { (key, name) ->
                                getString(item, key)
                                    .takeIf { it.isNotBlank() }
                                    ?.let { name + ": " + formatMoney(it) + " đ" }
                            }
                            .joinToString(" · ")
                    if (range.isNotBlank())
                        panel.addView(label(range, 12f, light = false), spaced())
                    action("Điều chỉnh giá", panel) { priceEditor.showEditPriceDialog(item) }
                }
            }
        }
    }
}
