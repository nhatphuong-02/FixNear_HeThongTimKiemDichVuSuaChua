package com.example.fixnear.features.shared.account

import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.fixnear.core.network.ApiConfig
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.profile.PersonalProfile
import com.example.fixnear.features.auth.login.LoginActivity
import kotlinx.coroutines.launch

/** Hồ sơ dùng chung. Các lối thoát và tiện ích vẫn dùng được khi mạng tải hồ sơ thất bại. */
open class AccountCenterActivity : FeatureScreen() {
    private lateinit var hero: LinearLayout
    private var managerTools: LinearLayout? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading("Tài khoản của bạn", "Thông tin cá nhân, bảo mật và những tiện ích cần thiết.")
        useActorNavigation()
        hero = card()
        updateHero(null)
        action("Xem và cập nhật thông tin  →", primary = true) {
            startActivity(Intent(this, PersonalInfoActivity::class.java))
        }
        fun link(title: String, destination: Class<*>) {
            action("$title  →") { startActivity(Intent(this, destination)) }
        }
        section("Tài khoản & bảo mật")
        link("Mật khẩu, email và số điện thoại", AccountSecurityActivity::class.java)
        when (SessionManager(this).getRoleType()) {
            1 -> {
                link("Địa chỉ nhận dịch vụ", CustomerAddressesActivity::class.java)
                link(
                    "Đánh giá của tôi",
                    com.example.fixnear.features.customer.review.MyReviewsActivity::class.java,
                )
            }
            3 -> {
                link(
                    "Hồ sơ chuyên môn",
                    com.example.fixnear.features.technician.profile
                            .TechnicianProfessionalProfileActivity::class
                        .java,
                )
                link(
                    "Cửa hàng đang làm việc",
                    com.example.fixnear.features.technician.shop.TechnicianMyShopsActivity::class
                        .java,
                )
                link(
                    "Lời mời hợp tác",
                    com.example.fixnear.features.technician.invitation
                            .TechnicianInvitationsActivity::class
                        .java,
                )
            }
        }
        when (SessionManager(this).getRoleType()) {
            2 -> {
                managerTools = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                content.addView(managerTools)
            }
            3 ->
                link(
                    "Hồ sơ xác minh & yêu cầu",
                    com.example.fixnear.features.partner.requests.PartnerRequestsActivity::class
                        .java,
                )
        }
        section("Dịch vụ & hỗ trợ")
        if (SessionManager(this).getRoleType() == 2)
            link(
                "Tin nhắn",
                com.example.fixnear.features.customer.chat.CustomerConversationsActivity::class.java,
            )
        link(
            "Thông báo & cập nhật",
            com.example.fixnear.features.shared.notification.NotificationCenterActivity::class.java,
        )
        link(
            "Cài đặt thông báo nền",
            com.example.fixnear.features.shared.notification.PushSettingsActivity::class.java,
        )
        link(
            "Tất cả chức năng theo vai trò",
            com.example.fixnear.features.shared.operations.RoleFunctionsActivity::class.java,
        )
        link(
            "Trợ lý FixNear",
            com.example.fixnear.features.shared.assistant.AssistantActivity::class.java,
        )
        if (SessionManager(this).getRoleType() != 2)
            link(
                "Bảo hành & lịch hẹn",
                com.example.fixnear.features.shared.warranty.WarrantyCenterActivity::class.java,
            )

        action("Đăng xuất", primary = true) {
            com.example.fixnear.core.ui.CreamDialogs.builder(this)
                .setTitle("Đăng xuất tài khoản?")
                .setMessage("Bạn có thể đăng nhập lại để tiếp tục công việc.")
                .setNegativeButton("Ở lại", null)
                .setPositiveButton("Đăng xuất") { _, _ ->
                    val session = SessionManager(this)
                    val refresh = session.getRefreshToken()
                    lifecycleScope.launch {
                        try {
                            com.example.fixnear.core.push.PushCoordinator.detach(
                                this@AccountCenterActivity
                            )
                            if (refresh != null)
                                RetrofitClient.authApi.logout(
                                    com.example.fixnear.data.api.auth.RefreshInput(refresh)
                                )
                        } catch (error: kotlinx.coroutines.CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            /* Vẫn xóa phiên cục bộ nếu mất mạng. */
                        } finally {
                            session.clearSession()
                            startActivity(
                                Intent(this@AccountCenterActivity, LoginActivity::class.java)
                                    .addFlags(
                                        Intent.FLAG_ACTIVITY_NEW_TASK or
                                            Intent.FLAG_ACTIVITY_CLEAR_TASK
                                    )
                            )
                        }
                    }
                }
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun chooseShop(target: Class<*>) {
        val token = SessionManager(this).getToken() ?: return
        loadOptions({
            RetrofitClient.shopApi.getMyShops("Bearer " + token.removePrefix("Bearer "))
        }) { response ->
            val shops = response.data.orEmpty()
            if (shops.isEmpty()) {
                message("Chưa có cửa hàng được phép thao tác.")
                return@loadOptions
            }
            fun open(index: Int) {
                startActivity(
                    Intent(this, target)
                        .putExtra("SHOP_ID", shops[index].shopId)
                        .putExtra("SHOP_NAME", shops[index].shopName)
                )
            }
            if (shops.size == 1) open(0)
            else
                com.example.fixnear.core.ui.CreamDialogs.builder(this)
                    .setTitle("Chọn cửa hàng")
                    .setItems(shops.map { it.shopName }.toTypedArray()) { _, i -> open(i) }
                    .show()
        }
    }

    private fun load() {
        request({ RetrofitClient.profileApi.me() }) {
            updateHero(it)
            renderManagerTools(it)
        }
    }

    private fun renderManagerTools(profile: PersonalProfile) {
        SessionManager(this).cachePartner(profile.isPartner)
        val panel = managerTools ?: return
        panel.removeAllViews()
        if (profile.isPartner) return
        section("Vận hành cửa hàng", panel)
        listOf(
                "Kỹ thuật viên & lời mời hợp tác" to
                    com.example.fixnear.features.manager.member.ShopMembersActivity::class.java,
                "Dịch vụ & bảng giá" to
                    com.example.fixnear.features.manager.service.ShopServicesActivity::class.java,
                "Hạng mục & linh kiện" to
                    com.example.fixnear.features.shared.operations.ShopCatalogActivity::class.java,
                "Cấu hình bảo hành" to
                    com.example.fixnear.features.shared.warranty.WarrantyPoliciesActivity::class
                        .java,
            )
            .forEach { (title, target) -> action(title, panel) { chooseShop(target) } }
    }

    private fun updateHero(profile: PersonalProfile?) {
        hero.removeAllViews()
        val name = profile?.fullName ?: SessionManager(this).getFullName() ?: "Tài khoản FixNear"
        val path = profile?.avatarUrl
        if (!path.isNullOrBlank())
            hero.addView(
                ImageView(this).apply {
                    contentDescription = "Ảnh đại diện"
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    Glide.with(this@AccountCenterActivity)
                        .load(
                            if (path.startsWith("https://") || path.startsWith("http://")) path
                            else ApiConfig.BASE_URL.trimEnd('/') + path
                        )
                        .circleCrop()
                        .into(this)
                },
                LinearLayout.LayoutParams(dp(72), dp(72)),
            )
        cardText(
            hero,
            name,
            if (profile != null)
                "${profile.email ?: "Chưa có email"}\n${profile.phone ?: "Chưa có số điện thoại"}"
            else "\nThông tin tài khoản đã lưu trên thiết bị. Kết nối để cập nhật hồ sơ.",
        )
    }
}
