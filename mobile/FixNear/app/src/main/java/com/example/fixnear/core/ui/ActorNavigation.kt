package com.example.fixnear.core.ui

import android.content.Intent
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.R
import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.network.apiRequest
import com.example.fixnear.core.session.SessionManager
import kotlinx.coroutines.launch

/** Tab gốc giống từng actor. Màn cần cửa hàng dùng bộ chọn tên, không yêu cầu nhập ID. */
object ActorNavigation {
    private data class Tab(
        val title: String,
        val icon: Int,
        val target: Class<*>,
        val needsShop: Boolean = false,
    )

    fun attach(screen: AppCompatActivity, root: LinearLayout, partnerOverride: Boolean? = null) {
        if ((0 until root.childCount).any { root.getChildAt(it).id == R.id.bottomNavigation })
            return
        val bar =
            LinearLayout(screen).apply {
                id = R.id.bottomNavigation
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(screen.getColor(R.color.input_background))
            }
        root.addView(bar, LinearLayout.LayoutParams(-1, -2))
        val role = SessionManager(screen).getRoleType()
        fun render(partner: Boolean) {
            val account =
                Tab(
                    "Tài khoản",
                    R.drawable.ic_tech_account,
                    com.example.fixnear.features.shared.account.AccountCenterActivity::class.java,
                )
            val tabs =
                when {
                    role == 1 ->
                        listOf(
                            Tab(
                                "Trang chủ",
                                R.drawable.fn_ic_home,
                                com.example.fixnear.features.customer.home.HomeActivity::class.java,
                            ),
                            Tab(
                                "Tìm kiếm",
                                R.drawable.fn_ic_search,
                                com.example.fixnear.features.customer.catalog
                                        .CustomerCatalogActivity::class
                                    .java,
                            ),
                            Tab(
                                "Tin nhắn",
                                R.drawable.fn_ic_chat,
                                com.example.fixnear.features.customer.chat
                                        .CustomerConversationsActivity::class
                                    .java,
                            ),
                            account,
                        )
                    role == 3 ->
                        listOf(
                            Tab(
                                "Công việc",
                                R.drawable.ic_tech_work,
                                com.example.fixnear.features.technician.assignment
                                        .AssignmentActivity::class
                                    .java,
                            ),
                            Tab(
                                "Đánh giá",
                                R.drawable.ic_tech_review,
                                com.example.fixnear.features.technician.review
                                        .TechnicianReviewsActivity::class
                                    .java,
                            ),
                            Tab(
                                "Lịch hẹn",
                                R.drawable.ic_profile_calendar,
                                com.example.fixnear.features.technician.schedule
                                        .TechnicianScheduleActivity::class
                                    .java,
                            ),
                            account,
                        )
                    partner ->
                        listOf(
                            Tab(
                                "Cửa hàng",
                                R.drawable.fn_ic_home,
                                com.example.fixnear.features.partner.home.PartnerHomeActivity::class
                                    .java,
                            ),
                            Tab(
                                "Hồ sơ",
                                R.drawable.ic_tech_work,
                                com.example.fixnear.features.partner.requests
                                        .PartnerRequestsActivity::class
                                    .java,
                            ),
                            Tab(
                                "Vận hành",
                                R.drawable.fn_ic_search,
                                com.example.fixnear.features.shared.operations
                                        .WorkflowHubActivity::class
                                    .java,
                            ),
                            account,
                        )
                    else ->
                        listOf(
                            Tab(
                                "Tổng quan",
                                R.drawable.fn_ic_home,
                                com.example.fixnear.features.manager.home.ManagerHomeActivity::class
                                    .java,
                            ),
                            Tab(
                                "Lịch hẹn",
                                R.drawable.ic_profile_calendar,
                                com.example.fixnear.features.manager.schedule
                                        .ManagerSchedulesActivity::class
                                    .java,
                                true,
                            ),
                            Tab(
                                "Công việc",
                                R.drawable.fn_ic_search,
                                com.example.fixnear.features.manager.repair
                                        .ManagerRepairRequestsActivity::class
                                    .java,
                                true,
                            ),
                            account,
                        )
                }
            bar.removeAllViews()
            tabs.forEach { tab ->
                val selected =
                    screen.javaClass == tab.target ||
                        (tab === account &&
                            screen is
                                com.example.fixnear.features.shared.account.PersonalInfoActivity)
                bar.addView(
                    TextView(screen).apply {
                        text = tab.title
                        textSize = 11f
                        gravity = Gravity.CENTER
                        minHeight = (64 * resources.displayMetrics.density).toInt()
                        setPadding(
                            2,
                            (6 * resources.displayMetrics.density).toInt(),
                            2,
                            (6 * resources.displayMetrics.density).toInt(),
                        )
                        val tint =
                            screen.getColor(
                                if (selected) R.color.accent_gold else R.color.text_secondary_dark
                            )
                        setTextColor(tint)
                        val icon = screen.getDrawable(tab.icon)!!.mutate()
                        icon.setTint(tint)
                        icon.setBounds(
                            0,
                            0,
                            (20 * resources.displayMetrics.density).toInt(),
                            (20 * resources.displayMetrics.density).toInt(),
                        )
                        setCompoundDrawables(null, icon, null, null)
                        compoundDrawablePadding = (4 * resources.displayMetrics.density).toInt()
                        setOnClickListener {
                            if (selected) return@setOnClickListener
                            fun open(shop: Int = 0) {
                                screen.startActivity(
                                    Intent(screen, tab.target)
                                        .putExtra("SHOP_ID", shop)
                                        .addFlags(
                                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                                        )
                                )
                            }
                            val currentShop = screen.intent.getIntExtra("SHOP_ID", 0)
                            if (!tab.needsShop) open()
                            else if (currentShop > 0) open(currentShop)
                            else
                                screen.lifecycleScope.launch {
                                    val token = SessionManager(screen).getToken() ?: return@launch
                                    val result = apiRequest {
                                        RetrofitClient.shopApi.getMyShops(
                                            "Bearer " + token.removePrefix("Bearer ")
                                        )
                                    }
                                    if (result is ApiResult.Success) {
                                        val shops = result.data.data.orEmpty()
                                        if (shops.size == 1) open(shops[0].shopId)
                                        else if (shops.isNotEmpty())
                                            CreamDialogs.builder(screen)
                                                .setTitle("Chọn cửa hàng")
                                                .setItems(
                                                    shops.map { it.shopName }.toTypedArray()
                                                ) { _, i ->
                                                    open(shops[i].shopId)
                                                }
                                                .show()
                                    }
                                }
                        }
                    },
                    LinearLayout.LayoutParams(0, -2, 1f),
                )
            }
        }
        render(partnerOverride ?: SessionManager(screen).getIsPartner())
        if (role == 2 && partnerOverride == null)
            screen.lifecycleScope.launch {
                val result = apiRequest { RetrofitClient.profileApi.me() }
                if (result is ApiResult.Success) {
                    SessionManager(screen).cachePartner(result.data.isPartner)
                    render(result.data.isPartner)
                }
            }
    }
}
