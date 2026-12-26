package com.example.fixnear.features.shared.account

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.text.InputType
import android.util.Patterns
import com.example.fixnear.core.extensions.passwordValidationError
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.account.*

open class AccountSecurityActivity : FeatureScreen() {
    private var until = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        until = savedInstanceState?.getLong("until") ?: 0L
        val kind = intent.getStringExtra("kind")
        heading(
            "Bảo mật tài khoản",
            "Mã xác nhận được gửi đến email theo quy trình bảo mật của FixNear.",
        )
        if (kind == null) {
            cardText(
                card(),
                "Bảo vệ tài khoản của bạn",
                "Cập nhật từng thông tin và xác thực bằng OTP để đảm bảo an toàn.",
            )
            listOf(
                    "password" to "Đổi mật khẩu",
                    "email" to "Đổi email",
                    "phone" to "Đổi số điện thoại",
                )
                .forEach { (mode, title) ->
                    action("$title  →") {
                        startActivity(
                            Intent(this, AccountSecurityActivity::class.java).putExtra("kind", mode)
                        )
                    }
                }
            return
        }
        val secret = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val current = if (kind == "password") field("Mật khẩu hiện tại", input = secret) else null
        val value =
            field(
                when (kind) {
                    "password" -> "Mật khẩu mới (8–128 ký tự)"
                    "email" -> "Email mới"
                    else -> "Số điện thoại mới"
                },
                input =
                    when (kind) {
                        "password" -> secret
                        "email" ->
                            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                        else -> InputType.TYPE_CLASS_PHONE
                    },
            )
        val confirm =
            if (kind == "password") field("Nhập lại mật khẩu mới", input = secret) else null
        val otp = field("Mã xác nhận gồm 6 chữ số", input = InputType.TYPE_CLASS_NUMBER)
        action("Gửi mã xác nhận") {
            if (SystemClock.elapsedRealtime() < until) {
                message(
                    "Vui lòng đợi ${(until-SystemClock.elapsedRealtime())/1000+1} giây để gửi lại mã."
                )
                return@action
            }
            if (
                kind == "email" &&
                    !Patterns.EMAIL_ADDRESS.matcher(value.text.toString().trim()).matches()
            ) {
                value.error = "Email chưa hợp lệ"
                return@action
            }
            request({
                when (kind) {
                    "password" -> RetrofitClient.accountSecurityApi.requestChangePasswordOtp()
                    "email" ->
                        RetrofitClient.accountSecurityApi.requestChangeEmailOtp(
                            RequestChangeEmailOtp(value.text.toString().trim())
                        )
                    else -> RetrofitClient.accountSecurityApi.requestChangePhoneOtp()
                }
            }) {
                until = SystemClock.elapsedRealtime() + 60000
                message("Đã gửi mã. Kiểm tra email của bạn.")
            }
        }
        action("Xác nhận thay đổi", primary = true) {
            val code = otp.text.toString().trim()
            val newValue = value.text.toString().trim()
            if (!code.matches(Regex("[0-9]{6}"))) {
                otp.error = "Nhập đủ 6 chữ số"
                return@action
            }
            if (
                kind == "password" &&
                    (value.text.toString().passwordValidationError() != null ||
                        value.text.length > 128 ||
                        value.text.toString() != confirm?.text.toString() ||
                        current?.text.isNullOrEmpty())
            ) {
                value.error =
                    value.text.toString().passwordValidationError() ?: "Kiểm tra xác nhận mật khẩu"
                return@action
            }
            if (kind == "email" && !Patterns.EMAIL_ADDRESS.matcher(newValue).matches()) {
                value.error = "Email chưa hợp lệ"
                return@action
            }
            if (kind == "phone" && !newValue.matches(Regex("\\+?[0-9]{9,15}"))) {
                value.error = "SĐT chưa hợp lệ"
                return@action
            }
            request({
                when (kind) {
                    "password" ->
                        RetrofitClient.accountSecurityApi.changePassword(
                            ChangePasswordRequest(
                                current!!.text.toString(),
                                value.text.toString(),
                                code,
                            )
                        )
                    "email" ->
                        RetrofitClient.accountSecurityApi.changeEmail(
                            ChangeEmailRequest(newValue, code)
                        )
                    else ->
                        RetrofitClient.accountSecurityApi.changePhone(
                            ChangePhoneRequest(newValue, code)
                        )
                }
            }) {
                message("Đã cập nhật thông tin bảo mật.")
                finish()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("until", until)
        super.onSaveInstanceState(outState)
    }
}
