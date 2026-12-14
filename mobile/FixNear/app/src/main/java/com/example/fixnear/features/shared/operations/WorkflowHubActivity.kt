package com.example.fixnear.features.shared.operations

import android.content.Intent
import android.os.Bundle
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.FeatureScreen

/** Danh mục chức năng rõ theo vai trò, không buộc người dùng đoán nút nằm ở trang nào. */
class WorkflowHubActivity : FeatureScreen() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useActorNavigation()
        heading("Các cửa hàng của bạn", "Chọn cửa hàng để theo dõi và vận hành dịch vụ.")
        val role = SessionManager(this).getRoleType()
        if (role != 2) heading("Không gian làm việc", "Các chức năng theo công việc của bạn.")
        fun link(title: String, destination: Class<*>) {
            action("$title  →") { startActivity(Intent(this, destination)) }
        }
        if (role != 2) {
            section("Hồ sơ & hỗ trợ")
            link(
                "Thông tin tài khoản",
                com.example.fixnear.features.shared.account.AccountCenterActivity::class.java,
            )
            link(
                "Trợ lý FixNear",
                com.example.fixnear.features.shared.assistant.AssistantActivity::class.java,
            )
            link(
                "Bảo hành & lịch hẹn",
                com.example.fixnear.features.shared.warranty.WarrantyCenterActivity::class.java,
            )
        }
        if (role == 1) {
            section("Dịch vụ của bạn")
            link(
                "Chẩn đoán & gợi ý dịch vụ",
                com.example.fixnear.features.shared.assistant.DiagnosisActivity::class.java,
            )
            link(
                "Tìm dịch vụ",
                com.example.fixnear.features.customer.catalog.CustomerCatalogActivity::class.java,
            )
            link(
                "Yêu cầu, báo giá & hóa đơn",
                com.example.fixnear.features.customer.repair.CustomerRepairRequestsActivity::class
                    .java,
            )
            link(
                "Lịch sửa chữa sắp tới",
                com.example.fixnear.features.customer.schedule
                        .CustomerUpcomingSchedulesActivity::class
                    .java,
            )
            link(
                "Hội thoại với cửa hàng",
                com.example.fixnear.features.customer.chat.CustomerConversationsActivity::class.java,
            )
            link("Khiếu nại & phản hồi", ComplaintsActivity::class.java)
        } else if (role == 2) {
            state.addTextChangedListener(
                object : android.text.TextWatcher {
                    override fun beforeTextChanged(
                        s: CharSequence?,
                        start: Int,
                        count: Int,
                        after: Int,
                    ) = Unit

                    override fun onTextChanged(
                        s: CharSequence?,
                        start: Int,
                        before: Int,
                        count: Int,
                    ) {
                        state.visibility =
                            if (s.isNullOrBlank()) android.view.View.GONE
                            else android.view.View.VISIBLE
                    }

                    override fun afterTextChanged(s: android.text.Editable?) = Unit
                }
            )
            val keyword = field("Tìm cửa hàng theo tên")
            val rows =
                android.widget.LinearLayout(this).apply {
                    orientation = android.widget.LinearLayout.VERTICAL
                }
            fun load() {
                request({
                    RetrofitClient.assistantApi.context(
                        keyword.text.toString().trim().takeIf { it.isNotBlank() }
                    )
                }) { ctx ->
                    rows.removeAllViews()
                    ctx.shops.forEach { s ->
                        val panel = card(rows)
                        cardText(
                            panel,
                            s.shopName,
                            "Công việc, dịch vụ, cấu hình và tài chính cửa hàng.",
                        )
                        action("Mở không gian cửa hàng", panel, true) {
                            startActivity(
                                Intent(this, ShopWorkspaceActivity::class.java)
                                    .putExtra("SHOP_ID", s.shopId)
                                    .putExtra("SHOP_NAME", s.shopName)
                            )
                        }
                    }
                    if (ctx.shops.isEmpty())
                        state.text = "Chưa có cửa hàng phù hợp trong phạm vi được phép."
                    if (ctx.hasMore) state.text = "Có thêm cửa hàng. Nhập tên để thu hẹp danh sách."
                }
            }
            action("Tìm cửa hàng") { load() }
            content.addView(rows)
            load()
        } else if (role == 3) {
            section("Công việc kỹ thuật")
            link(
                "Danh sách công việc",
                com.example.fixnear.features.technician.assignment.AssignmentActivity::class.java,
            )
            link(
                "Lịch sửa chữa",
                com.example.fixnear.features.technician.schedule.TechnicianScheduleActivity::class
                    .java,
            )
            link(
                "Hội thoại",
                com.example.fixnear.features.customer.chat.CustomerConversationsActivity::class.java,
            )
            link(
                "Cửa hàng đang làm việc",
                com.example.fixnear.features.technician.shop.TechnicianMyShopsActivity::class.java,
            )
            link(
                "Lời mời hợp tác",
                com.example.fixnear.features.technician.invitation
                        .TechnicianInvitationsActivity::class
                    .java,
            )
            link(
                "Đánh giá từ khách hàng",
                com.example.fixnear.features.technician.review.TechnicianReviewsActivity::class.java,
            )
        }
    }
}

class ShopWorkspaceActivity : FeatureScreen() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shop = intent.getIntExtra("SHOP_ID", 0)
        heading(
            intent.getStringExtra("SHOP_NAME") ?: "Cửa hàng",
            "Điều phối, vận hành và tài chính trong cùng không gian.",
        )
        fun link(title: String, destination: Class<*>, mode: String? = null) {
            action("$title  →") {
                startActivity(
                    Intent(this, destination)
                        .putExtra("SHOP_ID", shop)
                        .putExtra("SHOP_NAME", intent.getStringExtra("SHOP_NAME"))
                        .putExtra("mode", mode)
                )
            }
        }
        if (SessionManager(this).getIsPartner())
            action("Mở bảng điều hành quản lý", primary = true) {
                startActivity(
                    Intent(
                            this,
                            com.example.fixnear.features.manager.home.ManagerHomeActivity::class
                                .java,
                        )
                        .putExtra("SHOP_ID", shop)
                        .putExtra("FROM_PARTNER", true)
                )
            }
        section("Điều phối & chăm sóc khách hàng")
        link(
            "Yêu cầu sửa chữa",
            com.example.fixnear.features.manager.repair.ManagerRepairRequestsActivity::class.java,
        )
        link(
            "Lịch sửa chữa",
            com.example.fixnear.features.manager.schedule.ManagerSchedulesActivity::class.java,
        )
        link(
            "Hội thoại khách hàng",
            com.example.fixnear.features.manager.chat.ManagerChatListActivity::class.java,
        )
        link(
            "Cấu hình bảo hành",
            com.example.fixnear.features.shared.warranty.WarrantyPoliciesActivity::class.java,
        )
        link("Khiếu nại", ComplaintsActivity::class.java)
        section("Vận hành cửa hàng")
        link(
            "Hồ sơ cửa hàng",
            com.example.fixnear.features.manager.shop.ShopProfileActivity::class.java,
        )
        link(
            "Kỹ thuật viên & lời mời",
            com.example.fixnear.features.manager.member.ShopMembersActivity::class.java,
        )
        link(
            "Dịch vụ & bảng giá",
            com.example.fixnear.features.manager.service.ShopServicesActivity::class.java,
        )
        link("Đề xuất danh mục", CatalogProposalsActivity::class.java)
        link("Hạng mục & linh kiện", ShopCatalogActivity::class.java)
        section("Tài chính")
        link("Doanh thu", StoreFinanceActivity::class.java)
        link("Phí di chuyển", StoreFinanceActivity::class.java, "fee")
        link("Đối soát phí nền tảng", StoreFinanceActivity::class.java, "settlements")
        request({ RetrofitClient.profileApi.me() }) {
            if (it.isPartner) link("Tài khoản nhận tiền", StoreFinanceActivity::class.java, "bank")
        }
    }
}
