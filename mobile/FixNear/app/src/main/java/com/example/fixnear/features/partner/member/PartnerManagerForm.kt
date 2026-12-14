package com.example.fixnear.features.partner.member

import android.text.InputType
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.extensions.passwordValidationError
import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.network.apiRequest
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

/** Chủ sở hữu tạo quản lý, nhận mã xác minh và kích hoạt theo đúng luồng web. */
internal class PartnerManagerForm(
    private val activity: AppCompatActivity,
    private val shopId: Int,
) {
    private var busy = false

    fun show() {
        val content = column()
        val name = field(content, "Họ tên quản lý")
        val email =
            field(
                content,
                "Email quản lý",
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            )
        val phone = field(content, "Số điện thoại (không bắt buộc)", InputType.TYPE_CLASS_PHONE)
        val status =
            TextView(activity).apply {
                text = "Mã xác nhận sẽ được gửi theo thông tin chủ sở hữu đã đăng ký."
                content.addView(this)
            }
        val dialog =
            com.example.fixnear.core.ui.CreamDialogs.builder(activity)
                .setTitle("Thêm quản lý cửa hàng")
                .setView(content)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Tạo quản lý", null)
                .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (busy) return@setOnClickListener
                if (name.text.isBlank()) {
                    name.error = "Vui lòng nhập họ tên"
                    return@setOnClickListener
                }
                if (
                    !android.util.Patterns.EMAIL_ADDRESS.matcher(email.text.toString().trim())
                        .matches()
                ) {
                    email.error = "Email không hợp lệ"
                    return@setOnClickListener
                }
                val body =
                    JsonObject().apply {
                        addProperty("fullName", name.text.toString().trim())
                        addProperty("email", email.text.toString().trim())
                        phone.text
                            .toString()
                            .trim()
                            .takeIf { it.isNotEmpty() }
                            ?.let { addProperty("phone", it) }
                    }
                busy = true
                activity.lifecycleScope.launch {
                    try {
                        when (
                            val result = apiRequest {
                                RetrofitClient.partnerApi.createManager(shopId, body)
                            }
                        ) {
                            is ApiResult.Failure -> status.text = result.message
                            is ApiResult.Success -> {
                                val id = result.data.get("userId")?.asInt ?: return@launch
                                dialog.dismiss()
                                activate(id)
                            }
                        }
                    } finally {
                        busy = false
                    }
                }
            }
        }
        dialog.show()
    }

    private fun activate(userId: Int) {
        val content = column()
        val code = field(content, "Mã xác nhận gồm 6 chữ số", InputType.TYPE_CLASS_NUMBER)
        val password =
            field(
                content,
                "Mật khẩu mới",
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            )
        val confirm =
            field(
                content,
                "Nhập lại mật khẩu",
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            )
        val status =
            TextView(activity).apply {
                text = "Nhập mã được gửi tới email chủ sở hữu."
                content.addView(this)
            }
        val dialog =
            com.example.fixnear.core.ui.CreamDialogs.builder(activity)
                .setTitle("Kích hoạt quản lý")
                .setView(content)
                .setNegativeButton("Để sau", null)
                .setNeutralButton("Gửi lại mã", null)
                .setPositiveButton("Kích hoạt", null)
                .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                if (busy) return@setOnClickListener
                busy = true
                activity.lifecycleScope.launch {
                    try {
                        when (
                            val result = apiRequest {
                                RetrofitClient.partnerApi.resendManager(shopId, userId)
                            }
                        ) {
                            is ApiResult.Success ->
                                status.text = "Đã yêu cầu gửi lại mã. Kiểm tra email của bạn."
                            is ApiResult.Failure -> status.text = result.message
                        }
                    } finally {
                        busy = false
                    }
                }
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (busy) return@setOnClickListener
                if (!code.text.toString().matches(Regex("[0-9]{6}"))) {
                    code.error = "Mã gồm 6 chữ số"
                    return@setOnClickListener
                }
                if (
                    password.text.toString().passwordValidationError() != null ||
                        password.text.length > 128
                ) {
                    password.error =
                        password.text.toString().passwordValidationError()
                            ?: "Mật khẩu tối đa 128 ký tự"
                    return@setOnClickListener
                }
                if (password.text.toString() != confirm.text.toString()) {
                    confirm.error = "Mật khẩu chưa khớp"
                    return@setOnClickListener
                }
                val body =
                    JsonObject().apply {
                        addProperty("code", code.text.toString())
                        addProperty("password", password.text.toString())
                        addProperty("confirmPassword", confirm.text.toString())
                    }
                busy = true
                activity.lifecycleScope.launch {
                    try {
                        when (
                            val result = apiRequest {
                                RetrofitClient.partnerApi.activateManager(shopId, userId, body)
                            }
                        ) {
                            is ApiResult.Success -> {
                                dialog.dismiss()
                                Toast.makeText(
                                        activity,
                                        "Đã kích hoạt tài khoản quản lý",
                                        Toast.LENGTH_LONG,
                                    )
                                    .show()
                            }
                            is ApiResult.Failure -> status.text = result.message
                        }
                    } finally {
                        busy = false
                    }
                }
            }
        }
        dialog.show()
    }

    private fun column() =
        LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = (20 * resources.displayMetrics.density).toInt()
            setPadding(p, p / 2, p, p)
        }

    private fun field(content: LinearLayout, label: String, type: Int = InputType.TYPE_CLASS_TEXT) =
        EditText(activity).apply {
            hint = label
            inputType = type
            isSingleLine = true
            content.addView(this)
        }
}
