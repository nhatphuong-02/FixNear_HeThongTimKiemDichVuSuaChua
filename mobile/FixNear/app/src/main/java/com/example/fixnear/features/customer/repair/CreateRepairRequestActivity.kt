package com.example.fixnear.features.customer.repair

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.data.dto.customer.address.CustomerAddress
import com.example.fixnear.data.dto.repair.CreateRepairRequest
import com.example.fixnear.databinding.ActivityCreateRepairRequestBinding
import com.example.fixnear.features.customer.billing.*
import com.example.fixnear.features.customer.catalog.*
import com.example.fixnear.features.customer.chat.*
import com.example.fixnear.features.customer.discovery.*
import com.example.fixnear.features.customer.home.*
import com.example.fixnear.features.customer.notification.*
import com.example.fixnear.features.customer.quote.*
import com.example.fixnear.features.customer.review.*
import com.example.fixnear.features.customer.schedule.*
import com.example.fixnear.features.customer.shop.*
import com.example.fixnear.features.shared.chat.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Calendar
import kotlinx.coroutines.launch

class CreateRepairRequestActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCreateRepairRequestBinding
    private lateinit var sessionManager: SessionManager

    private var fees: com.example.fixnear.data.dto.repair.BookingFees? = null
    private var feeVersion = 0
    private lateinit var feeText: TextView
    private lateinit var feeConsent: android.widget.CheckBox
    private var shopId = -1
    private var serviceId = -1
    private var selectedAddressId: Int? = null
    private var addresses = emptyList<CustomerAddress>()
    private var preferredDate: LocalDate? = null
    private var preferredTimeFrom: LocalTime? = null
    private var preferredTimeTo: LocalTime? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateRepairRequestBinding.inflate(layoutInflater)
        setContentView(binding.root)

        sessionManager = SessionManager(this)

        shopId = intent.getIntExtra("SHOP_ID", -1)
        serviceId = intent.getIntExtra("SERVICE_ID", -1)
        binding.tvShopName.text = intent.getStringExtra("SHOP_NAME").orEmpty()
        binding.tvServiceName.text = intent.getStringExtra("SERVICE_NAME").orEmpty()

        setupViews()
        loadAddresses()
        loadFees()
    }

    private fun setupViews() {
        binding.btnBack.setOnClickListener { finish() }

        binding.edtPreferredDate.setOnClickListener { showDatePicker() }
        binding.edtTimeFrom.setOnClickListener { showTimePicker(true) }
        binding.edtTimeTo.setOnClickListener { showTimePicker(false) }

        binding.rgRepairMethod.setOnCheckedChangeListener { _, checkedId ->
            val atHome = checkedId == binding.rbAtHome.id
            binding.layoutAddress.visibility = if (atHome) View.VISIBLE else View.GONE
            if (::feeText.isInitialized) loadFees()
            binding.tvAddressHint.visibility =
                if (atHome && addresses.isEmpty()) View.VISIBLE else View.GONE
        }

        val form = binding.tilDescription.parent as android.widget.LinearLayout
        feeText =
            TextView(this).apply {
                textSize = 14f
                setTextColor(getColor(com.example.fixnear.R.color.text_primary_dark))
            }
        feeConsent =
            android.widget.CheckBox(this).apply {
                text = "Tôi xác nhận các khoản phí trên (chưa gồm chi phí sửa chữa)"
                setTextColor(getColor(com.example.fixnear.R.color.text_primary_dark))
            }
        val feePanel =
            android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                val gap = (16 * resources.displayMetrics.density).toInt()
                setPadding(gap, gap, gap, gap)
                background =
                    android.graphics.drawable.GradientDrawable().apply {
                        setColor(getColor(com.example.fixnear.R.color.card_cream))
                        cornerRadius = gap.toFloat()
                    }
                addView(
                    TextView(this@CreateRepairRequestActivity).apply {
                        text = "Phí dự kiến"
                        textSize = 17f
                        setTypeface(null, android.graphics.Typeface.BOLD)
                        setTextColor(getColor(com.example.fixnear.R.color.text_primary_card))
                    }
                )
            }
        feeText.setTextColor(getColor(com.example.fixnear.R.color.text_primary_card))
        feeConsent.setTextColor(getColor(com.example.fixnear.R.color.text_primary_card))
        feePanel.addView(
            feeText,
            android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 },
        )
        feePanel.addView(feeConsent)
        form.addView(
            feePanel,
            android.widget.LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = (16 * resources.displayMetrics.density).toInt()
            },
        )
        binding.btnSubmit.setOnClickListener { submitRepairRequest() }

        binding.spAddress.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long,
                ) {
                    selectedAddressId = addresses.getOrNull(position)?.addressId
                }

                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
    }

    private fun loadAddresses() {
        val rawToken = sessionManager.getToken()
        if (rawToken.isNullOrBlank()) {
            binding.tvAddressHint.visibility = View.VISIBLE
            binding.tvAddressHint.text = "Bạn cần đăng nhập lại để tải địa chỉ."
            return
        }
        val token = if (rawToken.startsWith("Bearer ", true)) rawToken else "Bearer $rawToken"
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.customerAddressApi.getAddresses(token)
                if (!response.isSuccessful) {
                    binding.tvAddressHint.visibility = View.VISIBLE
                    binding.tvAddressHint.text = "Không tải được địa chỉ (HTTP ${response.code()})."
                    return@launch
                }
                addresses = response.body().orEmpty()
                setupAddressSpinner(addresses)
            } catch (e: Exception) {
                binding.tvAddressHint.visibility = View.VISIBLE
                binding.tvAddressHint.text = "Lỗi tải địa chỉ: ${e.localizedMessage}"
            }
        }
    }

    private fun setupAddressSpinner(data: List<CustomerAddress>) {
        val labels =
            data.map {
                val base = listOf(it.addressLine, it.wardName, it.provinceName).joinToString(", ")
                if (it.isDefault) "$base (mặc định)" else base
            }

        val adapter =
            object :
                ArrayAdapter<String>(
                    this,
                    android.R.layout.simple_spinner_item,
                    labels.ifEmpty { listOf("Chưa có địa chỉ") },
                ) {
                override fun getView(
                    position: Int,
                    convertView: View?,
                    parent: android.view.ViewGroup,
                ): View {
                    return createItemView(position)
                }

                override fun getDropDownView(
                    position: Int,
                    convertView: View?,
                    parent: android.view.ViewGroup,
                ): View {
                    return createItemView(position, true)
                }

                private fun createItemView(position: Int, dropDown: Boolean = false): View {
                    return TextView(context).apply {
                        text = if (labels.isEmpty()) "Chưa có địa chỉ" else labels[position]
                        setTextColor(
                            android.graphics.Color.parseColor(
                                if (dropDown) "#2C201A" else "#FFF4EA"
                            )
                        )
                        textSize = 14f
                        setPadding(24, 22, 24, 22)
                        if (dropDown)
                            setBackgroundColor(android.graphics.Color.parseColor("#FFF8F1"))
                    }
                }
            }

        binding.spAddress.adapter = adapter
        val defaultIndex = data.indexOfFirst { it.isDefault }.takeIf { it >= 0 } ?: 0
        if (data.isNotEmpty()) {
            binding.spAddress.setSelection(defaultIndex)
            selectedAddressId = data[defaultIndex].addressId
            binding.tvAddressHint.visibility = View.GONE
        } else {
            selectedAddressId = null
            binding.tvAddressHint.visibility = View.VISIBLE
            binding.tvAddressHint.text =
                "Chưa có địa chỉ nào. Vào Tài khoản → Địa chỉ để thêm địa chỉ trước khi lựa chọn sửa tại nhà."
        }
    }

    private fun showDatePicker() {
        val now = Calendar.getInstance()
        val dialog =
            DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    preferredDate = LocalDate.of(year, month + 1, dayOfMonth)
                    binding.edtPreferredDate.setText(preferredDate.toString())
                },
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH),
                now.get(Calendar.DAY_OF_MONTH),
            )
        dialog.datePicker.minDate = System.currentTimeMillis() - 1000
        dialog.show()
    }

    private fun showTimePicker(isFrom: Boolean) {
        val now = Calendar.getInstance()
        TimePickerDialog(
                this,
                { _, hourOfDay, minute ->
                    val value = LocalTime.of(hourOfDay, minute)
                    val formatted = value.format(DateTimeFormatter.ofPattern("HH:mm"))
                    if (isFrom) {
                        preferredTimeFrom = value
                        binding.edtTimeFrom.setText(formatted)
                    } else {
                        preferredTimeTo = value
                        binding.edtTimeTo.setText(formatted)
                    }
                },
                now.get(Calendar.HOUR_OF_DAY),
                now.get(Calendar.MINUTE),
                true,
            )
            .show()
    }

    private fun submitRepairRequest() {
        val description = binding.edtDescription.text?.toString()?.trim().orEmpty()
        val repairMethod = if (binding.rbAtHome.isChecked) 1 else 2

        if (shopId <= 0 || serviceId <= 0) {
            toast("Thiếu thông tin cửa hàng hoặc dịch vụ.")
            return
        }
        if (description.length < 10) {
            binding.tilDescription.error = "Mô tả sự cố ít nhất 10 ký tự"
            return
        } else {
            binding.tilDescription.error = null
        }
        val date = preferredDate
        val from = preferredTimeFrom
        val to = preferredTimeTo
        if (date == null || from == null || to == null) {
            toast("Hãy chọn ngày và khung giờ mong muốn.")
            return
        }
        if (!to.isAfter(from)) {
            toast("Giờ kết thúc phải sau giờ bắt đầu.")
            return
        }
        val addressId = if (repairMethod == 1) selectedAddressId else null
        if (repairMethod == 1 && addressId == null) {
            toast("Sửa tại nhà cần chọn một địa chỉ hợp lệ.")
            return
        }

        val confirmedFees = fees
        if (confirmedFees == null || !feeConsent.isChecked) {
            if (confirmedFees == null) loadFees()
            toast("Vui lòng xem và xác nhận phí trước khi gửi yêu cầu.")
            return
        }
        if (
            date.atTime(from) <=
                java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))
        ) {
            toast("Thời gian đặt lịch phải ở tương lai.")
            return
        }
        val rawToken = sessionManager.getToken()
        if (rawToken.isNullOrBlank()) {
            toast("Phiên đăng nhập đã hết. Hãy đăng nhập lại.")
            return
        }
        val token = if (rawToken.startsWith("Bearer ", true)) rawToken else "Bearer $rawToken"

        val request =
            CreateRepairRequest(
                shopId = shopId,
                serviceId = serviceId,
                repairMethod = repairMethod,
                addressId = addressId,
                description = description,
                preferredDate = date.toString(),
                preferredTimeFrom = from.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                preferredTimeTo = to.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                expectedTravelFee = confirmedFees.travelFee,
                expectedPlatformFee = confirmedFees.platformFee,
            )

        setLoading(true)
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.customerRepairApi.createRepairRequest(token, request)
                if (response.isSuccessful) {
                    val body = response.body()
                    Toast.makeText(
                            this@CreateRepairRequestActivity,
                            body?.message ?: "Tạo yêu cầu sửa chữa thành công.",
                            Toast.LENGTH_LONG,
                        )
                        .show()
                    finish()
                } else {
                    val error = com.example.fixnear.core.network.apiRequest { response }
                    toast(
                        (error as? com.example.fixnear.core.network.ApiResult.Failure)?.message
                            ?: "Không thể gửi yêu cầu."
                    )
                    loadFees()
                }
            } catch (e: Exception) {
                toast("Lỗi kết nối: ${e.localizedMessage}")
            } finally {
                setLoading(false)
            }
        }
    }

    private fun loadFees() {
        fees = null
        feeConsent.isChecked = false
        val version = ++feeVersion
        feeText.text = "Đang kiểm tra phí…"
        lifecycleScope.launch {
            when (
                val result =
                    com.example.fixnear.core.network.apiRequest {
                        RetrofitClient.operationsApi.previewFees(
                            shopId,
                            if (binding.rbAtHome.isChecked) 1 else 2,
                        )
                    }
            ) {
                is com.example.fixnear.core.network.ApiResult.Success ->
                    if (version == feeVersion) {
                        fees = result.data
                        val money =
                            java.text.NumberFormat.getNumberInstance(java.util.Locale("vi", "VN"))
                        feeText.text =
                            "Phí di chuyển: " +
                                money.format(result.data.travelFee) +
                                " đ\nPhí nền tảng: " +
                                money.format(result.data.platformFee) +
                                " đ\nTổng phụ phí: " +
                                money.format(result.data.totalFees) +
                                " đ"
                    }
                is com.example.fixnear.core.network.ApiResult.Failure ->
                    if (version == feeVersion) {
                        feeText.text = result.message
                    }
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnSubmit.isEnabled = !loading
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
