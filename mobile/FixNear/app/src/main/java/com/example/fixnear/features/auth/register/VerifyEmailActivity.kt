package com.example.fixnear.features.auth.register

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.os.SystemClock
import android.text.InputType
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.auth.*

class VerifyEmailActivity : FeatureScreen() {
    private var until = 0L
    private var timer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val email =
            intent.getStringExtra("email")
                ?: run {
                    finish()
                    return
                }
        heading("Xác thực email", "Mã xác nhận đã được gửi đến $email. Kiểm tra cả thư mục spam.")
        val otp = field("Mã xác nhận gồm 6 chữ số", input = InputType.TYPE_CLASS_NUMBER)
        otp.filters = arrayOf(android.text.InputFilter.LengthFilter(6))
        action("Xác thực tài khoản", primary = true) {
            val code = otp.text.toString().trim()
            if (!code.matches(Regex("[0-9]{6}"))) {
                otp.error = "Nhập đủ 6 chữ số"
                return@action
            }
            request({ RetrofitClient.authApi.verifyEmail(VerifyEmailRequest(email, code)) }) {
                message("Xác thực thành công. Bạn có thể đăng nhập.")
                startActivity(
                    Intent(this, com.example.fixnear.features.auth.login.LoginActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
                finish()
            }
        }
        val resend =
            action("Gửi lại mã") {
                if (SystemClock.elapsedRealtime() < until) return@action
                request({ RetrofitClient.authApi.resendOtp(ResendOtpRequest(email)) }) {
                    until = SystemClock.elapsedRealtime() + 60000
                    recreate()
                }
            }
        until = savedInstanceState?.getLong("until") ?: (SystemClock.elapsedRealtime() + 60000)
        val remaining = until - SystemClock.elapsedRealtime()
        if (remaining > 0) {
            resend.isEnabled = false
            timer =
                object : CountDownTimer(remaining, 1000) {
                        override fun onTick(left: Long) {
                            resend.text = "Gửi lại sau ${(left+999)/1000} giây"
                        }

                        override fun onFinish() {
                            resend.isEnabled = true
                            resend.text = "Gửi lại mã"
                        }
                    }
                    .start()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("until", until)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }
}
