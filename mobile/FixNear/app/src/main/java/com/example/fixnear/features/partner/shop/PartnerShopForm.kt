package com.example.fixnear.features.partner.shop

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity

/** Giữ entry point cũ; biểu mẫu có trang riêng, không nhồi toàn bộ vào dialog. */
internal class PartnerShopForm(
    private val activity: AppCompatActivity,
    private val shopId: Int? = null,
    private val onSaved: () -> Unit,
) {
    fun show() {
        activity.startActivity(
            Intent(activity, PartnerShopFormActivity::class.java).putExtra("SHOP_ID", shopId ?: 0)
        )
    }
}
