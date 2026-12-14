package com.example.fixnear

import android.app.Application
import com.example.fixnear.core.network.RetrofitClient

class FixNearApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // Khởi tạo hệ thống kết nối API
        RetrofitClient.init(this)
        registerActivityLifecycleCallbacks(com.example.fixnear.core.ui.ScreenPolishLifecycle())
        com.example.fixnear.core.push.PushNotifications.createChannel(this)
        registerActivityLifecycleCallbacks(com.example.fixnear.core.push.PushLifecycle())
    }
}
