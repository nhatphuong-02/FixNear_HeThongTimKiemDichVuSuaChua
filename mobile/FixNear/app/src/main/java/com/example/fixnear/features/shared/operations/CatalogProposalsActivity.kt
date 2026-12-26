package com.example.fixnear.features.shared.operations

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.LinearLayout
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.catalog.ServiceCategoryItem
import com.example.fixnear.data.dto.operations.*

class CatalogProposalsActivity : FeatureScreen() {
    private val api
        get() = RetrofitClient.operationsApi

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading(
            "Đề xuất danh mục",
            "Bổ sung dịch vụ, hạng mục và linh kiện chưa có trong hệ thống.",
        )
        val id = intent.getIntExtra("id", 0)
        val shop = intent.getIntExtra("SHOP_ID", 0)
        if (intent.getBooleanExtra("form", false)) {
            if (id > 0) request({ api.proposal(id) }) { form(shop, it.proposal) }
            else form(shop, null)
            return
        }
        if (id > 0) {
            action("Tải lại hồ sơ") { recreate() }
            request({ api.proposal(id) }) { d ->
                val p = d.proposal
                cardText(
                    card(),
                    p.name,
                    "${proposalState(p.state)}\n${p.description}\nGiá đề xuất: ${money(p.suggestedPrice)}\n${p.reviewNote.orEmpty()}",
                )
                if (p.state == 2)
                    action("Chỉnh sửa & gửi lại", primary = true) {
                        startActivity(
                            Intent(this, CatalogProposalsActivity::class.java)
                                .putExtra("form", true)
                                .putExtra("id", id)
                                .putExtra("SHOP_ID", p.shopId)
                        )
                    }
                if (p.state in 1..2)
                    action("Hủy đề xuất") {
                        com.example.fixnear.core.ui.CreamDialogs.builder(this)
                            .setTitle("Hủy đề xuất này?")
                            .setNegativeButton("Giữ lại", null)
                            .setPositiveButton("Hủy đề xuất") { _, _ ->
                                command({ api.cancelProposal(id) }) { recreate() }
                            }
                            .show()
                    }
                section("Lịch sử")
                d.events.forEach { e ->
                    cardText(
                        card(),
                        com.example.fixnear.features.shared.warranty.time(e.createdAt),
                        e.note,
                    )
                }
            }
            return
        }
        if (shop > 0)
            action("Tạo đề xuất mới", primary = true) {
                startActivity(
                    Intent(this, CatalogProposalsActivity::class.java)
                        .putExtra("form", true)
                        .putExtra("SHOP_ID", shop)
                )
            }
        var page = 1
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun load(next: Int) {
            request({ api.proposals(next, shop.takeIf { it > 0 }) }) { r ->
                if (next == 1) rows.removeAllViews()
                page = next
                state.text = "${r.total} đề xuất"
                r.items.forEach { p ->
                    val panel = card(rows)
                    cardText(
                        panel,
                        p.name,
                        "${proposalState(p.state)}\n${p.reviewNote ?: p.description}",
                    )
                    action("Xem đề xuất", panel) {
                        startActivity(
                            Intent(this, CatalogProposalsActivity::class.java).putExtra("id", p.id)
                        )
                    }
                }
            }
        }
        action("Tải lại") { load(1) }
        content.addView(rows)
        action("Trang tiếp theo") { load(page + 1) }
        refreshOnReturn = { load(1) }
        load(1)
    }

    private fun form(shop: Int, old: CatalogProposal?) {
        val kind =
            selector("Loại đề xuất", listOf("Dịch vụ", "Hạng mục sửa chữa", "Linh kiện")).apply {
                setSelection((old?.kind ?: 1) - 1)
                isEnabled = old == null
            }
        var categories = emptyList<ServiceCategoryItem>()
        val category = selector("Nhóm dịch vụ (chỉ dùng cho dịch vụ)", listOf("Chọn nhóm dịch vụ"))
        loadOptions({ RetrofitClient.customerCatalogApi.getCategories() }) { r ->
            categories = r
            category.adapter =
                android.widget.ArrayAdapter(
                    this,
                    com.example.fixnear.R.layout.item_role_location,
                    listOf("Chọn nhóm dịch vụ") + r.map { it.categoryName },
                )
            category.setSelection(
                (r.indexOfFirst { it.serviceCategoryId == old?.categoryId } + 1).coerceAtLeast(0)
            )
        }
        val name = field("Tên đề xuất (tối đa 200 ký tự)").apply { setText(old?.name) }
        val unit = field("Đơn vị tính (tối đa 50 ký tự)").apply { setText(old?.unit) }
        val description =
            field("Mô tả (tối đa 1.000 ký tự)", multiline = true).apply {
                setText(old?.description)
            }
        val price =
            field(
                    "Giá đề xuất (VNĐ)",
                    input = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL,
                )
                .apply { setText(old?.suggestedPrice?.toString() ?: "0") }
        action("Gửi đề xuất", primary = true) {
            val selectedKind = kind.selectedItemPosition + 1
            val cat = categories.getOrNull(category.selectedItemPosition - 1)?.serviceCategoryId
            val amount = price.text.toString().toBigDecimalOrNull()
            val title = name.text.toString().trim()
            val body = description.text.toString().trim()
            if (
                title.length !in 1..200 ||
                    body.length !in 1..1000 ||
                    amount == null ||
                    amount.signum() < 0 ||
                    amount.scale() > 2 ||
                    amount > java.math.BigDecimal("9999999999999999.99") ||
                    unit.text.length > 50 ||
                    (selectedKind == 1 && cat == null) ||
                    (selectedKind > 1 && unit.text.isBlank())
            ) {
                message("Kiểm tra tên, mô tả, giá, đơn vị và nhóm dịch vụ.")
                return@action
            }
            val input =
                ProposalInput(
                    selectedKind,
                    if (selectedKind == 1) cat else null,
                    title,
                    null,
                    unit.text.toString().trim(),
                    body,
                    amount,
                )
            request({ if (old == null) api.propose(shop, input) else api.revise(old.id, input) }) {
                message("Đã gửi đề xuất.")
                finish()
            }
        }
    }
}

private fun proposalState(state: Int) =
    listOf("Không xác định", "Chờ duyệt", "Cần bổ sung", "Đã phê duyệt", "Từ chối", "Đã hủy")
        .getOrElse(state) { "Không xác định" }
