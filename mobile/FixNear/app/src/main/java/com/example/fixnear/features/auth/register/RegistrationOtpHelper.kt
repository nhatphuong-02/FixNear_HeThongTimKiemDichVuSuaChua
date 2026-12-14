package com.example.fixnear.features.auth.register

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity

/** Entry point chung để các biểu mẫu tiếp tục bước xác thực email. */
object RegistrationOtpHelper {
    fun show(activity: AppCompatActivity, email: String) {
        activity.startActivity(
            Intent(activity, VerifyEmailActivity::class.java).putExtra("email", email)
        )
    }
}
