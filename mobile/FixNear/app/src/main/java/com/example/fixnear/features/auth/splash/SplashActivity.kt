package com.example.fixnear.features.auth.splash

import android.content.Intent
import android.os.Bundle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.*
import com.example.fixnear.core.session.*
import com.example.fixnear.databinding.ActivitySplashBinding
import kotlinx.coroutines.launch

/** Khôi phục phiên hợp lệ, không buộc đăng nhập lại sau mỗi lần mở ứng dụng. */
class SplashActivity : androidx.appcompat.app.AppCompatActivity() {

    // Binding thuộc vòng đời Activity; không giữ view trong singleton.
    private lateinit var binding: ActivitySplashBinding

    private var checking = false

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.splashRetry.setOnClickListener { route() }
        binding.splashLogin.setOnClickListener { login() }
        route()
    }

    private fun login() {
        startActivity(
            Intent(this, com.example.fixnear.features.auth.login.LoginActivity::class.java)
        )
        finish()
    }

    private fun route() {
        if (checking) return
        val session = SessionManager(this)
        if (!session.isLoggedIn()) {
            login()
            return
        }
        checking = true
        binding.splashLoading.visibility = android.view.View.VISIBLE
        lifecycleScope.launch {
            try {
                when (val result = apiRequest { RetrofitClient.profileApi.me() }) {
                    is ApiResult.Success -> {
                        val p = result.data
                        val destination = ActorDestination.home(p.roleType, p.isPartner)
                        if (
                            p.userId != session.getUserId() ||
                                p.roleType != session.getRoleType() ||
                                destination == null
                        ) {
                            session.clearSession()
                            login()
                            return@launch
                        }
                        session.updateFullName(p.fullName)
                        startActivity(
                            Intent(this@SplashActivity, destination)
                                .addFlags(
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                                )
                        )
                        finish()
                    }
                    is ApiResult.Failure ->
                        if (result.statusCode in listOf(401, 403, 404)) {
                            session.clearSession()
                            login()
                        } else {
                            binding.splashState.text = result.message
                            binding.splashRetry.visibility = android.view.View.VISIBLE
                            binding.splashLogin.visibility = android.view.View.VISIBLE
                        }
                }
            } finally {
                checking = false
                binding.splashLoading.visibility = android.view.View.GONE
            }
        }
    }
}
