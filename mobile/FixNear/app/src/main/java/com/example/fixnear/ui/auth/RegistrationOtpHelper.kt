
package com.example.fixnear.ui.auth

import android.content.Intent
import android.os.CountDownTimer
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.R
import com.example.fixnear.data.model.auth.ResendOtpRequest
import com.example.fixnear.data.model.auth.VerifyEmailRequest
import com.example.fixnear.data.remote.RetrofitClient
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

object RegistrationOtpHelper {

    fun show(
        activity: AppCompatActivity,
        email: String
    ) {

        // =========================================
        // 1. LẤY GIAO DIỆN OTP MỚI
        // =========================================

        val view = activity.layoutInflater.inflate(
            R.layout.dialog_verify_otp,
            null
        )

        val tvMessage = view.findViewById<TextView>(
            R.id.tvOtpMessage
        )

        val tvCountdown = view.findViewById<TextView>(
            R.id.tvCountdown
        )

        val btnResend = view.findViewById<TextView>(
            R.id.btnResendOtp
        )

        val btnClose = view.findViewById<TextView>(
            R.id.btnCloseOtp
        )

        val btnVerify = view.findViewById<TextView>(
            R.id.btnVerifyOtp
        )

        val otpFields = listOf(
            R.id.otp1,
            R.id.otp2,
            R.id.otp3,
            R.id.otp4,
            R.id.otp5,
            R.id.otp6
        ).map { id ->
            view.findViewById<EditText>(id)
        }

        tvMessage.text =
            "Mã OTP đã được gửi đến email\n$email"

        // =========================================
        // 2. TẠO DIALOG
        // =========================================

        val dialog = AlertDialog.Builder(activity)
            .setView(view)
            .setCancelable(false)
            .create()

        var isLoading = false
        var isExpired = false
        var resendSeconds = 60L

        var otpTimer: CountDownTimer? = null
        var resendTimer: CountDownTimer? = null

        // =========================================
        // 3. LẤY MÃ OTP
        // =========================================

        fun getOtp(): String {
            return otpFields.joinToString("") {
                it.text.toString()
            }
        }

        fun updateButtons() {

            val code = getOtp()

            val valid =
                code.length == 6 &&
                        code.all { it.isDigit() }

            val canVerify =
                valid && !isLoading && !isExpired

            btnVerify.isEnabled = canVerify
            btnVerify.alpha =
                if (canVerify) 1f else 0.45f

            val canResend =
                !isLoading && resendSeconds <= 0

            btnResend.isEnabled = canResend
            btnResend.alpha =
                if (canResend) 1f else 0.5f

            btnClose.isEnabled = !isLoading
            btnClose.alpha =
                if (isLoading) 0.5f else 1f
        }

        fun clearOtp() {
            otpFields.forEach { it.text.clear() }
            otpFields.first().requestFocus()
            updateButtons()
        }

        // =========================================
        // 4. TỰ CHUYỂN Ô KHI NHẬP
        // =========================================

        otpFields.forEachIndexed { index, field ->

            field.addTextChangedListener(
                object : TextWatcher {

                    override fun beforeTextChanged(
                        s: CharSequence?,
                        start: Int,
                        count: Int,
                        after: Int
                    ) = Unit

                    override fun onTextChanged(
                        s: CharSequence?,
                        start: Int,
                        before: Int,
                        count: Int
                    ) = Unit

                    override fun afterTextChanged(
                        s: Editable?
                    ) {

                        if (isLoading) return

                        val value = s?.toString().orEmpty()

                        if (
                            value.length == 1 &&
                            index < otpFields.lastIndex
                        ) {
                            otpFields[index + 1]
                                .requestFocus()
                        }

                        updateButtons()
                    }
                }
            )

            // Xóa lùi về ô trước
            field.setOnKeyListener { _, keyCode, event ->

                if (
                    keyCode == KeyEvent.KEYCODE_DEL &&
                    event.action == KeyEvent.ACTION_DOWN &&
                    field.text.isEmpty() &&
                    index > 0
                ) {
                    val previous = otpFields[index - 1]
                    previous.requestFocus()
                    previous.text.clear()
                    updateButtons()
                    true
                } else {
                    false
                }
            }
        }

        // =========================================
        // 5. ĐẾM NGƯỢC OTP 5 PHÚT
        // =========================================

        fun startOtpCountdown() {

            otpTimer?.cancel()

            isExpired = false

            otpTimer = object : CountDownTimer(
                5 * 60 * 1000L,
                1000L
            ) {

                override fun onTick(
                    millisUntilFinished: Long
                ) {

                    val totalSeconds =
                        millisUntilFinished / 1000

                    val minutes = totalSeconds / 60
                    val seconds = totalSeconds % 60

                    tvCountdown.text = String.format(
                        Locale.getDefault(),
                        "Mã có hiệu lực trong %02d:%02d",
                        minutes,
                        seconds
                    )
                }

                override fun onFinish() {

                    isExpired = true

                    tvCountdown.text =
                        "Mã OTP đã hết hạn. Hãy gửi lại mã."

                    updateButtons()
                }

            }.start()

            updateButtons()
        }

        // =========================================
        // 6. GIỚI HẠN GỬI LẠI OTP
        // =========================================

        fun startResendCooldown() {

            resendTimer?.cancel()

            resendSeconds = 60L
            updateButtons()

            resendTimer = object : CountDownTimer(
                60 * 1000L,
                1000L
            ) {

                override fun onTick(
                    millisUntilFinished: Long
                ) {

                    resendSeconds =
                        (millisUntilFinished + 999L) / 1000L

                    btnResend.text =
                        "Gửi lại sau ${resendSeconds}s"

                    updateButtons()
                }

                override fun onFinish() {

                    resendSeconds = 0L

                    btnResend.text = "Gửi lại mã"

                    updateButtons()
                }

            }.start()
        }

        // =========================================
        // 7. XÁC THỰC OTP THẬT
        // =========================================

        btnVerify.setOnClickListener {

            if (isLoading) return@setOnClickListener

            val otp = getOtp().trim()

            if (!Regex("\\d{6}").matches(otp)) {
                toast(
                    activity,
                    "Vui lòng nhập đủ 6 chữ số OTP."
                )
                return@setOnClickListener
            }

            if (isExpired) {
                toast(
                    activity,
                    "Mã OTP đã hết hạn. Hãy gửi lại mã."
                )
                return@setOnClickListener
            }

            isLoading = true
            btnVerify.text = "Đang xác thực..."
            updateButtons()

            activity.lifecycleScope.launch {

                try {

                    val response =
                        RetrofitClient.authApi.verifyEmail(
                            VerifyEmailRequest(
                                email,
                                otp
                            )
                        )

                    if (response.isSuccessful) {

                        toast(
                            activity,
                            "Xác thực email thành công!"
                        )

                        dialog.dismiss()

                        val intent = Intent(
                            activity,
                            LoginActivity::class.java
                        ).apply {

                            flags =
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }

                        activity.startActivity(intent)
                        activity.finish()

                    } else {

                        val error = errorMessage(
                            response.errorBody()?.string()
                        )

                        toast(activity, error)
                    }

                } catch (e: Exception) {

                    toast(
                        activity,
                        "Lỗi xác thực: " +
                                (e.localizedMessage
                                    ?: "Không kết nối được server")
                    )

                } finally {

                    isLoading = false

                    btnVerify.text = "Xác thực"

                    updateButtons()
                }
            }
        }

        // =========================================
        // 8. GỬI LẠI OTP THẬT
        // =========================================

        btnResend.setOnClickListener {

            if (
                isLoading ||
                resendSeconds > 0
            ) {
                return@setOnClickListener
            }

            isLoading = true
            updateButtons()

            activity.lifecycleScope.launch {

                try {

                    val response =
                        RetrofitClient.authApi.resendOtp(
                            ResendOtpRequest(email)
                        )

                    if (response.isSuccessful) {

                        toast(
                            activity,
                            "Mã OTP mới đã được gửi đến email."
                        )

                        clearOtp()

                        startOtpCountdown()
                        startResendCooldown()

                    } else {

                        toast(
                            activity,
                            errorMessage(
                                response.errorBody()?.string()
                            )
                        )
                    }

                } catch (e: Exception) {

                    toast(
                        activity,
                        "Lỗi gửi lại OTP: " +
                                (e.localizedMessage
                                    ?: "Không kết nối được server")
                    )

                } finally {

                    isLoading = false
                    updateButtons()
                }
            }
        }

        // =========================================
        // 9. ĐÓNG DIALOG
        // =========================================

        btnClose.setOnClickListener {
            if (!isLoading) {
                dialog.dismiss()
            }
        }

        dialog.setOnDismissListener {
            otpTimer?.cancel()
            resendTimer?.cancel()
        }

        // =========================================
        // 10. HIỂN THỊ DIALOG
        // =========================================

        dialog.show()

        dialog.window?.apply {

            setBackgroundDrawableResource(
                android.R.color.transparent
            )

            setLayout(
                (
                        activity.resources.displayMetrics
                            .widthPixels * 0.92f
                        ).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT
            )

            setSoftInputMode(
                WindowManager.LayoutParams
                    .SOFT_INPUT_ADJUST_RESIZE or
                        WindowManager.LayoutParams
                            .SOFT_INPUT_STATE_ALWAYS_HIDDEN
            )
        }

        startOtpCountdown()
        startResendCooldown()
        updateButtons()
    }

    // =========================================
    // THÔNG BÁO
    // =========================================

    private fun toast(
        activity: AppCompatActivity,
        message: String
    ) {
        Toast.makeText(
            activity,
            message,
            Toast.LENGTH_LONG
        ).show()
    }

    // =========================================
    // ĐỌC LỖI BACKEND
    // =========================================

    private fun errorMessage(body: String?): String {
        return try {
            JSONObject(body ?: "{}")
                .optString(
                    "message",
                    "Yêu cầu thất bại."
                )
        } catch (_: Exception) {
            "Yêu cầu thất bại."
        }
    }
}
