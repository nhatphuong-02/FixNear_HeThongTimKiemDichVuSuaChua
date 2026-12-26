package com.example.fixnear.features.customer.repair

import android.content.Context
import android.net.Uri
import android.widget.ImageView
import android.widget.LinearLayout
import com.bumptech.glide.Glide
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.example.fixnear.core.network.ApiConfig
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.CreamDialogs

internal object RepairRequestPhotos {
    fun add(context: Context, parent: LinearLayout, path: String, caption: String) {
        if (path.isBlank()) return
        val base = Uri.parse(ApiConfig.BASE_URL)
        val url =
            if (path.startsWith("/")) ApiConfig.BASE_URL.trimEnd('/') + path
            else if (Uri.parse(path).scheme == null) ApiConfig.BASE_URL + path else path
        val uri = Uri.parse(url)
        if (uri.scheme !in listOf("http", "https")) return
        // Chỉ gắn JWT với ảnh cùng origin API, không chuyển token tới URL ngoài hệ thống.
        val ownOrigin = uri.host == base.host && uri.port == base.port && uri.scheme == base.scheme
        val headers = LazyHeaders.Builder()
        val token = SessionManager(context).getToken().orEmpty().removePrefix("Bearer ")
        if (ownOrigin && token.isNotBlank()) headers.addHeader("Authorization", "Bearer " + token)
        val source = GlideUrl(url, headers.build())
        val image =
            ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = caption.ifBlank { "Ảnh thiết bị" }
            }
        parent.addView(
            image,
            LinearLayout.LayoutParams(-1, RepairUi.dp(context, 180)).apply {
                topMargin = RepairUi.dp(context, 12)
            },
        )
        Glide.with(context).load(source).into(image)
        image.setOnClickListener {
            val large =
                ImageView(context).apply {
                    adjustViewBounds = true
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = image.contentDescription
                }
            Glide.with(context).load(source).into(large)
            CreamDialogs.builder(context)
                .setTitle(caption.ifBlank { "Ảnh thiết bị" })
                .setView(large)
                .setPositiveButton("Đóng", null)
                .show()
        }
    }
}
