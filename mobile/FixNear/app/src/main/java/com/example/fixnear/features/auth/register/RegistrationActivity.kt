package com.example.fixnear.features.auth.register

import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import com.example.fixnear.core.extensions.passwordValidationError
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.*
import com.example.fixnear.data.dto.auth.*

/** Biểu mẫu chung, tách địa chỉ/chuyên môn theo đúng vai trò của backend. */
open class RegistrationActivity : FeatureScreen() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val role = intent.getIntExtra("ROLE_TYPE", 1)
        if (role !in 1..3) {
            finish()
            return
        }
        heading(
            when (role) {
                1 -> "Tạo tài khoản khách hàng"
                2 -> "Trở thành đối tác FixNear"
                else -> "Tham gia đội ngũ kỹ thuật viên"
            },
            "Điền thông tin, sau đó xác thực email bằng mã OTP.",
        )
        val name = field("Họ và tên")
        val email =
            field(
                "Email nhận mã xác thực",
                input = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            )
        val phone =
            field(
                if (role == 1) "SĐT liên hệ nhận dịch vụ" else "Số điện thoại (không bắt buộc)",
                input = InputType.TYPE_CLASS_PHONE,
            )
        val secret = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val password = field("Mật khẩu (8–128 ký tự)", input = secret)
        val confirm = field("Nhập lại mật khẩu", input = secret)
        val address =
            if (role == 1) {
                section("Địa chỉ nhận dịch vụ")
                AddressFields(this)
            } else null
        val experience =
            if (role == 3)
                field(
                    "Số năm kinh nghiệm (0–60, không bắt buộc)",
                    input = InputType.TYPE_CLASS_NUMBER,
                )
            else null
        val intro =
            if (role == 3) field("Giới thiệu chuyên môn (tối đa 1.000 ký tự)", multiline = true)
            else null
        val services = mutableMapOf<Int, String>()
        if (role == 3)
            action("Chọn dịch vụ chuyên môn") {
                request({ RetrofitClient.customerCatalogApi.getServices() }) { rows ->
                    val selected = rows.map { it.serviceId in services }.toBooleanArray()
                    com.example.fixnear.core.ui.CreamDialogs.builder(this)
                        .setTitle("Dịch vụ chuyên môn")
                        .setMultiChoiceItems(
                            rows.map { it.serviceName }.toTypedArray(),
                            selected,
                        ) { _, which, checked ->
                            selected[which] = checked
                        }
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Chọn") { _, _ ->
                            services.clear()
                            rows.forEachIndexed { i, s ->
                                if (selected[i]) services[s.serviceId] = s.serviceName
                            }
                            message("Đã chọn ${services.size} dịch vụ.")
                        }
                        .show()
                }
            }
        if (role == 2)
            cardText(
                card(),
                "Tài khoản chủ cửa hàng",
                "Sau khi xác thực email, bạn đăng nhập để tạo hồ sơ và gửi yêu cầu xác minh cửa hàng.",
            )
        action("Tạo tài khoản & nhận OTP", primary = true) {
            val fullName = name.text.toString().trim()
            val mail = email.text.toString().trim()
            val number = phone.text.toString().trim()
            val pass = password.text.toString()
            if (fullName.length !in 3..200) {
                name.error = "Họ tên từ 3–200 ký tự"
                return@action
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(mail).matches()) {
                email.error = "Email chưa hợp lệ"
                return@action
            }
            if ((number.isNotBlank() || role == 1) && !number.matches(Regex("\\+?[0-9]{9,15}"))) {
                phone.error = "SĐT chưa hợp lệ"
                return@action
            }
            if (
                pass.passwordValidationError() != null ||
                    pass.length > 128 ||
                    pass != confirm.text.toString()
            ) {
                confirm.error =
                    pass.passwordValidationError() ?: "Mật khẩu tối đa 128 ký tự và phải trùng khớp"
                return@action
            }
            if (address != null && !address.valid()) {
                message("Chọn đầy đủ tỉnh, phường/xã và địa chỉ.")
                return@action
            }
            val years = experience?.text?.toString()?.takeIf { it.isNotBlank() }?.toIntOrNull()
            if (
                role == 3 &&
                    ((!experience?.text.isNullOrBlank() && years == null) ||
                        (years != null && years !in 0..60) ||
                        (intro?.text?.length ?: 0) > 1000)
            ) {
                message("Kiểm tra số năm kinh nghiệm và độ dài giới thiệu.")
                return@action
            }
            request({
                when (role) {
                    1 ->
                        RetrofitClient.authApi.register(
                            RegisterRequest(
                                fullName,
                                mail,
                                number,
                                null,
                                null,
                                pass,
                                address!!.provinceId,
                                address.wardId,
                                address.line.text.toString().trim(),
                                fullName,
                                number,
                            )
                        )
                    2 ->
                        RetrofitClient.authApi.registerPartner(
                            RegisterPartnerRequest(
                                fullName,
                                mail,
                                number.takeIf { it.isNotBlank() },
                                pass,
                            )
                        )
                    else ->
                        RetrofitClient.authApi.registerTechnician(
                            RegisterTechnicianRequest(
                                fullName,
                                mail,
                                number.takeIf { it.isNotBlank() },
                                pass,
                                years,
                                intro?.text?.toString()?.trim(),
                                services.keys.toList(),
                            )
                        )
                }
            }) {
                RegistrationOtpHelper.show(this, mail)
            }
        }
    }
}
