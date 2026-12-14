package com.example.fixnear.features.customer.home

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.data.dto.catalog.CustomerServiceItem
import com.example.fixnear.data.repository.customer.catalog.RemoteCatalogRepository
import com.example.fixnear.databinding.ActivityHomeBinding
import com.example.fixnear.features.customer.billing.*
import com.example.fixnear.features.customer.catalog.*
import com.example.fixnear.features.customer.chat.*
import com.example.fixnear.features.customer.discovery.*
import com.example.fixnear.features.customer.notification.*
import com.example.fixnear.features.customer.profile.ProfileActivity
import com.example.fixnear.features.customer.quote.*
import com.example.fixnear.features.customer.repair.*
import com.example.fixnear.features.customer.review.*
import com.example.fixnear.features.customer.schedule.*
import com.example.fixnear.features.customer.shop.*
import com.example.fixnear.features.shared.chat.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    private lateinit var sessionManager: SessionManager
    private lateinit var categoryBannerAdapter: HomeCategoryBannerAdapter

    private lateinit var catalogViewModel: CatalogViewModel
    private var serviceError: String? = null
    private var servicesLoading = true
    private var allServices = emptyList<CustomerServiceItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        com.example.fixnear.core.ui.ActorShortcuts.attach(this, binding.root, customer = true)

        sessionManager = SessionManager(this)

        categoryBannerAdapter = HomeCategoryBannerAdapter { categoryId -> openCatalog(categoryId) }

        binding.rvCategories.apply {
            layoutManager =
                LinearLayoutManager(this@HomeActivity, LinearLayoutManager.HORIZONTAL, false)
            adapter = categoryBannerAdapter
            isNestedScrollingEnabled = false
        }

        setupNavigation()
        setupGreeting()
        catalogViewModel =
            ViewModelProvider(
                this,
                CatalogViewModel.Factory(RemoteCatalogRepository(RetrofitClient.customerCatalogApi)),
            )[CatalogViewModel::class.java]
        observeCatalog()
        loadCustomerProfile()
    }

    override fun onResume() {
        super.onResume()
        loadNotificationCount()
    }

    private fun loadNotificationCount() {
        val raw = sessionManager.getToken()?.takeIf { it.isNotBlank() } ?: return
        val token = if (raw.startsWith("Bearer ", true)) raw else "Bearer $raw"
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.customerNotificationsApi.unreadCount(token)
                if (response.isSuccessful) {
                    val count = response.body()?.unreadCount ?: 0
                    binding.tvNotificationBadge.text = if (count > 99) "99+" else count.toString()
                    binding.tvNotificationBadge.visibility =
                        if (count > 0) View.VISIBLE else View.GONE
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {}
        }
    }

    private fun setupNavigation() {
        binding.btnNotifications.setOnClickListener {
            startActivity(Intent(this, CustomerNotificationsActivity::class.java))
        }
        binding.navHome.setOnClickListener { binding.homeScroll.smoothScrollTo(0, 0) }

        binding.navSearch.setOnClickListener {
            openCatalog(searchQuery = binding.edtSearchService.text.toString())
        }

        binding.edtSearchService.setOnClickListener { openCatalog() }

        binding.edtSearchService.setOnEditorActionListener { _, _, _ ->
            openCatalog(searchQuery = binding.edtSearchService.text.toString())
            true
        }

        binding.btnExploreServices.setOnClickListener { openCatalog() }

        binding.btnAllCategories.setOnClickListener { openCatalog() }

        binding.btnFindNearby.setOnClickListener { showServicePicker() }

        binding.btnMyRequests.setOnClickListener {
            startActivity(Intent(this, CustomerRepairRequestsActivity::class.java))
        }
        binding.btnUpcomingSchedules.setOnClickListener {
            startActivity(Intent(this, CustomerUpcomingSchedulesActivity::class.java))
        }

        binding.navAccount.setOnClickListener { openProfile() }

        binding.tvProfileAvatar.setOnClickListener { openProfile() }

        binding.navMessages.setOnClickListener {
            startActivity(Intent(this, CustomerConversationsActivity::class.java))
        }
    }

    private fun openCatalog(categoryId: Int? = null, searchQuery: String = "") {
        startActivity(
            Intent(this, CustomerCatalogActivity::class.java).apply {
                putExtra("CATEGORY_ID", categoryId ?: -1)
                putExtra("SEARCH_QUERY", searchQuery)
            }
        )
    }

    private fun openProfile() {
        startActivity(Intent(this, ProfileActivity::class.java))
    }

    private fun setupGreeting() {
        val name = sessionManager.getFullName()
        binding.tvGreeting.text =
            if (name.isNullOrBlank()) {
                "Xin chào!"
            } else {
                "Xin chào, $name!"
            }
    }

    private fun observeCatalog() {
        binding.tvCategoryState.setOnClickListener { catalogViewModel.reload() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                catalogViewModel.state.collect { state ->
                    categoryBannerAdapter.submitCategories(state.categories)
                    allServices = state.services
                    servicesLoading = state.servicesLoading
                    serviceError = state.serviceError
                    binding.tvCategoryState.visibility =
                        if (
                            state.categoriesLoading ||
                                state.categoryError != null ||
                                state.categories.isEmpty()
                        )
                            View.VISIBLE
                        else View.GONE
                    binding.tvCategoryState.text =
                        when {
                            state.categoriesLoading -> "Đang tải danh mục…"
                            state.categoryError != null -> "${state.categoryError} Chạm để thử lại."
                            else -> "Chưa có danh mục dịch vụ"
                        }
                    binding.btnFindNearby.alpha = if (servicesLoading) 0.6f else 1f
                }
            }
        }
    }

    private fun showServicePicker() {
        if (allServices.isEmpty()) {
            if (!servicesLoading) catalogViewModel.reload()
            Toast.makeText(
                    this,
                    if (servicesLoading) "Đang tải dịch vụ, bạn chờ một chút nhé."
                    else serviceError ?: "Chưa có dịch vụ. Hãy thử lại sau.",
                    Toast.LENGTH_SHORT,
                )
                .show()
            return
        }

        val labels = allServices.map { "${it.serviceName}\n${it.categoryName}" }

        val adapter =
            object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, labels) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val tv = super.getView(position, convertView, parent) as TextView
                    tv.text = labels[position]
                    tv.setTextColor(Color.parseColor("#2C201A"))
                    tv.textSize = 15f
                    tv.setPadding(32, 28, 32, 28)
                    return tv
                }
            }

        val dialog =
            com.example.fixnear.core.ui.CreamDialogs.builder(this)
                .setTitle("Chọn dịch vụ cần quét")
                .setAdapter(adapter) { _, index ->
                    val service = allServices[index]
                    startActivity(
                        Intent(this, NearbyShopsActivity::class.java).apply {
                            putExtra("SERVICE_ID", service.serviceId)
                            putExtra("SERVICE_NAME", service.serviceName)
                        }
                    )
                }
                .setNegativeButton("Hủy", null)
                .create()

        dialog.show()
        dialog.window?.setBackgroundDrawableResource(
            com.example.fixnear.R.drawable.fixnear_dialog_bg
        )
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.parseColor("#A5652B"))
    }

    private fun loadCustomerProfile() {
        val rawToken = sessionManager.getToken()

        if (rawToken.isNullOrBlank()) {
            binding.tvAddress.text = "Chưa có thông tin địa chỉ"
            return
        }

        val token =
            if (rawToken.startsWith("Bearer ", ignoreCase = true)) {
                rawToken
            } else {
                "Bearer $rawToken"
            }

        lifecycleScope.launch {
            try {
                val response = RetrofitClient.customerApi.getProfile(token)

                if (response.isSuccessful) {
                    response.body()?.let { profile ->
                        binding.tvGreeting.text = "Xin chào, ${profile.fullName}!"
                        binding.tvAddress.text =
                            profile.addressLine?.takeIf { it.isNotBlank() }
                                ?: "Chưa thiết lập địa chỉ"
                    }
                } else {
                    binding.tvAddress.text = "Chưa tải được địa chỉ"
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                binding.tvAddress.text = "Không kết nối được hồ sơ khách hàng"
            }
        }
    }
}
