package com.example.fixnear.features.customer.catalog

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.data.dto.catalog.CustomerServiceItem
import com.example.fixnear.data.dto.catalog.ServiceCategoryItem
import com.example.fixnear.data.repository.customer.catalog.RemoteCatalogRepository
import com.example.fixnear.databinding.ActivityCustomerCatalogBinding
import com.example.fixnear.features.customer.billing.*
import com.example.fixnear.features.customer.catalog.logic.filterServices
import com.example.fixnear.features.customer.chat.*
import com.example.fixnear.features.customer.discovery.*
import com.example.fixnear.features.customer.home.*
import com.example.fixnear.features.customer.notification.*
import com.example.fixnear.features.customer.profile.ProfileActivity
import com.example.fixnear.features.customer.quote.*
import com.example.fixnear.features.customer.repair.*
import com.example.fixnear.features.customer.review.*
import com.example.fixnear.features.customer.schedule.*
import com.example.fixnear.features.customer.shop.*
import com.example.fixnear.features.shared.chat.*
import kotlinx.coroutines.launch

class CustomerCatalogActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCustomerCatalogBinding
    private lateinit var serviceAdapter: CustomerServiceAdapter

    private var categories = emptyList<ServiceCategoryItem>()
    private var services = emptyList<CustomerServiceItem>()

    private var selectedCategoryId: Int? = null
    private var servicesLoaded = false
    private lateinit var viewModel: CatalogViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityCustomerCatalogBinding.inflate(layoutInflater)
        setContentView(binding.root)
        viewModel =
            ViewModelProvider(
                this,
                CatalogViewModel.Factory(RemoteCatalogRepository(RetrofitClient.customerCatalogApi)),
            )[CatalogViewModel::class.java]
        setupBottomNavigation()
        selectedCategoryId =
            (savedInstanceState?.getInt("CATEGORY_ID") ?: intent.getIntExtra("CATEGORY_ID", -1))
                .takeIf { it > 0 }

        setupRecyclerView()
        setupSpinner()
        setupSearch()

        binding.btnShowAllServices.setOnClickListener {
            binding.edtSearchService.text.clear()
            binding.spCategory.setSelection(0)
        }

        loadCatalog()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("CATEGORY_ID", selectedCategoryId ?: -1)
        super.onSaveInstanceState(outState)
    }

    private fun setupBottomNavigation() {

        binding.navHome.setOnClickListener {
            val intent =
                Intent(this, HomeActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }

            startActivity(intent)
            finish()
        }

        binding.navSearch.setOnClickListener {
            // Đang ở tab Tìm kiếm.
            // Không tạo thêm CustomerCatalogActivity.
            binding.edtSearchService.requestFocus()
        }

        binding.navMessages.setOnClickListener {
            startActivity(Intent(this, CustomerConversationsActivity::class.java))
        }
        binding.navAccount.setOnClickListener {
            startActivity(
                Intent(this, ProfileActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
            )
            finish()
        }
    }

    // ==================================================
    // RECYCLERVIEW DỊCH VỤ
    // ==================================================

    private fun setupRecyclerView() {

        serviceAdapter = CustomerServiceAdapter { service ->
            startActivity(
                Intent(this, NearbyShopsActivity::class.java).apply {
                    putExtra("SERVICE_ID", service.serviceId)
                    putExtra("SERVICE_NAME", service.serviceName)
                }
            )
        }

        binding.rvServices.apply {
            layoutManager = LinearLayoutManager(this@CustomerCatalogActivity)

            adapter = serviceAdapter
            setHasFixedSize(false)
        }
    }

    // ==================================================
    // COMBOBOX DANH MỤC
    // ==================================================

    private fun setupSpinner() {
        updateSpinner(emptyList())

        binding.spCategory.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {

                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long,
                ) {
                    // The placeholder spinner must not erase an incoming category deep link.
                    if (categories.isEmpty()) return
                    selectedCategoryId =
                        if (position == 0) {
                            null
                        } else {
                            categories.getOrNull(position - 1)?.serviceCategoryId
                        }

                    updateServiceList()
                }

                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
    }

    private fun updateSpinner(data: List<ServiceCategoryItem>) {

        val labels = mutableListOf("Tất cả danh mục")
        labels.addAll(data.map { it.categoryName })

        val adapter =
            object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, labels) {
                private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    return TextView(context).apply {
                        text = labels[position]
                        textSize = 15f
                        setTextColor(Color.parseColor("#FFF4EA"))
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(12), 0, dp(36), 0)
                        setTypeface(null, Typeface.BOLD)
                        minHeight = dp(52)
                    }
                }

                override fun getDropDownView(
                    position: Int,
                    convertView: View?,
                    parent: ViewGroup,
                ): View {
                    return TextView(context).apply {
                        text = labels[position]
                        textSize = 15f
                        setTextColor(Color.parseColor("#66442F"))
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(18), dp(10), dp(18), dp(10))
                        minHeight = dp(48)

                        background =
                            GradientDrawable().apply { setColor(Color.parseColor("#FFF8F1")) }
                    }
                }
            }

        binding.spCategory.adapter = adapter

        val selectedPosition =
            categories
                .indexOfFirst { it.serviceCategoryId == selectedCategoryId }
                .let { index -> if (index < 0) 0 else index + 1 }

        binding.spCategory.setSelection(selectedPosition)
    }

    // ==================================================
    // TÌM KIẾM
    // ==================================================

    private fun setupSearch() {

        binding.edtSearchService.setText(intent.getStringExtra("SEARCH_QUERY").orEmpty())

        binding.edtSearchService.addTextChangedListener(
            object : TextWatcher {

                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int,
                ) = Unit

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    updateServiceList()
                }

                override fun afterTextChanged(s: Editable?) = Unit
            }
        )
    }

    // ==================================================
    // GET DANH MỤC VÀ DỊCH VỤ
    // ==================================================

    private fun loadCatalog() {
        binding.tvCategoryState.setOnClickListener { viewModel.reload() }
        binding.tvServiceState.setOnClickListener { viewModel.reload() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    if (categories != state.categories) {
                        categories = state.categories
                        updateSpinner(categories)
                    }
                    services = state.services
                    servicesLoaded = !state.servicesLoading && state.serviceError == null
                    binding.tvCategoryState.visibility =
                        if (
                            state.categoriesLoading ||
                                state.categoryError != null ||
                                categories.isEmpty()
                        )
                            View.VISIBLE
                        else View.GONE
                    binding.tvCategoryState.text =
                        when {
                            state.categoriesLoading -> "Đang tải danh mục…"
                            state.categoryError != null -> "${state.categoryError} Chạm để thử lại."
                            else -> "Chưa có danh mục dịch vụ"
                        }
                    binding.tvServiceState.visibility = View.VISIBLE
                    binding.tvServiceState.text =
                        when {
                            state.servicesLoading -> "Đang tìm dịch vụ cho bạn…"
                            state.serviceError != null -> "${state.serviceError} Chạm để thử lại."
                            else -> ""
                        }
                    updateServiceList()
                }
            }
        }
    }

    // ==================================================
    // LỌC DỊCH VỤ THEO DANH MỤC / TÊN
    // ==================================================

    private fun updateServiceList() {

        if (!servicesLoaded || !::serviceAdapter.isInitialized) {
            return
        }

        val selectedName =
            categories.firstOrNull { it.serviceCategoryId == selectedCategoryId }?.categoryName

        binding.tvServiceTitle.text =
            if (selectedName == null) {
                "Tất cả dịch vụ"
            } else {
                "Dịch vụ: $selectedName"
            }

        val filtered =
            filterServices(services, selectedCategoryId, binding.edtSearchService.text.toString())
        serviceAdapter.submitItems(filtered)

        if (filtered.isEmpty()) {
            binding.tvServiceState.visibility = View.VISIBLE

            binding.tvServiceState.text =
                if (services.isEmpty()) {
                    "Hệ thống chưa có dịch vụ"
                } else {
                    "Không tìm thấy dịch vụ phù hợp"
                }
        } else {
            binding.tvServiceState.visibility = View.GONE
        }
    }
}
