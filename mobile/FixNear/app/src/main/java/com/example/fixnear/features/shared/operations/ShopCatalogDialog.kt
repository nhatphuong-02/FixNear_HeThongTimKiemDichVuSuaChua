package com.example.fixnear.features.shared.operations

import android.text.InputType
import android.view.View
import android.widget.*
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.R
import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.network.apiRequest
import com.example.fixnear.core.ui.CreamDialogs
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.operations.*
import kotlinx.coroutines.launch

/** Chọn tên danh mục và nhập giá; ID chỉ dùng trong request, không đưa cho người dùng. */
internal fun showShopCatalogDialog(
    screen: FeatureScreen,
    shop: Int,
    kind: String,
    existing: ShopCatalogRow?,
    saved: () -> Unit,
) {
    val api = RetrofitClient.shopCatalogApi
    val builder = CreamDialogs.builder(screen)
    val ctx = builder.context
    val box =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(screen.dp(20), screen.dp(8), screen.dp(20), screen.dp(12))
        }
    val spinner = Spinner(ctx)
    val status = TextView(ctx).apply { text = existing?.name ?: "Đang tải danh mục…" }
    val amount =
        EditText(ctx).apply {
            hint = "Giá áp dụng (VNĐ)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            isSingleLine = true
            setText(existing?.price?.toPlainString().orEmpty())
        }
    val active =
        CheckBox(ctx).apply {
            text = "Đang kinh doanh"
            isChecked = existing?.isActive ?: true
            visibility = if (existing == null) View.GONE else View.VISIBLE
        }
    box.addView(status)
    if (existing == null) box.addView(spinner, screen.spaced())
    box.addView(TextView(ctx).apply { text = "Giá áp dụng (VNĐ)" }, screen.spaced())
    box.addView(amount, screen.spaced())
    box.addView(active)
    var catalog = emptyList<ShopCatalogRow>()
    val name = if (kind == "repair-items") "hạng mục" else "linh kiện"
    val dialog =
        builder
            .setTitle((if (existing == null) "Thêm " else "Cập nhật ") + name)
            .setView(box)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu", null)
            .create()
    dialog.setOnShowListener {
        dialog.getButton(-1).isEnabled = existing != null
        dialog.getButton(-1).setOnClickListener {
            val price = amount.text.toString().toBigDecimalOrNull()
            if (
                price == null ||
                    price.signum() < 0 ||
                    price.scale() > 2 ||
                    price > java.math.BigDecimal("9999999999999999.99")
            ) {
                amount.error = "Nhập giá không âm, tối đa 2 chữ số thập phân"
                return@setOnClickListener
            }
            val choice = catalog.getOrNull(spinner.selectedItemPosition)
            if (existing == null && choice == null) return@setOnClickListener
            screen.request({
                if (existing != null)
                    api.update(
                        shop,
                        kind,
                        existing.rowId,
                        UpdateShopCatalog(price, active.isChecked),
                    )
                else
                    api.add(
                        shop,
                        kind,
                        AddShopCatalog(
                            price,
                            repairItemId = choice!!.catalogId.takeIf { kind == "repair-items" },
                            repairPartId = choice.catalogId.takeIf { kind == "repair-parts" },
                        ),
                    )
            }) {
                dialog.dismiss()
                screen.message("Đã lưu bảng giá.")
                saved()
            }
        }
    }
    dialog.show()
    if (existing != null) return
    val job =
        screen.lifecycleScope.launch {
            when (
                val response = apiRequest {
                    val first = api.catalog(shop, kind, 1, null)
                    if (!first.isSuccessful) return@apiRequest first
                    val body = first.body() ?: return@apiRequest first
                    val all = body.data.toMutableList()
                    for (page in 2..body.totalPages) {
                        val next = api.catalog(shop, kind, page, null)
                        if (!next.isSuccessful) return@apiRequest next
                        all.addAll(next.body()?.data.orEmpty())
                    }
                    retrofit2.Response.success(body.copy(data = all))
                }
            ) {
                is ApiResult.Success -> {
                    catalog = response.data.data
                    status.text =
                        if (catalog.isEmpty()) "Không còn danh mục khả dụng để thêm."
                        else "Chọn " + name
                    spinner.adapter =
                        ArrayAdapter(
                            ctx,
                            android.R.layout.simple_spinner_dropdown_item,
                            catalog.map { it.name },
                        )
                    dialog.getButton(-1).isEnabled = catalog.isNotEmpty()
                }
                is ApiResult.Failure -> status.text = response.message
            }
        }
    dialog.setOnDismissListener { job.cancel() }
}
