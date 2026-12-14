package com.example.fixnear.features.manager.home

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.R
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.data.dto.shop.ShopListResponse
import com.example.fixnear.data.payload.manager.*
import com.example.fixnear.databinding.ActivityManagerHomeBinding
import com.example.fixnear.features.auth.login.LoginActivity
import com.example.fixnear.features.manager.assignment.*
import com.example.fixnear.features.manager.chat.*
import com.example.fixnear.features.manager.home.*
import com.example.fixnear.features.manager.member.*
import com.example.fixnear.features.manager.repair.*
import com.example.fixnear.features.manager.schedule.*
import com.example.fixnear.features.manager.service.*
import com.example.fixnear.features.manager.shop.*
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

class ManagerHomeActivity : AppCompatActivity() {

    private val search by lazy {
        ManagerHomeSearch(
            this,
            binding.pageSearch,
            { repairRequests },
            { loadedShopId },
            ::loadRepairSummary,
            ::openRepairDetail,
        )
    }
    private val pendingDialog by lazy {
        ManagerPendingRequestsDialog(
            this,
            { repairRequests },
            { loadedShopId },
            ::openRepairDetail,
            ::openRepairRequests,
        )
    }
    private val summaryRenderer by lazy { ManagerSummaryRenderer(binding, ::openRepairDetail) }
    private lateinit var binding: ActivityManagerHomeBinding
    private lateinit var sessionManager: SessionManager

    private var shops: List<ShopListResponse> = emptyList()
    private var currentTab = TAB_HOME

    private var isLoadingShops = false
    private var isLoadingSummary = false
    private var loadedShopId = -1

    private var hasResumedOnce = false

    private var repairRequests = emptyList<JsonObject>()

    private var newCountView: TextView? = null
    private var processingCountView: TextView? = null

    companion object {
        private const val TAB_HOME = 0
        private const val TAB_SEARCH = 2
        private const val TAB_PROFILE = 3

        private val ACTIVE = Color.parseColor("#D8975B")
        private val INACTIVE = Color.parseColor("#C7B9AF")
        private val DARK = Color.parseColor("#251A14")
        private val BROWN = Color.parseColor("#66442F")
        private val CREAM = Color.parseColor("#FFF8F1")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sessionManager = SessionManager(this)

        if (!sessionManager.isLoggedIn() || sessionManager.getRoleType() != 2) {
            goToLogin()
            return
        }

        binding = ActivityManagerHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        com.example.fixnear.core.ui.ActorShortcuts.attach(this, binding.root)

        if (intent.getBooleanExtra("FROM_PARTNER", false)) {
            val header = binding.root.getChildAt(0) as android.view.ViewGroup
            header.addView(
                android.widget.ImageButton(this).apply {
                    setImageResource(R.drawable.fn_ic_back)
                    background = null
                    contentDescription = "Về trang chủ chủ cửa hàng"
                    setOnClickListener { returnToPartnerHome() }
                },
                0,
                android.view.ViewGroup.LayoutParams(
                    (48 * resources.displayMetrics.density).toInt(),
                    (48 * resources.displayMetrics.density).toInt(),
                ),
            )
        }
        setupUser()
        setupNavigation()
        setupActions()
        setupHeaderActions()
        search.bind()

        // Lưu đúng hai TextView đếm số ngay từ đầu.
        newCountView = summaryRenderer.findCountView(binding.cardNewRequests)
        processingCountView = summaryRenderer.findCountView(binding.cardProcessing)

        showTab(TAB_HOME)

        // Nhận tab cần mở khi quay về từ Lịch phân công
        openRequestedTab(intent)

        // Chưa có dữ liệu thật thì không hiện số giả.
        refreshNotificationBadge()

        loadShops()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (currentTab != TAB_HOME) {
                        showTab(TAB_HOME)
                    } else {
                        if (intent.getBooleanExtra("FROM_PARTNER", false)) returnToPartnerHome()
                        else moveTaskToBack(true)
                    }
                }
            },
        )
    }

    private fun returnToPartnerHome() {
        startActivity(
            Intent(this, com.example.fixnear.features.partner.home.PartnerHomeActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
        finish()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        if (::binding.isInitialized) {
            openRequestedTab(intent)
        }
    }

    override fun onResume() {
        super.onResume()

        if (!::binding.isInitialized) return

        if (!hasResumedOnce) {
            hasResumedOnce = true
            return
        }

        // Tải lại khi quay về từ màn duyệt/phân công.
        if (loadedShopId > 0) {
            loadRepairSummary(loadedShopId)
        }
    }

    private fun setupUser() {
        val name = sessionManager.getFullName()?.takeIf { it.isNotBlank() } ?: "Quản lý"

        binding.tvGreeting.text = "Xin chào, $name!"
        binding.pageProfile.tvProfileName.text = name
    }

    private fun setupNavigation() {
        binding.navHome.setOnClickListener {
            showTab(TAB_HOME)
            refreshHome()
        }

        binding.navSchedule.setOnClickListener { openManagerSchedules() }

        binding.navSearch.setOnClickListener { showTab(TAB_SEARCH) }

        binding.navProfile.setOnClickListener {
            startActivity(
                Intent(
                    this,
                    com.example.fixnear.features.shared.account.AccountCenterActivity::class.java,
                )
            )
        }
    }

    private fun showTab(tab: Int) {
        currentTab = tab

        binding.pageHome.visibility = if (tab == TAB_HOME) View.VISIBLE else View.GONE

        // Lịch phân công mở bằng Activity riêng.
        binding.pageSchedule.visibility = View.GONE
        binding.pageSearch.root.visibility = if (tab == TAB_SEARCH) View.VISIBLE else View.GONE
        binding.pageProfile.root.visibility = if (tab == TAB_PROFILE) View.VISIBLE else View.GONE

        setTabColor(binding.iconHome, binding.labelHome, tab == TAB_HOME)

        setTabColor(binding.iconSchedule, binding.labelSchedule, false)

        setTabColor(binding.iconSearch, binding.labelSearch, tab == TAB_SEARCH)

        setTabColor(binding.iconProfile, binding.labelProfile, tab == TAB_PROFILE)
    }

    private fun openRequestedTab(targetIntent: Intent?) {
        val targetTab = targetIntent?.getIntExtra("MANAGER_TARGET_TAB", TAB_HOME) ?: TAB_HOME

        when (targetTab) {
            TAB_SEARCH -> showTab(TAB_SEARCH)
            TAB_PROFILE -> {
                showTab(TAB_HOME)
                startActivity(
                    Intent(
                        this,
                        com.example.fixnear.features.shared.account.AccountCenterActivity::class
                            .java,
                    )
                )
                targetIntent?.removeExtra("MANAGER_TARGET_TAB")
            }
            else -> showTab(TAB_HOME)
        }
    }

    private fun setTabColor(icon: TextView, label: TextView, selected: Boolean) {
        val color = if (selected) ACTIVE else INACTIVE

        icon.setTextColor(color)
        label.setTextColor(color)

        icon.backgroundTintList = ColorStateList.valueOf(color)

        label.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun setupActions() {
        binding.btnHomeServices.setOnClickListener { openShopServices() }
        binding.btnHomeMembers.setOnClickListener { openShopMembers() }
        binding.btnHomeChats.setOnClickListener {
            val shop = shops.firstOrNull() ?: return@setOnClickListener
            startActivity(
                Intent(
                        this,
                        com.example.fixnear.features.manager.chat.ManagerChatListActivity::class
                            .java,
                    )
                    .putExtra("SHOP_ID", shop.shopId)
            )
        }

        binding.cardShop.setOnClickListener { openShopProfile() }
        binding.pageProfile.btnOpenShopProfile.setOnClickListener { openShopProfile() }

        binding.cardNewRequests.setOnClickListener { openRepairRequests("pending") }

        binding.cardProcessing.setOnClickListener { openRepairRequests("processing") }

        binding.cardToday.setOnClickListener { openManagerSchedules() }

        binding.btnSeeAll.setOnClickListener { openRepairRequests("all") }
        binding.pageProfile.btnManageMembers.setOnClickListener { openShopMembers() }
        binding.pageProfile.btnManageServices.setOnClickListener { openShopServices() }
        binding.pageProfile.rowCustomerChats.setOnClickListener {
            val shop = shops.firstOrNull()

            if (shop == null) {
                showMessage("Chưa tải được thông tin cửa hàng.")
                return@setOnClickListener
            }

            startActivity(
                Intent(this, ManagerChatListActivity::class.java).apply {
                    putExtra("SHOP_ID", shop.shopId)
                    putExtra("SHOP_NAME", shop.shopName)
                }
            )
        }
        binding.pageProfile.btnLogout.setOnClickListener {
            sessionManager.clearSession()
            goToLogin()
        }
    }

    // ============================================
    // CHUÔNG THÔNG BÁO
    // ============================================

    private fun setupHeaderActions() {
        binding.layoutNotification.setOnClickListener {
            startActivity(
                Intent(
                    this,
                    com.example.fixnear.features.shared.notification
                            .NotificationCenterActivity::class
                        .java,
                )
            )
        }
    }

    private fun refreshNotificationBadge() {
        val auth = authorization() ?: return
        lifecycleScope.launch {
            when (
                val result =
                    com.example.fixnear.core.network.apiRequest {
                        RetrofitClient.customerNotificationsApi.unreadCount(auth)
                    }
            ) {
                is com.example.fixnear.core.network.ApiResult.Success -> {
                    val count = result.data.unreadCount
                    binding.tvNotificationBadge.visibility =
                        if (count > 0) View.VISIBLE else View.GONE
                    binding.tvNotificationBadge.text = if (count > 99) "99+" else count.toString()
                }
                is com.example.fixnear.core.network.ApiResult.Failure ->
                    binding.tvNotificationBadge.visibility = View.GONE
            }
        }
    }

    // Dùng dữ liệu yêu cầu Pending từ API thật.
    // Chưa phải hệ thống thông báo riêng của backend.
    private fun authorization(): String? {
        val raw = sessionManager.getToken()?.trim().orEmpty()

        if (raw.isBlank()) return null

        return if (raw.startsWith("Bearer ", true)) {
            raw
        } else {
            "Bearer $raw"
        }
    }

    // ============================================
    // GET /api/shops/me
    // ============================================

    private fun loadShops() {
        if (isLoadingShops) return

        val authorization =
            authorization()
                ?: run {
                    binding.tvShopName.text = "Vui lòng đăng nhập lại"
                    binding.tvShopStatus.text = "Không có phiên đăng nhập"
                    return
                }

        isLoadingShops = true

        binding.tvShopName.text = "Đang tải cửa hàng..."
        binding.tvShopStatus.text = "Đang tải thông tin cửa hàng"

        lifecycleScope.launch {
            try {
                val response = RetrofitClient.shopApi.getMyShops(authorization)

                if (!response.isSuccessful) {
                    shops = emptyList()
                    loadedShopId = -1

                    binding.tvShopName.text = "Không tải được cửa hàng"

                    binding.tvShopStatus.text =
                        if (response.code() == 401)
                            "Phiên đăng nhập hết hạn. Vui lòng đăng nhập lại."
                        else "Không tải được thông tin. Hãy thử lại."

                    return@launch
                }

                val allowed = response.body()?.data.orEmpty()
                val selectedId = intent.getIntExtra("SHOP_ID", 0)
                shops = if (selectedId > 0) allowed.filter { it.shopId == selectedId } else allowed

                val shop = shops.firstOrNull()

                if (shop == null) {
                    loadedShopId = -1

                    binding.tvShopName.text = "Chưa có cửa hàng"

                    binding.tvShopStatus.text = "Tài khoản chưa có Shop khả dụng"
                    binding.pageProfile.tvProfileShop.text = "Cửa hàng: Chưa có"

                    return@launch
                }

                binding.tvShopName.text = shop.shopName

                binding.tvShopStatus.text =
                    if (shop.isVerified) {
                        "Đã xác minh"
                    } else {
                        "Chưa xác minh"
                    }
                binding.pageProfile.tvProfileShop.text = "Cửa hàng: ${shop.shopName}"

                loadedShopId = shop.shopId
                intent.putExtra("SHOP_ID", shop.shopId)
                intent.putExtra("SHOP_NAME", shop.shopName)

                loadRepairSummary(shop.shopId)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                shops = emptyList()
                loadedShopId = -1

                binding.tvShopName.text = "Không thể kết nối backend"

                binding.tvShopStatus.text = e.localizedMessage ?: "Lỗi không xác định"
            } finally {
                isLoadingShops = false
            }
        }
    }

    // ============================================
    // GET YÊU CẦU THẬT
    // ============================================

    private fun loadRepairSummary(shopId: Int) {
        if (shopId <= 0 || isLoadingSummary) return

        val authorization = authorization() ?: return

        isLoadingSummary = true

        lifecycleScope.launch {
            try {
                val response =
                    RetrofitClient.managerRepairApi.getRepairRequests(
                        token = authorization,
                        shopId = shopId,
                    )

                if (!response.isSuccessful) {
                    showSummaryUnavailable()

                    showMessage("Không tải được yêu cầu: HTTP ${response.code()}")

                    return@launch
                }

                val items = extractRequests(response.body())

                if (items == null) {
                    showSummaryUnavailable()
                    showMessage("Dữ liệu yêu cầu không hợp lệ")
                    return@launch
                }

                repairRequests = items

                search.refresh()

                val pendingCount = items.count { it.intValue("status", "repairStatus") == 1 }

                val processingCount =
                    items.count { it.intValue("status", "repairStatus") in setOf(2, 4, 5, 6, 7, 8) }

                summaryRenderer.updateCountView(newCountView, pendingCount)

                summaryRenderer.updateCountView(processingCountView, processingCount)

                // Badge là số yêu cầu Pending thật.
                refreshNotificationBadge()

                summaryRenderer.updateRecentActivity(items)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                showSummaryUnavailable()

                showMessage("Lỗi tải thống kê: " + (e.localizedMessage ?: "Không xác định"))
            } finally {
                isLoadingSummary = false
            }
        }
    }

    private fun showSummaryUnavailable() {
        repairRequests = emptyList()

        newCountView?.text = "—"
        processingCountView?.text = "—"

        refreshNotificationBadge()
    }

    private fun refreshHome() {
        val shop = shops.firstOrNull()

        if (shop == null) {
            loadShops()
        } else {
            loadRepairSummary(shop.shopId)
        }
    }

    // ============================================
    // ĐIỀU HƯỚNG
    // ============================================

    private fun openRepairRequests(initialFilter: String) {
        val shop = shops.firstOrNull()

        if (shop == null) {
            showMessage("Chưa tải được cửa hàng")
            return
        }

        startActivity(
            Intent(this, ManagerRepairRequestsActivity::class.java).apply {
                putExtra("SHOP_ID", shop.shopId)
                putExtra("SHOP_ROLE", shop.currentUserRole)
                putExtra("INITIAL_FILTER", initialFilter)
            }
        )
    }

    private fun openRepairDetail(repairRequestId: Int) {
        val shop = shops.firstOrNull()

        if (shop == null || repairRequestId <= 0) return

        startActivity(
            Intent(this, ManagerRepairDetailActivity::class.java).apply {
                putExtra("SHOP_ID", shop.shopId)
                putExtra("REPAIR_REQUEST_ID", repairRequestId)
            }
        )
    }

    private fun openManagerSchedules() {
        val shop = shops.firstOrNull()

        if (shop == null) {
            showMessage("Chưa xác định được cửa hàng")
            return
        }

        startActivity(
            Intent(this, ManagerSchedulesActivity::class.java).apply {
                putExtra("SHOP_ID", shop.shopId)
                putExtra("SHOP_ROLE", shop.currentUserRole)
            }
        )
        overridePendingTransition(0, 0)
    }

    private fun openShopProfile() {
        val shop = shops.firstOrNull()

        if (shop == null) {
            showMessage("Chưa có Shop để xem hồ sơ")
            return
        }

        startActivity(
            Intent(this, ShopProfileActivity::class.java).apply { putExtra("SHOP_ID", shop.shopId) }
        )
    }

    private fun openShopMembers() {
        val shop = shops.firstOrNull()

        if (shop == null) {
            showMessage("Chưa tải được cửa hàng")
            return
        }

        startActivity(
            Intent(this, ShopMembersActivity::class.java).apply {
                putExtra("SHOP_ID", shop.shopId)
                putExtra("SHOP_ROLE", shop.currentUserRole)
            }
        )
    }

    private fun openShopServices() {
        val shop = shops.firstOrNull()

        if (shop == null) {
            showMessage("Chưa tải được cửa hàng")
            return
        }

        startActivity(
            Intent(this, ShopServicesActivity::class.java).apply {
                putExtra("SHOP_ID", shop.shopId)
                putExtra("SHOP_ROLE", shop.currentUserRole)
                putExtra("MANAGER_ID", -1)
            }
        )
    }

    private fun goToLogin() {
        startActivity(
            Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )

        finish()
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
