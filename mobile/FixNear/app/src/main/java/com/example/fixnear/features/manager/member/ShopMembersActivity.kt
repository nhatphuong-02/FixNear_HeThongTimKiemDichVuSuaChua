package com.example.fixnear.features.manager.member

import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.network.apiRequest
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.CreamDialogs
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.core.ui.SectionTabs
import com.example.fixnear.data.api.manager.InviteTechnicianRequest
import com.example.fixnear.features.shared.warranty.time
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

/** Danh sách đang cộng tác và lịch sử lời mời tách riêng; API quyết định quyền gửi lời mời. */
class ShopMembersActivity : FeatureScreen() {
    private val api
        get() = RetrofitClient.shopTechnicianApi

    private var shop = 0
    private lateinit var tabs: SectionTabs
    private lateinit var rows: LinearLayout
    private var technicians = emptyList<JsonObject>()
    private var invitations = emptyList<JsonObject>()
    private var techniciansState = "Đang tải kỹ thuật viên…"
    private var invitationsState = "Đang tải lịch sử lời mời…"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shop = intent.getIntExtra("SHOP_ID", 0)
        heading("Kỹ thuật viên & lời mời", "Theo dõi cộng tác và lịch sử lời mời của cửa hàng.")
        tabs = SectionTabs(this, listOf("Kỹ thuật viên", "Lịch sử")) { render() }
        val toolbar = LinearLayout(this)
        action("Mời kỹ thuật viên", toolbar, true) { invite() }.layoutParams =
            LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) }
        action("Làm mới", toolbar) { load() }.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        content.addView(toolbar, spaced())
        rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(rows, spaced())
        if (shop <= 0) {
            state.text = "Vui lòng chọn cửa hàng trước."
            toolbar.visibility = View.GONE
            return
        }
        load()
    }

    private fun token(): String =
        "Bearer " + SessionManager(this).getToken().orEmpty().removePrefix("Bearer ")

    private fun load() {
        if (shop <= 0) return
        lifecycleScope.launch {
            when (val result = apiRequest { api.getTechnicians(token(), shop) }) {
                is ApiResult.Success -> {
                    technicians = memberRows(result.data)
                    techniciansState =
                        if (technicians.isEmpty()) "Chưa có kỹ thuật viên đang cộng tác." else ""
                }
                is ApiResult.Failure -> techniciansState = result.message
            }
            render()
        }
        lifecycleScope.launch {
            when (val result = apiRequest { api.getInvitations(token(), shop) }) {
                is ApiResult.Success -> {
                    invitations = memberRows(result.data)
                    invitationsState = if (invitations.isEmpty()) "Chưa có lời mời nào." else ""
                }
                is ApiResult.Failure -> invitationsState = result.message
            }
            render()
        }
        render()
    }

    private fun render() {
        rows.removeAllViews()
        val history = tabs.selected == 1
        val data = if (history) invitations else technicians
        section(if (history) "Lịch sử lời mời" else "Kỹ thuật viên của cửa hàng", rows)
        val empty = if (history) invitationsState else techniciansState
        if (data.isEmpty()) cardText(card(rows), empty)
        data.forEach { item ->
            val panel = card(rows)
            val name =
                item.memberText("fullName", "technicianName").ifBlank {
                    if (history) "Lời mời hợp tác" else "Chưa cập nhật tên"
                }
            cardText(panel, name, item.memberText("email", "phone"))
            val status =
                if (history)
                    item.memberText("statusName").ifBlank {
                        invitationStatusLabel(item.memberText("status"))
                    }
                else "Đang cộng tác"
            panel.addView(label(status, 13f, true, false), spaced())
            val date = item.memberText(if (history) "expiresAt" else "joinedAt")
            if (date.isNotBlank())
                panel.addView(
                    label(
                        (if (history) "Hạn phản hồi: " else "Tham gia: ") + time(date),
                        12f,
                        light = false,
                    ),
                    spaced(),
                )
        }
    }

    private fun invite() {
        if (shop <= 0) return
        val builder = CreamDialogs.builder(this)
        val box =
            LinearLayout(builder.context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(8), dp(20), dp(12))
            }
        val email =
            EditText(builder.context).apply {
                hint = "Email kỹ thuật viên"
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                isSingleLine = true
            }
        box.addView(email)
        val dialog =
            builder
                .setTitle("Mời kỹ thuật viên")
                .setMessage(
                    "Gửi lời mời tới tài khoản kỹ thuật viên đã đăng ký. Bạn có thể theo dõi phản hồi trong tab Lịch sử."
                )
                .setView(box)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Gửi lời mời", null)
                .create()
        dialog.setOnShowListener {
            dialog.getButton(-1).setOnClickListener {
                val value = email.text.toString().trim()
                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(value).matches()) {
                    email.error = "Nhập email hợp lệ"
                    return@setOnClickListener
                }
                request({ api.inviteTechnician(token(), shop, InviteTechnicianRequest(value)) }) {
                    dialog.dismiss()
                    message("Đã gửi lời mời.")
                    tabs.select(1)
                    load()
                }
            }
        }
        dialog.show()
    }
}
