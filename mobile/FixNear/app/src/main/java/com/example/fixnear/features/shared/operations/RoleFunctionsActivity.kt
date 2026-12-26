package com.example.fixnear.features.shared.operations

import android.content.Intent
import android.os.Bundle
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.FeatureScreen

/** Lối vào tất cả nghiệp vụ; giữ phạm vi cửa hàng của người dùng khi điều hướng. */
class RoleFunctionsActivity : FeatureScreen() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useActorNavigation()
        heading("Tất cả chức năng", "Chọn công việc bạn muốn thực hiện.")
        val session = SessionManager(this)
        val shop = intent.getIntExtra("SHOP_ID", 0)
        fun link(title: String, destination: Class<*>, mode: String? = null) {
            action(title) {
                startActivity(
                    Intent(this, destination)
                        .putExtra("SHOP_ID", shop)
                        .putExtra("SHOP_NAME", intent.getStringExtra("SHOP_NAME"))
                        .putExtra("mode", mode)
                )
            }
        }
        when (session.getRoleType()) {
            1 -> {
                link(
                    "Tìm dịch vụ",
                    com.example.fixnear.features.customer.catalog.CustomerCatalogActivity::class
                        .java,
                )
                link(
                    "Yêu cầu, báo giá & hóa đơn",
                    com.example.fixnear.features.customer.repair
                            .CustomerRepairRequestsActivity::class
                        .java,
                )
                link(
                    "Lịch hẹn",
                    com.example.fixnear.features.customer.schedule
                            .CustomerUpcomingSchedulesActivity::class
                        .java,
                )
                link(
                    "Bảo hành & hậu mãi",
                    com.example.fixnear.features.shared.warranty.WarrantyCenterActivity::class.java,
                )
                link(
                    "Đánh giá của tôi",
                    com.example.fixnear.features.customer.review.MyReviewsActivity::class.java,
                )
                link("Khiếu nại", ComplaintsActivity::class.java)
            }
            2 -> {
                if (session.getIsPartner()) {
                    link("Các cửa hàng của bạn", WorkflowHubActivity::class.java)
                    link(
                        "Hồ sơ & yêu cầu",
                        com.example.fixnear.features.partner.requests.PartnerRequestsActivity::class
                            .java,
                    )
                } else if (shop > 0) {
                    link("Vận hành cửa hàng", ShopWorkspaceActivity::class.java)
                    link(
                        "Yêu cầu sửa chữa",
                        com.example.fixnear.features.manager.repair
                                .ManagerRepairRequestsActivity::class
                            .java,
                    )
                    link(
                        "Lịch sửa chữa",
                        com.example.fixnear.features.manager.schedule
                                .ManagerSchedulesActivity::class
                            .java,
                    )
                    link(
                        "Dịch vụ & bảng giá",
                        com.example.fixnear.features.manager.service.ShopServicesActivity::class
                            .java,
                    )
                    link(
                        "Kỹ thuật viên & lời mời",
                        com.example.fixnear.features.manager.member.ShopMembersActivity::class.java,
                    )
                    link("Hạng mục & linh kiện", ShopCatalogActivity::class.java)
                    link("Đề xuất danh mục", CatalogProposalsActivity::class.java)
                    link(
                        "Hồ sơ cửa hàng",
                        com.example.fixnear.features.manager.shop.ShopProfileActivity::class.java,
                    )
                    link(
                        "Hội thoại khách hàng",
                        com.example.fixnear.features.manager.chat.ManagerChatListActivity::class
                            .java,
                    )
                    link("Khiếu nại", ComplaintsActivity::class.java)
                    link("Doanh thu", StoreFinanceActivity::class.java)
                    link("Phí di chuyển", StoreFinanceActivity::class.java, "fee")
                    link("Đối soát phí nền tảng", StoreFinanceActivity::class.java, "settlements")
                    link(
                        "Cấu hình bảo hành",
                        com.example.fixnear.features.shared.warranty.WarrantyPoliciesActivity::class
                            .java,
                    )
                } else link("Chọn cửa hàng để vận hành", WorkflowHubActivity::class.java)
            }
            3 -> {
                link(
                    "Công việc",
                    com.example.fixnear.features.technician.assignment.AssignmentActivity::class
                        .java,
                )
                link(
                    "Lịch hẹn",
                    com.example.fixnear.features.technician.schedule
                            .TechnicianScheduleActivity::class
                        .java,
                )
                link(
                    "Đánh giá",
                    com.example.fixnear.features.technician.review.TechnicianReviewsActivity::class
                        .java,
                )
                link(
                    "Hồ sơ chuyên môn",
                    com.example.fixnear.features.technician.profile
                            .TechnicianProfessionalProfileActivity::class
                        .java,
                )
                link(
                    "Lời mời hợp tác",
                    com.example.fixnear.features.technician.invitation
                            .TechnicianInvitationsActivity::class
                        .java,
                )
                link(
                    "Hồ sơ xác minh",
                    com.example.fixnear.features.partner.requests.PartnerRequestsActivity::class
                        .java,
                )
            }
        }
        section("Tài khoản & hỗ trợ")
        link(
            "Tin nhắn",
            com.example.fixnear.features.customer.chat.CustomerConversationsActivity::class.java,
        )
        link(
            "Thông báo",
            com.example.fixnear.features.shared.notification.NotificationCenterActivity::class.java,
        )
        link("Trợ lý", com.example.fixnear.features.shared.assistant.AssistantActivity::class.java)
        link(
            "Tài khoản",
            com.example.fixnear.features.shared.account.AccountCenterActivity::class.java,
        )
    }
}
