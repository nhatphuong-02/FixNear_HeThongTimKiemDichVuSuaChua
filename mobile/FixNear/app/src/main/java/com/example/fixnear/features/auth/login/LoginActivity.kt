package com.example.fixnear.features.auth.login

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.*
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.auth.LoginRequest
import com.example.fixnear.databinding.ActivityLoginBinding
import com.example.fixnear.features.auth.register.ChooseRegisterRoleActivity
import kotlinx.coroutines.launch

class LoginActivity : FeatureScreen() {

    // Binding thuộc vòng đời Activity; không giữ view trong singleton.
    private lateinit var binding: ActivityLoginBinding

    private var loading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        state = binding.loginState
        val mode = binding.loginMode
        mode.adapter =
            android.widget
                .ArrayAdapter(
                    this,
                    com.example.fixnear.R.layout.item_role_location,
                    listOf("Email", "Số điện thoại"),
                )
                .apply {
                    setDropDownViewResource(
                        com.example.fixnear.R.layout.item_role_location_dropdown
                    )
                }
        val account = binding.edtEmail
        val password = binding.edtPassword
        mode.onItemSelectedListener =
            object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit

                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: android.view.View?,
                    position: Int,
                    id: Long,
                ) {
                    account.inputType =
                        if (position == 0)
                            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                        else InputType.TYPE_CLASS_PHONE
                    account.hint =
                        if (position == 0) "tenban@example.com" else "Số điện thoại đã đăng ký"
                    account.error = null
                }
            }
        binding.btnTogglePassword.setOnClickListener {
            password.transformationMethod =
                if (password.transformationMethod == null)
                    android.text.method.PasswordTransformationMethod.getInstance()
                else null
            password.setSelection(password.length())
        }
        binding.btnLogin.setOnClickListener {
            if (loading) return@setOnClickListener
            val value = account.text.toString().trim()
            val pass = password.text.toString()
            if (
                mode.selectedItemPosition == 0 && !Patterns.EMAIL_ADDRESS.matcher(value).matches()
            ) {
                account.error = "Nhập email hợp lệ"
                return@setOnClickListener
            }
            if (mode.selectedItemPosition == 1 && !value.matches(Regex("\\+?[0-9]{9,15}"))) {
                account.error = "Nhập SĐT hợp lệ"
                return@setOnClickListener
            }
            if (pass.isEmpty()) {
                password.error = "Nhập mật khẩu"
                return@setOnClickListener
            }
            val input =
                if (mode.selectedItemPosition == 0) LoginRequest(null, value, pass)
                else LoginRequest(value, null, pass)
            loading = true
            binding.btnLogin.isEnabled = false
            state.text = "Đang đăng nhập…"
            lifecycleScope.launch {
                try {
                    when (val result = apiRequest { RetrofitClient.authApi.login(input) }) {
                        is ApiResult.Failure ->
                            message(
                                if (result.statusCode == 401)
                                    "Email/SĐT hoặc mật khẩu chưa đúng, hoặc tài khoản chưa xác thực."
                                else result.message
                            )
                        is ApiResult.Success -> {
                            val data = result.data.data
                            if (data == null || data.token.isNullOrBlank()) {
                                message("Chưa nhận được phiên đăng nhập hợp lệ.")
                                return@launch
                            }
                            val session = SessionManager(this@LoginActivity)
                            session.saveLogin(
                                data.userId,
                                data.fullName,
                                data.roleType,
                                data.token,
                                data.refreshToken,
                            )
                            var partner = data.isPartner
                            if (data.roleType == 2 && partner == null) {
                                when (
                                    val identity = apiRequest {
                                        RetrofitClient.partnerApi.identity()
                                    }
                                ) {
                                    is ApiResult.Failure -> {
                                        session.clearSession()
                                        message(identity.message)
                                        return@launch
                                    }
                                    is ApiResult.Success ->
                                        partner =
                                            when (
                                                ManagerAccountType.parse(
                                                    identity.data.get("accountType")?.asString
                                                )
                                            ) {
                                                ManagerAccountType.Partner -> true
                                                ManagerAccountType.Manager -> false
                                                null -> {
                                                    session.clearSession()
                                                    message("Chưa xác định được quyền tài khoản.")
                                                    return@launch
                                                }
                                            }
                                }
                            }
                            val destination =
                                when (data.roleType) {
                                    1 ->
                                        com.example.fixnear.features.customer.home
                                                .HomeActivity::class
                                            .java
                                    2 ->
                                        if (partner == true)
                                            com.example.fixnear.features.partner.home
                                                    .PartnerHomeActivity::class
                                                .java
                                        else
                                            com.example.fixnear.features.manager.home
                                                    .ManagerHomeActivity::class
                                                .java
                                    3 ->
                                        com.example.fixnear.features.technician.assignment
                                                .AssignmentActivity::class
                                            .java
                                    else -> {
                                        session.clearSession()
                                        message("Vai trò này chưa được hỗ trợ trên ứng dụng.")
                                        return@launch
                                    }
                                }
                            val homeIntent =
                                Intent(this@LoginActivity, destination)
                                    .addFlags(
                                        Intent.FLAG_ACTIVITY_NEW_TASK or
                                            Intent.FLAG_ACTIVITY_CLEAR_TASK
                                    )
                            val notification = intent.getIntExtra("PUSH_NOTIFICATION_ID", 0)
                            val recipient = intent.getIntExtra("PUSH_USER_ID", 0)
                            if (notification > 0 && (recipient == 0 || recipient == data.userId)) {
                                val detail =
                                    Intent(
                                            this@LoginActivity,
                                            com.example.fixnear.features.shared.notification
                                                    .NotificationRouteActivity::class
                                                .java,
                                        )
                                        .putExtra("notificationId", notification)
                                        .putExtra("userId", data.userId)
                                startActivities(arrayOf(homeIntent, detail))
                            } else startActivity(homeIntent)
                        }
                    }
                } finally {
                    loading = false
                    binding.btnLogin.isEnabled = true
                }
            }
        }
        binding.btnGoRegister.setOnClickListener {
            startActivity(Intent(this, ChooseRegisterRoleActivity::class.java))
        }
    }
}
