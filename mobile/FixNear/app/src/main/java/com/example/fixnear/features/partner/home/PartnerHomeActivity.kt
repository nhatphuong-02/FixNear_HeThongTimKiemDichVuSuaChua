package com.example.fixnear.features.partner.home

import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.data.repository.partner.PartnerRepository
import com.example.fixnear.features.manager.shop.ShopProfileActivity
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

/** Trang sở hữu cửa hàng. Quyền thực hiện từng thao tác luôn được backend kiểm tra. */
class PartnerHomeActivity : com.example.fixnear.core.ui.FeatureScreen() {
    private val repository by lazy { PartnerRepository(RetrofitClient.partnerApi) }
    private lateinit var ownedRows: LinearLayout
    private lateinit var status: TextView
    private var page = 1
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading(
            "Không gian chủ cửa hàng",
            "Theo dõi cửa hàng, hồ sơ xác minh và các yêu cầu sở hữu.",
        )
        com.example.fixnear.core.session.SessionManager(this).cachePartner(true)
        useActorNavigation(partner = true)
        notificationShortcut()
        val shortcuts = LinearLayout(this)
        action("Trợ lý", shortcuts) {
                startActivity(
                    Intent(
                        this,
                        com.example.fixnear.features.shared.assistant.AssistantActivity::class.java,
                    )
                )
            }
            .layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) }
        action("Tất cả", shortcuts) {
                startActivity(
                    Intent(
                        this,
                        com.example.fixnear.features.shared.operations.RoleFunctionsActivity::class
                            .java,
                    )
                )
            }
            .layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        // Same outlined quick links as customer home, without unscoped warranty.
        for (i in 0 until shortcuts.childCount) {
            (shortcuts.getChildAt(i) as? com.google.android.material.button.MaterialButton)?.apply {
                textSize = 13f
                maxLines = 1
                cornerRadius = dp(18)
                strokeWidth = dp(1)
                strokeColor =
                    android.content.res.ColorStateList.valueOf(
                        getColor(com.example.fixnear.R.color.accent_brown)
                    )
                backgroundTintList =
                    android.content.res.ColorStateList.valueOf(
                        getColor(com.example.fixnear.R.color.background_dark_secondary)
                    )
                setTextColor(getColor(com.example.fixnear.R.color.text_primary_dark))
                layoutParams = layoutParams.apply { height = dp(56) }
            }
        }
        content.addView(shortcuts, spaced())
        val intro = card()
        cardText(
            intro,
            "Phát triển cửa hàng của bạn",
            "Đăng ký cửa hàng mới và hoàn thiện hồ sơ để được xác minh.",
        )
        action("Đăng ký cửa hàng mới", intro, true) {
            com.example.fixnear.features.partner.shop.PartnerShopForm(this) { load() }.show()
        }
        ownedRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(ownedRows, spaced())
        refreshOnReturn = { load() }
        load()
    }

    private fun heading() {
        ownedRows.removeAllViews()
        text("Cửa hàng đang sở hữu", 19f)
        status = text("Đang tải cửa hàng…", 15f)
    }

    private fun load() {
        if (busy) return
        busy = true
        heading()
        lifecycleScope.launch {
            try {
                when (val result = repository.shops(page)) {
                    is ApiResult.Failure -> {
                        status.text = result.message
                        button("Thử lại") { load() }
                    }
                    is ApiResult.Success -> {
                        val items = result.data.getAsJsonArray("items")
                        status.text =
                            if (items == null || items.size() == 0)
                                "Bạn chưa có cửa hàng trong trang này."
                            else "Trang $page"
                        items?.forEach { shopCard(it.asJsonObject) }
                        if (page > 1)
                            button("Trang trước") {
                                page--
                                load()
                            }
                        if (page < (result.data.get("totalPages")?.asInt ?: 1))
                            button("Trang tiếp") {
                                page++
                                load()
                            }
                    }
                }
            } finally {
                busy = false
            }
        }
    }

    private fun shopCard(shop: JsonObject) {
        val id = shop.get("shopId")?.asInt ?: return
        val name = shop.get("shopName")?.asString.orEmpty()
        val card =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(16), dp(20), dp(20))
                background =
                    android.graphics.drawable.GradientDrawable().apply {
                        setColor(0xFFFFF8F1.toInt())
                        cornerRadius = dp(24).toFloat()
                    }
            }
        ownedRows.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20) })
        text(name, 22f, card)
        text(shop.get("addressLine")?.takeUnless { it.isJsonNull }?.asString.orEmpty(), 14f, card)
        text(
            if (shop.get("isVerified")?.asBoolean == true) "Đã xác minh" else "Chưa xác minh",
            14f,
            card,
        )
        val actions =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                visibility = android.view.View.GONE
            }
        button("Quản lý và hồ sơ cửa hàng", card) {
            actions.visibility =
                if (actions.visibility == android.view.View.VISIBLE) android.view.View.GONE
                else android.view.View.VISIBLE
        }
        card.addView(actions)
        button("Quản lý cửa hàng", actions) {
            startActivity(
                Intent(this, ShopProfileActivity::class.java)
                    .putExtra("SHOP_ID", id)
                    .putExtra("SHOP_ROLE", 1)
            )
        }
        button("Thêm quản lý cửa hàng", actions) {
            com.example.fixnear.features.partner.member.PartnerManagerForm(this, id).show()
        }
        val openRequest = shop.get("openRequestId")?.takeUnless { it.isJsonNull }?.asInt
        if (shop.get("isVerified")?.asBoolean != true && shop.get("status")?.asInt == 4) {
            button("Sửa hồ sơ đăng ký", actions) {
                com.example.fixnear.features.partner.shop
                    .PartnerShopForm(this, id) { load() }
                    .show()
            }
        }
        button(
            if (openRequest != null) "Tiếp tục hồ sơ đang xử lý" else "Gửi yêu cầu xác minh",
            actions,
        ) {
            if (openRequest != null) {
                startActivity(
                    Intent(
                            this,
                            com.example.fixnear.features.partner.requests
                                    .PartnerRequestsActivity::class
                                .java,
                        )
                        .putExtra("REQUEST_ID", openRequest)
                )
            } else confirm("Gửi hồ sơ xác minh cho $name?") { mutate { repository.verify(id) } }
        }
        button("Thay đổi hoạt động", actions) {
            com.example.fixnear.core.ui.CreamDialogs.builder(this)
                .setTitle(name)
                .setItems(arrayOf("Hoạt động", "Tạm ngừng")) { _, index ->
                    confirm("Xác nhận thay đổi hoạt động cửa hàng?") {
                        mutate { repository.operational(id, index == 0) }
                    }
                }
                .show()
        }
        button("Chuyển nhượng / đóng cửa hàng", actions) {
            com.example.fixnear.core.ui.CreamDialogs.builder(this)
                .setTitle("Quyền sở hữu")
                .setItems(arrayOf("Yêu cầu chuyển nhượng", "Yêu cầu đóng cửa hàng")) { _, index ->
                    val form =
                        LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(dp(24), 0, dp(24), 0)
                        }
                    val email =
                        EditText(this).apply {
                            hint = "Email người nhận"
                            inputType = 33
                        }
                    val reason =
                        EditText(this).apply {
                            hint = "Lý do yêu cầu"
                            minLines = 2
                        }
                    if (index == 0) form.addView(email)
                    form.addView(reason)
                    val dialog =
                        com.example.fixnear.core.ui.CreamDialogs.builder(this)
                            .setTitle("Tạo yêu cầu")
                            .setView(form)
                            .setNegativeButton("Hủy", null)
                            .setPositiveButton("Gửi yêu cầu", null)
                            .create()
                    dialog.setOnShowListener {
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                            val note = reason.text.toString().trim()
                            if (note.isBlank()) {
                                reason.error = "Vui lòng nhập lý do"
                                return@setOnClickListener
                            }
                            if (
                                index == 0 &&
                                    !android.util.Patterns.EMAIL_ADDRESS.matcher(
                                            email.text.toString().trim()
                                        )
                                        .matches()
                            ) {
                                email.error = "Email chưa hợp lệ"
                                return@setOnClickListener
                            }
                            dialog.dismiss()
                            mutate {
                                if (index == 0)
                                    repository.transfer(id, email.text.toString().trim(), note)
                                else repository.close(id, note)
                            }
                        }
                    }
                    dialog.show()
                }
                .show()
        }
    }

    private fun requests() {
        startActivity(
            Intent(
                this,
                com.example.fixnear.features.partner.requests.PartnerRequestsActivity::class.java,
            )
        )
    }

    private fun mutate(action: suspend () -> ApiResult<JsonObject>) {
        if (busy) return
        busy = true
        lifecycleScope.launch {
            var refresh = false
            try {
                when (val result = action()) {
                    is ApiResult.Failure -> {
                        status.text = result.message
                        Toast.makeText(this@PartnerHomeActivity, result.message, Toast.LENGTH_LONG)
                            .show()
                    }
                    is ApiResult.Success -> {
                        refresh = true
                        Toast.makeText(
                                this@PartnerHomeActivity,
                                "Đã cập nhật yêu cầu",
                                Toast.LENGTH_LONG,
                            )
                            .show()
                    }
                }
            } finally {
                busy = false
            }
            if (refresh) load()
        }
    }

    private fun confirm(message: String, action: () -> Unit) {
        com.example.fixnear.core.ui.CreamDialogs.builder(this)
            .setTitle("Xác nhận thao tác")
            .setMessage(message)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xác nhận") { _, _ -> action() }
            .show()
    }

    private fun showAccount() {
        startActivity(
            Intent(
                this,
                com.example.fixnear.features.shared.account.AccountCenterActivity::class.java,
            )
        )
    }

    private fun text(value: String, size: Float, container: LinearLayout = ownedRows) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(if (container === ownedRows) 0xFFFFF4EA.toInt() else 0xFF251A14.toInt())
            setPadding(0, dp(10), 0, dp(8))
            container.addView(this)
        }

    private fun button(label: String, container: LinearLayout = ownedRows, action: () -> Unit) {
        this.action(label, container, primary = true, onClick = action)
    }
}
