package com.example.fixnear.ui.account

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.os.SystemClock
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.R
import com.example.fixnear.data.local.SessionManager
import com.example.fixnear.data.model.ChangePasswordRequest
import com.example.fixnear.data.remote.RetrofitClient
import com.example.fixnear.ui.auth.LoginActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

class TechnicianAccountSecurityActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager

    private lateinit var tvEmail: TextView
    private lateinit var tvPhone: TextView
    private lateinit var tvState: TextView

    private lateinit var btnBack: View
    private lateinit var btnRetry: View
    private lateinit var btnChangePassword: View

    private var currentEmail: String? = null

    private var isLoading = false
    private var isRequestingOtp = false
    private var isChangingPassword = false

    private var otpCooldownUntil = 0L
    private var otpTimer: CountDownTimer? = null

    private var passwordDialog: AlertDialog? = null

    // =====================================
    // KHOI TAO
    // =====================================

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContentView(
            R.layout.activity_technician_account_security
        )

        sessionManager = SessionManager(this)

        if (!sessionManager.isLoggedIn() ||
            sessionManager.getRoleType() != 3
        ) {
            finish()
            return
        }

        otpCooldownUntil = savedInstanceState
            ?.getLong("OTP_COOLDOWN", 0L) ?: 0L

        setupViews()
        setupEvents()
        loadSecurityInformation()
    }

    override fun onSaveInstanceState(outState: Bundle) {

        outState.putLong(
            "OTP_COOLDOWN",
            otpCooldownUntil
        )

        super.onSaveInstanceState(outState)
    }

    // =====================================
    // ANH XA GIAO DIEN
    // =====================================

    private fun setupViews() {

        tvEmail = findViewById(R.id.tvSecurityEmail)

        tvPhone = findViewById(R.id.tvSecurityPhone)

        tvState = findViewById(R.id.tvSecurityState)

        btnBack = findViewById(R.id.btnBackSecurity)

        btnRetry = findViewById(R.id.btnRetrySecurity)

        btnChangePassword = findViewById(
            R.id.btnChangePassword
        )
    }

    // =====================================
    // SU KIEN
    // =====================================

    private fun setupEvents() {

        btnBack.setOnClickListener {

            if (!isChangingPassword &&
                !isRequestingOtp
            ) {
                finish()
            }
        }

        btnRetry.setOnClickListener {
            loadSecurityInformation()
        }

        btnChangePassword.setOnClickListener {
            showChangePasswordDialog()
        }
    }

    // =====================================
    // TAI THONG TIN BAO MAT
    // =====================================

    private fun loadSecurityInformation() {

        if (isLoading) return

        isLoading = true

        btnChangePassword.isEnabled = false
        btnChangePassword.alpha = 0.5f

        btnRetry.visibility = View.GONE

        tvState.text = "Đang tải thông tin..."

        lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.technicianApi
                        .getMyReviewProfile()

                val profile = response.body()?.data

                if (response.isSuccessful &&
                    profile != null
                ) {

                    currentEmail = profile.email

                    tvEmail.text =
                        profile.email
                            ?.takeIf { it.isNotBlank() }
                            ?: "Chưa cập nhật"

                    tvPhone.text =
                        profile.phone
                            ?.takeIf { it.isNotBlank() }
                            ?: "Chưa cập nhật"

                    val hasEmail =
                        !currentEmail.isNullOrBlank()

                    btnChangePassword.isEnabled =
                        hasEmail

                    btnChangePassword.alpha =
                        if (hasEmail) 1f else 0.5f

                    tvState.text = if (hasEmail) {
                        "Email này được sử dụng để nhận mã xác thực."
                    } else {
                        "Tài khoản chưa có email nhận OTP."
                    }

                } else {

                    showLoadError(
                        getErrorMessage(
                            response.errorBody()?.string(),
                            "Không thể tải thông tin bảo mật."
                        )
                    )
                }

            } catch (e: CancellationException) {

                throw e

            } catch (_: Exception) {

                showLoadError(
                    "Không thể kết nối máy chủ."
                )

            } finally {

                isLoading = false
            }
        }
    }

    private fun showLoadError(message: String) {

        currentEmail = null

        tvEmail.text = "--"
        tvPhone.text = "--"

        tvState.text = message

        btnRetry.visibility = View.VISIBLE

        btnChangePassword.isEnabled = false
        btnChangePassword.alpha = 0.5f
    }

    // =====================================
    // TAO O NHAP LIEU
    // =====================================

    private fun createInput(
        container: LinearLayout,
        label: String,
        password: Boolean = false
    ): Pair<TextInputLayout, TextInputEditText> {

        val layout = TextInputLayout(this).apply {

            hint = label

            boxBackgroundMode =
                TextInputLayout.BOX_BACKGROUND_OUTLINE

            layoutParams = LinearLayout.LayoutParams(
                -1,
                -2
            ).apply {
                topMargin = dp(12)
            }

            if (password) {
                endIconMode =
                    TextInputLayout.END_ICON_PASSWORD_TOGGLE
            }
        }

        val input = TextInputEditText(layout.context).apply {

            isSingleLine = true

            inputType = if (password) {

                InputType.TYPE_CLASS_TEXT or
                        InputType.TYPE_TEXT_VARIATION_PASSWORD

            } else {

                InputType.TYPE_CLASS_NUMBER
            }

            // Khong luu mat khau va OTP vao saved state
            isSaveEnabled = false
        }

        layout.addView(
            input,
            LinearLayout.LayoutParams(-1, -2)
        )

        container.addView(layout)

        return Pair(layout, input)
    }

    // =====================================
    // HOP THOAI DOI MAT KHAU
    // =====================================

    private fun showChangePasswordDialog() {

        if (passwordDialog?.isShowing == true ||
            currentEmail.isNullOrBlank()
        ) return

        val container = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(22),
                dp(10),
                dp(22),
                dp(16)
            )
        }

        val tvDescription = TextView(this).apply {

            text = "Mã OTP sẽ được gửi đến:\n$currentEmail"

            textSize = 14f
        }

        container.addView(tvDescription)

        val (tilCurrent, edtCurrent) = createInput(
            container,
            "Mật khẩu hiện tại",
            true
        )

        val (tilNew, edtNew) = createInput(
            container,
            "Mật khẩu mới",
            true
        )

        val (tilConfirm, edtConfirm) = createInput(
            container,
            "Nhập lại mật khẩu mới",
            true
        )

        val (tilOtp, edtOtp) = createInput(
            container,
            "Mã OTP gồm 6 chữ số"
        )

        edtOtp.filters = arrayOf(
            InputFilter.LengthFilter(6)
        )

        val btnSendOtp = MaterialButton(this).apply {

            text = "Gửi mã OTP"

            isAllCaps = false

            layoutParams = LinearLayout.LayoutParams(
                -1,
                dp(52)
            ).apply {
                topMargin = dp(12)
            }
        }

        container.addView(btnSendOtp)

        val tvOtpStatus = TextView(this).apply {

            text = "OTP có hiệu lực trong 5 phút."

            textSize = 13f

            setPadding(0, dp(8), 0, dp(8))
        }

        container.addView(tvOtpStatus)

        val scroll = ScrollView(this).apply {
            addView(container)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Đổi mật khẩu")
            .setView(scroll)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xác nhận", null)
            .create()

        passwordDialog = dialog

        dialog.setOnDismissListener {

            otpTimer?.cancel()
            otpTimer = null

            edtCurrent.text?.clear()
            edtNew.text?.clear()
            edtConfirm.text?.clear()
            edtOtp.text?.clear()

            passwordDialog = null
        }

        dialog.show()

        dialog.setCanceledOnTouchOutside(false)

        dialog.window?.addFlags(
            android.view.WindowManager.LayoutParams.FLAG_SECURE
        )

        val btnConfirm = dialog.getButton(
            AlertDialog.BUTTON_POSITIVE
        )

        val btnCancel = dialog.getButton(
            AlertDialog.BUTTON_NEGATIVE
        )

        fun updateDialogState() {

            val busy =
                isRequestingOtp || isChangingPassword

            dialog.setCancelable(!busy)

            btnConfirm.isEnabled = !busy
            btnCancel.isEnabled = !busy

            edtCurrent.isEnabled = !busy
            edtNew.isEnabled = !busy
            edtConfirm.isEnabled = !busy
            edtOtp.isEnabled = !busy

            updateOtpButton(btnSendOtp)
        }

        btnSendOtp.setOnClickListener {

            if (isRequestingOtp ||
                isChangingPassword ||
                SystemClock.elapsedRealtime() <
                otpCooldownUntil
            ) return@setOnClickListener

            isRequestingOtp = true

            updateDialogState()

            tvOtpStatus.text = "Đang gửi mã OTP..."

            lifecycleScope.launch {

                try {

                    val response =
                        RetrofitClient.accountSecurityApi
                            .requestChangePasswordOtp()

                    if (response.isSuccessful) {

                        otpCooldownUntil =
                            SystemClock.elapsedRealtime() +
                                    60_000L

                        edtOtp.text?.clear()

                        tvOtpStatus.text =
                            response.body()?.message
                                ?: "Đã gửi OTP đến email."

                    } else {

                        tvOtpStatus.text = getErrorMessage(
                            response.errorBody()?.string(),
                            "Không thể gửi OTP " +
                                    "(HTTP ${response.code()})."
                        )
                    }

                } catch (e: CancellationException) {

                    throw e

                } catch (_: Exception) {

                    tvOtpStatus.text =
                        "Không thể xác nhận kết quả gửi OTP. " +
                                "Hãy kiểm tra email."

                } finally {

                    isRequestingOtp = false

                    if (dialog.isShowing &&
                        !isDestroyed
                    ) {
                        updateDialogState()
                    }
                }
            }
        }

        btnConfirm.setOnClickListener {

            if (isRequestingOtp ||
                isChangingPassword
            ) return@setOnClickListener

            val currentPassword =
                edtCurrent.text.toString()

            val newPassword =
                edtNew.text.toString()

            val confirmPassword =
                edtConfirm.text.toString()

            val otp =
                edtOtp.text.toString().trim()

            tilCurrent.error = null
            tilNew.error = null
            tilConfirm.error = null
            tilOtp.error = null

            if (currentPassword.isBlank()) {

                tilCurrent.error =
                    "Nhập mật khẩu hiện tại."

                return@setOnClickListener
            }

            if (newPassword.length < 8 ||
                newPassword.isBlank()
            ) {

                tilNew.error =
                    "Mật khẩu mới phải có ít nhất 8 ký tự."

                return@setOnClickListener
            }

            if (newPassword == currentPassword) {

                tilNew.error =
                    "Mật khẩu mới phải khác mật khẩu cũ."

                return@setOnClickListener
            }

            if (newPassword != confirmPassword) {

                tilConfirm.error =
                    "Mật khẩu xác nhận không khớp."

                return@setOnClickListener
            }

            if (!otp.matches(Regex("^[0-9]{6}$"))) {

                tilOtp.error =
                    "OTP phải gồm đúng 6 chữ số."

                return@setOnClickListener
            }

            val request = ChangePasswordRequest(
                currentPassword = currentPassword,
                newPassword = newPassword,
                otp = otp
            )

            isChangingPassword = true

            updateDialogState()

            btnConfirm.text = "Đang lưu..."

            lifecycleScope.launch {

                try {

                    val response =
                        RetrofitClient.accountSecurityApi
                            .changePassword(request)

                    if (response.isSuccessful) {

                        dialog.dismiss()

                        logoutAfterPasswordChanged()

                    } else {

                        tvOtpStatus.text =
                            getErrorMessage(
                                response.errorBody()?.string(),
                                "Không thể đổi mật khẩu " +
                                        "(HTTP ${response.code()})."
                            )
                    }

                } catch (e: CancellationException) {

                    throw e

                } catch (_: Exception) {

                    tvOtpStatus.text =
                        "Không thể xác nhận kết quả. " +
                                "Hãy kiểm tra lại bằng cách đăng nhập."

                } finally {

                    isChangingPassword = false

                    if (dialog.isShowing &&
                        !isDestroyed
                    ) {

                        btnConfirm.text = "Xác nhận"

                        updateDialogState()
                    }
                }
            }
        }

        updateDialogState()
    }

    // =====================================
    // DEM NGUOC GUI LAI OTP
    // =====================================

    private fun updateOtpButton(button: MaterialButton) {

        otpTimer?.cancel()

        val remaining =
            otpCooldownUntil -
                    SystemClock.elapsedRealtime()

        if (isRequestingOtp) {

            button.isEnabled = false

            button.text = "Đang gửi..."

            return
        }

        if (isChangingPassword) {

            button.isEnabled = false

            return
        }

        if (remaining <= 0) {

            button.isEnabled = true

            button.text = if (otpCooldownUntil > 0) {
                "Gửi lại OTP"
            } else {
                "Gửi mã OTP"
            }

            return
        }

        button.isEnabled = false

        button.text =
            "Gửi lại sau ${(remaining + 999) / 1000}s"

        otpTimer = object : CountDownTimer(
            remaining,
            1000
        ) {

            override fun onTick(millisUntilFinished: Long) {

                val seconds =
                    (millisUntilFinished + 999) / 1000

                button.text =
                    "Gửi lại sau ${seconds}s"
            }

            override fun onFinish() {

                button.isEnabled =
                    !isRequestingOtp &&
                            !isChangingPassword

                button.text = "Gửi lại OTP"
            }
        }.start()
    }

    // =====================================
    // DANG XUAT SAU KHI DOI MAT KHAU
    // =====================================

    private fun logoutAfterPasswordChanged() {

        sessionManager.clearSession()

        Toast.makeText(
            this,
            "Đổi mật khẩu thành công. Vui lòng đăng nhập lại.",
            Toast.LENGTH_LONG
        ).show()

        val intent = Intent(
            this,
            LoginActivity::class.java
        ).apply {

            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        startActivity(intent)

        finish()
    }

    // =====================================
    // DOC LOI BACKEND
    // =====================================

    private fun getErrorMessage(
        raw: String?,
        fallback: String
    ): String {

        if (raw.isNullOrBlank()) return fallback

        return try {

            val json = JSONObject(raw)

            val message = json.optString("message")

            if (message.isNotBlank()) {
                return message
            }

            val errors = json.optJSONObject("errors")

            if (errors != null) {

                val keys = errors.keys()

                if (keys.hasNext()) {

                    val firstKey = keys.next()

                    val firstError = errors
                        .optJSONArray(firstKey)
                        ?.optString(0)

                    if (!firstError.isNullOrBlank()) {
                        return firstError
                    }
                }
            }

            json.optString("title", fallback)
                .ifBlank { fallback }

        } catch (_: Exception) {

            fallback
        }
    }

    private fun dp(value: Int): Int {

        return (
                value * resources.displayMetrics.density
                ).toInt()
    }

    override fun onDestroy() {

        otpTimer?.cancel()

        passwordDialog?.dismiss()

        super.onDestroy()
    }
}