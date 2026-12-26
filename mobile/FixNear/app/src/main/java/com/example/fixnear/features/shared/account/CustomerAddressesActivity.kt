package com.example.fixnear.features.shared.account

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.*
import com.example.fixnear.data.dto.customer.address.CustomerAddressRequest

class CustomerAddressesActivity : FeatureScreen() {
    private fun token() =
        "Bearer " + SessionManager(this).getToken().orEmpty().removePrefix("Bearer ")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading("Địa chỉ của bạn", "Quản lý nơi nhận dịch vụ và thông tin người liên hệ.")
        if (intent.getBooleanExtra("edit", false)) form() else list()
    }

    override fun onResume() {
        super.onResume()
        if (!intent.getBooleanExtra("edit", false)) list()
    }

    private fun list() {
        while (content.childCount > 2) content.removeViewAt(2)
        action("Thêm địa chỉ mới", primary = true) {
            startActivity(
                Intent(this, CustomerAddressesActivity::class.java).putExtra("edit", true)
            )
        }
        action("Tải lại") { list() }
        request({ RetrofitClient.customerAddressApi.getAddresses(token()) }) { rows ->
            if (rows.isEmpty())
                state.text = "Chưa có địa chỉ. Thêm một địa chỉ để đặt dịch vụ tại nhà."
            rows.forEach { a ->
                val panel = card()
                cardText(
                    panel,
                    if (a.isDefault) "Địa chỉ mặc định"
                    else a.recipientName ?: "Địa chỉ nhận dịch vụ",
                    "${a.addressLine}, ${a.wardName}, ${a.provinceName}\n${a.recipientName.orEmpty()} · ${a.recipientPhone.orEmpty()}",
                )
                action("Chỉnh sửa", panel) {
                    startActivity(
                        Intent(this, CustomerAddressesActivity::class.java)
                            .putExtra("edit", true)
                            .putExtra("id", a.addressId)
                            .putExtra("province", a.provinceId)
                            .putExtra("ward", a.wardId)
                            .putExtra("line", a.addressLine)
                            .putExtra("name", a.recipientName)
                            .putExtra("phone", a.recipientPhone)
                    )
                }
                if (!a.isDefault)
                    action("Đặt làm mặc định", panel) {
                        request({
                            RetrofitClient.customerAddressApi.setDefaultAddress(
                                token(),
                                a.addressId,
                            )
                        }) {
                            it.close()
                            list()
                        }
                    }
            }
        }
    }

    private fun form() {
        val address =
            AddressFields(
                this,
                initialProvince = intent.getIntExtra("province", 0),
                initialWard = intent.getIntExtra("ward", 0),
            )
        address.line.setText(intent.getStringExtra("line"))
        val name =
            field("Người liên hệ").apply {
                setText(
                    intent.getStringExtra("name")
                        ?: SessionManager(this@CustomerAddressesActivity).getFullName()
                )
            }
        val phone =
            field("Số điện thoại liên hệ", input = InputType.TYPE_CLASS_PHONE).apply {
                setText(intent.getStringExtra("phone"))
            }
        action("Lưu địa chỉ", primary = true) {
            if (
                !address.valid() ||
                    name.text.isBlank() ||
                    !phone.text.toString().matches(Regex("\\+?[0-9]{9,15}"))
            ) {
                message("Chọn đủ tỉnh/phường, địa chỉ và thông tin liên hệ hợp lệ.")
                return@action
            }
            val input =
                CustomerAddressRequest(
                    address.provinceId,
                    address.wardId,
                    address.line.text.toString().trim(),
                    name.text.toString().trim(),
                    phone.text.toString().trim(),
                )
            val id = intent.getIntExtra("id", 0)
            request({
                if (id > 0) RetrofitClient.customerAddressApi.updateAddress(token(), id, input)
                else RetrofitClient.customerAddressApi.addAddress(token(), input)
            }) {
                finish()
            }
        }
    }
}
