package com.example.fixnear.features.manager.service

import android.app.Dialog
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.data.dto.catalog.AddServicePriceRequest
import com.example.fixnear.data.dto.catalog.UpdateServicePriceRequest
import com.example.fixnear.data.payload.manager.*
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

internal class ShopPriceEditor(environment: ShopEditorEnvironment) : ShopEditor(environment) {
    fun showAddPriceDialog() {
        if (!canSave()) return

        data class ServiceChoice(val shopServiceId: Int, val serviceName: String)

        val dialog = Dialog(activity)
        val container = ui.createDialogContent()

        ui.addTitle(container, "Thêm giá dịch vụ", "Chọn dịch vụ của cửa hàng và thiết lập giá")

        container.addView(
            TextView(activity).apply {
                text = "Dịch vụ"
                textSize = 13f
                setTextColor(brown)
                setTypeface(null, Typeface.BOLD)
            },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(15) },
        )

        val selector =
            TextView(activity).apply {
                text = "Đang tải dịch vụ..."
                textSize = 14f
                setTextColor(cream)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), 0, dp(14), 0)

                background =
                    GradientDrawable().apply {
                        setColor(0xFF302925.toInt())
                        cornerRadius = dp(12).toFloat()
                        setStroke(dp(1), caramel)
                    }

                isClickable = false
                isFocusable = true
                alpha = 0.6f
            }

        container.addView(
            selector,
            LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(8) },
        )

        val price = ui.addInput(container, "Giá dịch vụ", "VNĐ", decimal = true)

        val minPrice = ui.addInput(container, "Giá tối thiểu", "Không bắt buộc", decimal = true)

        val maxPrice = ui.addInput(container, "Giá tối đa", "Không bắt buộc", decimal = true)

        val priceUnit = ui.addInput(container, "Đơn vị tính", "Ví dụ: lần, thiết bị")

        var choices = emptyList<ServiceChoice>()
        var selected: ServiceChoice? = null

        selector.setOnClickListener {
            if (choices.isEmpty()) {
                toast("Không có dịch vụ để chọn.")
                return@setOnClickListener
            }

            val pickDialog = Dialog(activity)
            val pickContent = ui.createDialogContent()

            ui.addTitle(pickContent, "Chọn dịch vụ", "Chọn dịch vụ muốn thiết lập giá")

            choices.forEach { service ->
                val card =
                    TextView(activity).apply {
                        text = service.serviceName
                        textSize = 15f
                        setTextColor(cream)
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(16), dp(14), dp(16), dp(14))

                        background =
                            GradientDrawable().apply {
                                setColor(0xFF302925.toInt())
                                cornerRadius = dp(12).toFloat()
                            }

                        isClickable = true
                        isFocusable = true

                        setOnClickListener {
                            selected = service
                            selector.text = "${service.serviceName}  ▾"
                            pickDialog.dismiss()
                        }
                    }

                pickContent.addView(
                    card,
                    LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) },
                )
            }

            ui.showDialog(pickContent, pickDialog, tall = true)
        }

        ui.addButtons(container, dialog, "Lưu giá") {
            val service = selected

            if (service == null) {
                toast("Vui lòng chọn dịch vụ.")
                return@addButtons
            }

            val amount = price.text.toString().trim().toDoubleOrNull()

            val minText = minPrice.text.toString().trim()
            val maxText = maxPrice.text.toString().trim()

            val min = minText.toDoubleOrNull()
            val max = maxText.toDoubleOrNull()

            if (amount == null || !amount.isFinite() || amount <= 0) {
                price.error = "Giá phải lớn hơn 0"
                return@addButtons
            }

            if (minText.isNotEmpty() && (min == null || !min.isFinite() || min < 0)) {
                minPrice.error = "Giá tối thiểu không hợp lệ"
                return@addButtons
            }

            if (maxText.isNotEmpty() && (max == null || !max.isFinite() || max < 0)) {
                maxPrice.error = "Giá tối đa không hợp lệ"
                return@addButtons
            }

            if (min != null && max != null && min > max) {
                maxPrice.error = "Giá tối đa nhỏ hơn giá tối thiểu"
                return@addButtons
            }

            if (min != null && amount < min) {
                price.error = "Giá nhỏ hơn giá tối thiểu"
                return@addButtons
            }

            if (max != null && amount > max) {
                price.error = "Giá lớn hơn giá tối đa"
                return@addButtons
            }

            saveServicePrice(
                shopServiceId = service.shopServiceId,
                price = amount,
                minPrice = min,
                maxPrice = max,
                priceUnit = priceUnit.text.toString().trim().ifBlank { null },
                dialog = dialog,
            )
        }

        ui.showDialog(container, dialog, tall = true)

        lifecycleScope.launch {
            try {
                val response =
                    RetrofitClient.managerServiceApi.getShopServices(
                        token = bearerToken(),
                        shopId = shopId,
                        managerId = managerId,
                    )

                if (!dialog.isShowing) return@launch

                if (!response.isSuccessful) {
                    selector.text = "Không tải được dịch vụ: HTTP ${response.code()}"
                    return@launch
                }

                choices =
                    extractItems(response.body())
                        .filter { getBoolean(it, "isActive") }
                        .mapNotNull { item ->
                            val id = getInt(item, "shopServiceId")

                            if (id <= 0) {
                                null
                            } else {
                                val name = getString(item, "serviceName").ifBlank { "Dịch vụ #$id" }

                                ServiceChoice(shopServiceId = id, serviceName = name)
                            }
                        }
                        .sortedBy { it.serviceName }

                if (choices.isEmpty()) {
                    selector.text = "Cửa hàng chưa có dịch vụ hoạt động"
                    selector.isClickable = false
                    selector.alpha = 0.6f
                } else {
                    selector.text = "Chọn dịch vụ (${choices.size})  ▾"
                    selector.isClickable = true
                    selector.alpha = 1f
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (dialog.isShowing) {
                    selector.text = "Lỗi tải danh sách dịch vụ"
                }

                toast("Lỗi kết nối: ${e.localizedMessage}")
            }
        }
    }

    // =====================================================
    // POST THÊM DỊCH VỤ
    // =====================================================

    fun showEditPriceDialog(item: JsonObject) {
        val servicePriceId = getInt(item, "servicePriceId")

        if (servicePriceId <= 0) {
            toast("Không tìm thấy mã bảng giá.")
            return
        }

        val serviceName = getString(item, "serviceName").ifBlank { "Dịch vụ" }

        val dialog = Dialog(activity)
        val container = ui.createDialogContent()

        ui.addTitle(container, "Sửa giá dịch vụ", serviceName)

        val price = ui.addInput(container, "Giá dịch vụ", "VNĐ", decimal = true)

        val minPrice = ui.addInput(container, "Giá tối thiểu", "Không bắt buộc", decimal = true)

        val maxPrice = ui.addInput(container, "Giá tối đa", "Không bắt buộc", decimal = true)

        val priceUnit = ui.addInput(container, "Đơn vị tính", "Ví dụ: lần, thiết bị")

        price.setText(getString(item, "price"))
        minPrice.setText(getString(item, "minPrice"))
        maxPrice.setText(getString(item, "maxPrice"))
        priceUnit.setText(getString(item, "priceUnit"))

        ui.addButtons(container, dialog, "Lưu thay đổi") {
            val amount = price.text.toString().trim().toDoubleOrNull()

            val minText = minPrice.text.toString().trim()
            val maxText = maxPrice.text.toString().trim()

            val min = minText.toDoubleOrNull()
            val max = maxText.toDoubleOrNull()

            if (amount == null || !amount.isFinite() || amount <= 0) {
                price.error = "Giá phải lớn hơn 0"
                return@addButtons
            }

            if (minText.isNotEmpty() && (min == null || !min.isFinite() || min < 0)) {
                minPrice.error = "Giá tối thiểu không hợp lệ"
                return@addButtons
            }

            if (maxText.isNotEmpty() && (max == null || !max.isFinite() || max < 0)) {
                maxPrice.error = "Giá tối đa không hợp lệ"
                return@addButtons
            }

            if (min != null && max != null && min > max) {
                maxPrice.error = "Giá tối đa nhỏ hơn giá tối thiểu"
                return@addButtons
            }

            if (min != null && amount < min) {
                price.error = "Giá nhỏ hơn giá tối thiểu"
                return@addButtons
            }

            if (max != null && amount > max) {
                price.error = "Giá lớn hơn giá tối đa"
                return@addButtons
            }

            updateServicePrice(
                servicePriceId = servicePriceId,
                price = amount,
                minPrice = min,
                maxPrice = max,
                priceUnit = priceUnit.text.toString().trim().ifBlank { null },
                dialog = dialog,
            )
        }

        ui.showDialog(container, dialog, tall = true)
    }

    private fun saveServicePrice(
        shopServiceId: Int,
        price: Double,
        minPrice: Double?,
        maxPrice: Double?,
        priceUnit: String?,
        dialog: Dialog,
    ) {
        if (!canSave()) return

        loading = true

        lifecycleScope.launch {
            try {
                val response =
                    RetrofitClient.managerServiceApi.addServicePrice(
                        token = bearerToken(),
                        shopId = shopId,
                        managerId = managerId,
                        request =
                            AddServicePriceRequest(
                                shopServiceId = shopServiceId,
                                price = price,
                                minPrice = minPrice,
                                maxPrice = maxPrice,
                                priceUnit = priceUnit,
                            ),
                    )

                if (response.isSuccessful) {
                    dialog.dismiss()
                    toast("Thêm giá thành công")
                    loadServicePrices()
                } else {
                    toast("Lỗi thêm giá: HTTP ${response.code()}")
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                toast("Lỗi kết nối: ${e.localizedMessage}")
            } finally {
                loading = false
            }
        }
    }

    private fun updateServicePrice(
        servicePriceId: Int,
        price: Double,
        minPrice: Double?,
        maxPrice: Double?,
        priceUnit: String?,
        dialog: Dialog,
    ) {
        if (!canSave() || loading) return

        loading = true

        lifecycleScope.launch {
            try {
                val response =
                    RetrofitClient.managerServiceApi.updateServicePrice(
                        token = bearerToken(),
                        servicePriceId = servicePriceId,
                        shopId = shopId,
                        request =
                            UpdateServicePriceRequest(
                                price = price,
                                minPrice = minPrice,
                                maxPrice = maxPrice,
                                priceUnit = priceUnit,
                            ),
                    )

                if (response.isSuccessful) {
                    dialog.dismiss()
                    toast("Cập nhật giá thành công")
                    loadServicePrices()
                } else {
                    val error = response.errorBody()?.string().orEmpty()

                    android.util.Log.e("SERVICE_PRICE", "HTTP ${response.code()}: $error")

                    toast("Lỗi sửa giá: HTTP ${response.code()}")
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                toast("Lỗi kết nối: ${e.localizedMessage}")
            } finally {
                loading = false
            }
        }
    }
}
