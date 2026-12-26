package com.example.fixnear.features.shared.notification

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.core.ui.showRecycler
import com.example.fixnear.data.dto.assistant.AssistantRecord
import com.example.fixnear.data.dto.notification.NotificationDetail
import com.example.fixnear.features.customer.notification.CustomerNotificationAdapter
import com.example.fixnear.features.shared.assistant.openAssistantRecord

/** Cùng hộp thông báo cho customer, manager, partner và technician. */
open class NotificationCenterActivity : FeatureScreen() {
    private val api
        get() = RetrofitClient.customerNotificationsApi

    private fun token() =
        "Bearer " + SessionManager(this).getToken().orEmpty().removePrefix("Bearer ")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading("Thông báo", "Cập nhật công việc, lịch hẹn và hoạt động tài khoản.")
        val id = intent.getIntExtra("notificationId", 0)
        if (id > 0) {
            val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            content.addView(rows)
            fun load() {
                request({ RetrofitClient.pushApi.notification(id) }) { n ->
                    rows.removeAllViews()
                    cardText(card(rows), n.title ?: "FixNear", n.body.orEmpty())
                    if (n.refId != null) action("Mở hồ sơ liên quan", rows, true) { openRelated(n) }
                    command({ api.markRead(token(), id) }) {}
                }
            }
            action("Tải lại thông báo") { load() }
            action("Tất cả thông báo") {
                startActivity(Intent(this, NotificationCenterActivity::class.java))
            }
            load()
            return
        }
        val filter = selector("Trạng thái", listOf("Tất cả", "Chưa đọc", "Đã đọc"))
        var page = 1
        var applied = -1
        var hasMore = false
        val adapter = CustomerNotificationAdapter { notification ->
            startActivity(
                Intent(this, NotificationCenterActivity::class.java)
                    .putExtra("notificationId", notification.userNotificationId)
            )
        }
        lateinit var nextPage: android.view.View
        fun load(requested: Int) {
            val selected = filter.selectedItemPosition
            val next = if (selected == applied) requested else 1
            request({
                api.list(
                    token(),
                    next,
                    20,
                    when (selected) {
                        1 -> false
                        2 -> true
                        else -> null
                    },
                )
            }) { result ->
                if (next == 1) adapter.replace(result.data) else adapter.append(result.data)
                page = next
                applied = selected
                hasMore = page < result.totalPages
                nextPage.visibility =
                    if (hasMore) android.view.View.VISIBLE else android.view.View.GONE
                state.text =
                    if (result.total == 0) "Bạn chưa có thông báo phù hợp."
                    else "${result.total} thông báo"
            }
        }
        action("Áp dụng & tải lại") { load(1) }
        action("Đánh dấu tất cả đã đọc") { command({ api.markAllRead(token()) }) { load(1) } }
        action("Cài đặt thông báo nền") {
            startActivity(Intent(this, PushSettingsActivity::class.java))
        }
        nextPage = action("Trang tiếp theo") { if (hasMore) load(page + 1) }
        nextPage.visibility = android.view.View.GONE
        showRecycler(adapter, nextPage)
        refreshOnReturn = { load(1) }
        load(1)
    }

    private fun openRelated(n: NotificationDetail) {
        val role = SessionManager(this).getRoleType()
        val id = n.refId ?: return
        val type =
            when (n.refType) {
                2,
                3,
                4 -> "repairRequest"
                5 -> "quote"
                6,
                7 -> "invoice"
                9 -> "warranty"
                10 -> "warrantyRequest"
                11 -> "shop"
                else -> null
            }
        if (role == 3 && n.refType in listOf(2, 3, 4, 6, 7) && n.assignmentId != null) {
            startActivity(
                Intent(
                        this,
                        com.example.fixnear.features.technician.assignment
                                .AssignmentDetailActivity::class
                            .java,
                    )
                    .putExtra("assignmentId", n.assignmentId)
            )
            return
        }
        if (role == 3 && n.refType in listOf(2, 3, 4, 6, 7)) {
            startActivity(
                Intent(
                    this,
                    com.example.fixnear.features.shared.operations.WorkflowHubActivity::class.java,
                )
            )
            return
        }
        if (role == 3 && n.refType == 11) {
            startActivity(
                Intent(
                    this,
                    com.example.fixnear.features.technician.shop.TechnicianMyShopsActivity::class
                        .java,
                )
            )
            return
        }
        if (n.refType == 8) {
            if (role == 3)
                startActivity(
                    Intent(
                        this,
                        com.example.fixnear.features.technician.review
                                .TechnicianReviewsActivity::class
                            .java,
                    )
                )
            else if (n.shopId != null)
                startActivity(
                    Intent(
                            this,
                            com.example.fixnear.features.customer.shop.ShopReviewsActivity::class
                                .java,
                        )
                        .putExtra("SHOP_ID", n.shopId)
                )
            return
        }
        if (n.refType == 1) {
            startActivity(
                Intent(
                    this,
                    com.example.fixnear.features.technician.invitation
                            .TechnicianInvitationsActivity::class
                        .java,
                )
            )
            return
        }
        if (n.refType == 12) {
            startActivity(
                Intent(
                    this,
                    com.example.fixnear.features.customer.chat.CustomerConversationsActivity::class
                        .java,
                )
            )
            return
        }
        if (type != null && !(role == 2 && type == "repairRequest" && n.shopId == null))
            openAssistantRecord(
                AssistantRecord(
                    id,
                    n.title.orEmpty(),
                    null,
                    null,
                    type,
                    if (type == "repairRequest") n.repairRequestId ?: id else id,
                    n.shopId,
                    n.repairRequestId ?: 0,
                )
            )
        else
            startActivity(
                Intent(
                    this,
                    com.example.fixnear.features.shared.operations.WorkflowHubActivity::class.java,
                )
            )
    }
}
