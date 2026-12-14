package com.example.fixnear.features.partner.shop

import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.AddressFields
import com.example.fixnear.core.ui.FeatureScreen
import com.google.gson.JsonObject

/** Form toàn màn hình; giữ dữ liệu khi lỗi mạng, chỉ đóng sau khi server xác nhận lưu. */
class PartnerShopFormActivity : FeatureScreen() {
    private val shopId by lazy { intent.getIntExtra("SHOP_ID", 0) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading(
            if (shopId > 0) "Cập nhật hồ sơ cửa hàng" else "Đăng ký cửa hàng",
            "Thông tin rõ ràng giúp khách hàng tìm và liên hệ với cửa hàng.",
        )
        if (shopId > 0) {
            action("Tải lại hồ sơ") { load() }
            load()
        } else form(null)
    }

    private fun load() = request({ RetrofitClient.partnerApi.application(shopId) }) { form(it) }

    private fun form(initial: JsonObject?) {
        while (content.childCount > 2) content.removeViewAt(2)
        fun value(key: String) = initial?.get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty()
        section("Thông tin cửa hàng")
        val name = field("Tên cửa hàng").apply { setText(value("shopName")) }
        val phone =
            field("Số điện thoại cửa hàng", input = InputType.TYPE_CLASS_PHONE).apply {
                setText(value("phone"))
            }
        val email =
            field(
                    "Email (không bắt buộc)",
                    input = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                )
                .apply { setText(value("email")) }
        val tax = field("Mã số thuế (không bắt buộc)").apply { setText(value("taxCode")) }
        section("Địa chỉ & người liên hệ")
        val address =
            AddressFields(
                this,
                initialProvince = value("provinceId").toIntOrNull() ?: 0,
                initialWard = value("wardId").toIntOrNull() ?: 0,
            )
        address.line.setText(value("addressLine"))
        val contact = field("Tên người liên hệ").apply { setText(value("recipientName")) }
        val contactPhone =
            field("Số điện thoại liên hệ", input = InputType.TYPE_CLASS_PHONE).apply {
                setText(value("recipientPhone"))
            }
        section("Giới thiệu")
        val description =
            field("Giới thiệu cửa hàng (không bắt buộc)", multiline = true).apply {
                setText(value("description"))
            }
        action(if (shopId > 0) "Lưu hồ sơ" else "Đăng ký cửa hàng", primary = true) {
            val fields = listOf(name, phone, contact, contactPhone, address.line)
            val empty = fields.firstOrNull { it.text.isBlank() }
            if (empty != null) {
                empty.error = "Vui lòng nhập thông tin"
                empty.requestFocus()
                return@action
            }
            if (
                listOf(phone, contactPhone).any {
                    !it.text.toString().trim().matches(Regex("\\+?[0-9]{9,15}"))
                }
            ) {
                message("Kiểm tra lại số điện thoại cửa hàng và liên hệ.")
                return@action
            }
            if (
                email.text.isNotBlank() &&
                    !Patterns.EMAIL_ADDRESS.matcher(email.text.toString().trim()).matches()
            ) {
                email.error = "Email chưa hợp lệ"
                return@action
            }
            if (address.provinceId <= 0 || address.wardId <= 0) {
                message("Chọn tỉnh/thành phố và phường/xã.")
                return@action
            }
            val body =
                JsonObject().apply {
                    listOf(
                            "shopName" to name,
                            "phone" to phone,
                            "email" to email,
                            "taxCode" to tax,
                            "addressLine" to address.line,
                            "recipientName" to contact,
                            "recipientPhone" to contactPhone,
                            "description" to description,
                        )
                        .forEach { (key, input) ->
                            input.text
                                .toString()
                                .trim()
                                .takeIf { it.isNotBlank() }
                                ?.let { addProperty(key, it) }
                        }
                    addProperty("provinceId", address.provinceId)
                    addProperty("wardId", address.wardId)
                }
            request({
                if (shopId > 0) RetrofitClient.partnerApi.editApplication(shopId, body)
                else RetrofitClient.partnerApi.create(body)
            }) {
                android.widget.Toast.makeText(
                        this,
                        "Đã lưu hồ sơ cửa hàng.",
                        android.widget.Toast.LENGTH_SHORT,
                    )
                    .show()
                setResult(RESULT_OK)
                finish()
            }
        }
    }
}
