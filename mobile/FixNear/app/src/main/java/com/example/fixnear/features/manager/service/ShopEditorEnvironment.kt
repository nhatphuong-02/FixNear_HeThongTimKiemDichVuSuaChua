package com.example.fixnear.features.manager.service

import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope

internal class ShopEditorEnvironment(
    val activity: AppCompatActivity,
    val shopIdProvider: () -> Int,
    val managerIdProvider: () -> Int,
    val tokenProvider: () -> String,
    val servicesChanged: () -> Unit,
    val pricesChanged: () -> Unit,
) {
    var loading = false
}

internal abstract class ShopEditor(protected val environment: ShopEditorEnvironment) {
    protected val activity
        get() = environment.activity

    protected val resources
        get() = activity.resources

    protected val lifecycleScope
        get() = activity.lifecycleScope

    protected val shopId
        get() = environment.shopIdProvider()

    protected val managerId
        get() = environment.managerIdProvider()

    protected val token
        get() = environment.tokenProvider()

    protected var loading: Boolean
        get() = environment.loading
        set(value) {
            environment.loading = value
        }

    protected val ui = ShopServiceComponents(activity) { loading }
    protected val caramel = 0xFFD8975B.toInt()
    protected val cream = 0xFFFFF8F1.toInt()
    protected val brown = 0xFF66442F.toInt()
    protected val dark = 0xFF251A14.toInt()
    protected val muted = 0xFF8B7160.toInt()
    protected val inactive = 0xFFC7B9AF.toInt()

    protected fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    protected fun bearerToken() = if (token.startsWith("Bearer ", true)) token else "Bearer $token"

    protected fun loadShopServices() = environment.servicesChanged()

    protected fun loadServicePrices() = environment.pricesChanged()

    protected fun toast(message: String) =
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show()

    protected fun canSave(): Boolean {
        if (loading) return false
        if (shopId <= 0 || managerId <= 0) {
            toast("Chưa tải xong thông tin cửa hàng.")
            return false
        }
        if (token.isBlank()) {
            toast("Vui lòng đăng nhập lại.")
            return false
        }
        return true
    }
}
