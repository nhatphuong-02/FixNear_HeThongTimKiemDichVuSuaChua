package com.example.fixnear.features.manager.service

import android.app.Dialog
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.data.dto.catalog.AddShopServiceRequest
import com.example.fixnear.data.dto.catalog.UpdateShopServiceRequest
import com.example.fixnear.data.payload.manager.*
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

internal class ShopServiceEditor(environment: ShopEditorEnvironment) : ShopEditor(environment) {
    fun showAddServiceDialog() {

        if (shopId <= 0 || managerId <= 0 || token.isBlank()) {
            toast("Chưa tải xong thông tin cửa hàng.")
            return
        }

        data class ServiceChoice(
            val serviceId: Int,
            val serviceName: String,
            val categoryName: String,
            val reactivation: Boolean,
        )

        val dialog = Dialog(activity)
        val container = ui.createDialogContent()

        ui.addTitle(container, "Thêm dịch vụ", "Chọn dịch vụ có sẵn từ danh mục hệ thống")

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
                text = "Đang tải danh mục..."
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

        val description = ui.addInput(container, "Mô tả", "Không bắt buộc")

        var choices = emptyList<ServiceChoice>()
        var selected: ServiceChoice? = null

        ui.addButtons(container, dialog, "Lưu dịch vụ") {
            val service = selected

            if (service == null) {
                toast("Vui lòng chọn một dịch vụ.")
                return@addButtons
            }

            val note = description.text.toString().trim()

            // Backend tự xử lý:
            // - Chưa có: INSERT ShopService
            // - Đã tạm ngừng: kích hoạt lại bản ghi cũ
            saveShopService(
                serviceId = service.serviceId,
                description = note.ifBlank { null },
                dialog = dialog,
            )
        }

        // Mở danh sách khi chạm vào ô chọn
        selector.setOnClickListener {
            if (choices.isEmpty()) {
                toast("Không có dịch vụ khả dụng.")
                return@setOnClickListener
            }

            val pickDialog = Dialog(activity)
            val pickContent = ui.createDialogContent()

            ui.addTitle(pickContent, "Chọn dịch vụ", "Chọn dịch vụ muốn cung cấp tại cửa hàng")

            choices.forEach { service ->
                val card =
                    LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL

                        setPadding(dp(15), dp(13), dp(15), dp(13))

                        background =
                            GradientDrawable().apply {
                                setColor(0xFF302925.toInt())
                                cornerRadius = dp(12).toFloat()
                            }

                        isClickable = true
                        isFocusable = true
                    }

                card.addView(
                    TextView(activity).apply {
                        text = service.serviceName
                        textSize = 15f
                        setTextColor(cream)
                        setTypeface(null, Typeface.BOLD)
                    }
                )

                val subtitle = buildString {
                    append(service.categoryName)

                    if (service.reactivation) {
                        if (isNotBlank()) append(" • ")
                        append("Kích hoạt lại")
                    }
                }

                if (subtitle.isNotBlank()) {
                    card.addView(
                        TextView(activity).apply {
                            text = subtitle
                            textSize = 12f
                            setTextColor(caramel)
                        },
                        LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) },
                    )
                }

                card.setOnClickListener {
                    selected = service

                    selector.text = "${service.serviceName}  ▾"

                    pickDialog.dismiss()
                }

                pickContent.addView(
                    card,
                    LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) },
                )
            }

            ui.showDialog(pickContent, pickDialog, tall = true)
        }

        ui.showDialog(container, dialog)

        // GET danh mục và dịch vụ hiện có của Shop
        lifecycleScope.launch {
            try {
                val catalogResponse =
                    RetrofitClient.managerServiceApi.getSystemServices(token = bearerToken())

                if (!catalogResponse.isSuccessful) {
                    selector.text = "Không tải được danh mục: HTTP ${catalogResponse.code()}"
                    return@launch
                }

                val shopResponse =
                    RetrofitClient.managerServiceApi.getShopServices(
                        token = bearerToken(),
                        shopId = shopId,
                        managerId = managerId,
                    )

                if (!shopResponse.isSuccessful) {
                    selector.text = "Không tải được dịch vụ Shop: HTTP ${shopResponse.code()}"
                    return@launch
                }

                val catalog = extractItems(catalogResponse.body())

                val existing = extractItems(shopResponse.body())

                // Lấy trạng thái của tất cả dịch vụ Shop.
                val activeIds =
                    existing
                        .filter { getBoolean(it, "isActive") }
                        .map { getInt(it, "serviceId") }
                        .toSet()

                val inactiveIds =
                    existing
                        .filter { !getBoolean(it, "isActive") }
                        .map { getInt(it, "serviceId") }
                        .toSet()

                // Ẩn dịch vụ đang hoạt động.
                // Cho phép chọn dịch vụ tạm ngừng để kích hoạt lại.
                choices =
                    catalog
                        .mapNotNull { item ->
                            val id = getInt(item, "serviceId")
                            val name = getString(item, "serviceName")
                            val category = getString(item, "categoryName")

                            if (id <= 0 || name.isBlank() || id in activeIds) {
                                null
                            } else {
                                ServiceChoice(
                                    serviceId = id,
                                    serviceName = name,
                                    categoryName = category,
                                    reactivation = id in inactiveIds,
                                )
                            }
                        }
                        .sortedWith(
                            compareBy<ServiceChoice> { it.categoryName }.thenBy { it.serviceName }
                        )

                if (!dialog.isShowing) return@launch

                if (choices.isEmpty()) {
                    selector.text = "Không còn dịch vụ để thêm"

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
                    selector.text = "Lỗi tải danh mục dịch vụ"
                }

                toast("Lỗi kết nối: ${e.localizedMessage}")
            }
        }
    }

    fun showEditServiceDialog(item: JsonObject) {
        val shopServiceId = getInt(item, "shopServiceId")

        if (shopServiceId <= 0) {
            toast("Không tìm thấy mã dịch vụ cửa hàng.")
            return
        }

        val serviceName = getString(item, "serviceName").ifBlank { "Dịch vụ #$shopServiceId" }

        val dialog = Dialog(activity)
        val container = ui.createDialogContent()

        ui.addTitle(container, "Sửa dịch vụ", serviceName)

        val description = ui.addInput(container, "Mô tả dịch vụ", "Nhập mô tả dịch vụ")

        description.setSingleLine(false)
        description.minLines = 3
        description.gravity = Gravity.TOP or Gravity.START

        description.setText(getString(item, "description"))

        (description.layoutParams as? LinearLayout.LayoutParams)?.let {
            it.height = dp(110)
            description.layoutParams = it
        }

        ui.addButtons(container, dialog, "Lưu thay đổi") {
            val newDescription = description.text.toString().trim()

            updateShopService(
                shopServiceId = shopServiceId,
                description = newDescription,
                dialog = dialog,
            )
        }

        ui.showDialog(container, dialog)
    }

    private fun saveShopService(serviceId: Int, description: String?, dialog: Dialog) {
        if (!canSave()) return

        loading = true

        lifecycleScope.launch {
            try {
                val response =
                    RetrofitClient.managerServiceApi.addShopService(
                        token = bearerToken(),
                        shopId = shopId,
                        managerId = managerId,
                        request =
                            AddShopServiceRequest(serviceId = serviceId, description = description),
                    )

                if (response.isSuccessful) {
                    dialog.dismiss()
                    toast("Thêm dịch vụ thành công")
                    loadShopServices()
                } else {
                    toast("Lỗi thêm dịch vụ: HTTP ${response.code()}")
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

    // =====================================================
    // POST THÊM GIÁ
    // =====================================================

    private fun updateShopService(shopServiceId: Int, description: String, dialog: Dialog) {
        if (!canSave() || loading) return

        loading = true

        lifecycleScope.launch {
            try {

                val response =
                    RetrofitClient.managerServiceApi.updateShopService(
                        token = bearerToken(),
                        shopId = shopId,
                        shopServiceId = shopServiceId,
                        request = UpdateShopServiceRequest(description = description),
                    )

                if (response.isSuccessful) {
                    dialog.dismiss()
                    toast("Cập nhật dịch vụ thành công")
                    loadShopServices()
                } else {
                    val error = response.errorBody()?.string().orEmpty()

                    android.util.Log.e("SHOP_SERVICE", "HTTP ${response.code()}: $error")

                    toast("Lỗi sửa dịch vụ: HTTP ${response.code()}")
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

    // =====================================================
    // THÊM GIÁ
    // =====================================================

}
