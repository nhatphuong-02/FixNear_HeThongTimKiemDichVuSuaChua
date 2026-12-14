package com.example.fixnear.features.customer.repair

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.*
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.databinding.ActivityCustomerRepairDetailBinding
import com.example.fixnear.features.customer.billing.CustomerBillingActivity
import com.example.fixnear.features.customer.quote.CustomerQuotesActivity
import com.example.fixnear.features.customer.review.openCustomerReview
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

class CustomerRepairDetailActivity : AppCompatActivity() {
    private lateinit var binding: ActivityCustomerRepairDetailBinding
    private var repairRequestId = -1
    private var isLoading = false
    private var reviewed: Boolean? = null
    private val expanded = linkedSetOf<String>()
    private var resumed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCustomerRepairDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        expanded.addAll(savedInstanceState?.getStringArrayList("expandedSections").orEmpty())
        repairRequestId = intent.getIntExtra("REPAIR_REQUEST_ID", -1)
        com.example.fixnear.core.ui.RepairExtraActions.attach(this, binding.root, repairRequestId)
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.btnRefresh.setOnClickListener { loadDetail() }
        binding.btnQuotes.setOnClickListener {
            if (repairRequestId > 0)
                startActivity(
                    Intent(this, CustomerQuotesActivity::class.java)
                        .putExtra("REPAIR_REQUEST_ID", repairRequestId)
                )
        }
        binding.btnBilling.setOnClickListener {
            if (repairRequestId > 0)
                startActivity(
                    Intent(this, CustomerBillingActivity::class.java)
                        .putExtra("REPAIR_REQUEST_ID", repairRequestId)
                )
        }
        binding.btnReview.setOnClickListener {
            if (repairRequestId > 0) openCustomerReview(repairRequestId, reviewed)
        }
        if (repairRequestId > 0) loadDetail()
        else binding.tvState.text = "Vui lòng chọn yêu cầu sửa chữa."
    }

    override fun onResume() {
        super.onResume()
        if (resumed && repairRequestId > 0) loadDetail()
        resumed = true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putStringArrayList("expandedSections", ArrayList(expanded))
        super.onSaveInstanceState(outState)
    }

    private fun loadDetail() {
        if (isLoading) return
        val token = SessionManager(this).getToken().orEmpty().removePrefix("Bearer ")
        if (token.isBlank()) {
            binding.tvState.text = "Vui lòng đăng nhập lại."
            return
        }
        isLoading = true
        binding.progress.visibility = View.VISIBLE
        binding.btnRefresh.isEnabled = false
        binding.tvState.text = "Đang tải chi tiết yêu cầu…"
        lifecycleScope.launch {
            try {
                when (
                    val result = apiRequest {
                        RetrofitClient.customerRepairQueryApi.getDetail(
                            "Bearer " + token,
                            repairRequestId,
                        )
                    }
                ) {
                    is ApiResult.Success -> {
                        binding.tvState.text = "Theo dõi thông tin và tiến độ sửa chữa"
                        showRepairDetail(result.data)
                    }
                    is ApiResult.Failure -> binding.tvState.text = result.message
                }
            } finally {
                isLoading = false
                binding.progress.visibility = View.GONE
                binding.btnRefresh.isEnabled = true
            }
        }
    }

    private fun array(obj: JsonObject, key: String): List<JsonObject> =
        obj.get(key)
            ?.takeIf { it.isJsonArray }
            ?.asJsonArray
            ?.mapNotNull { it.takeIf { value -> value.isJsonObject }?.asJsonObject }
            .orEmpty()

    private fun date(value: String) = if (value.isBlank()) "Chưa cung cấp" else RepairUi.date(value)

    private fun showRepairDetail(obj: JsonObject) {
        binding.content.removeAllViews()
        reviewed = obj.get("hasReviews")?.takeIf { it.isJsonPrimitive }?.asBoolean
        binding.btnReview.text = if (reviewed == true) "Đánh giá của tôi" else "Đánh giá dịch vụ"
        val sections = RepairDetailSections(this, binding.content, expanded)
        val history = array(obj, "statusHistory").ifEmpty { array(obj, "history") }
        sections.progress(repairProgress(RepairUi.number(obj, "status"), history))
        sections.add(
            "Thông tin yêu cầu",
            listOf(
                "Cửa hàng: " + RepairUi.field(obj, "shopName"),
                "Trạng thái: " + RepairUi.status(RepairUi.number(obj, "status")),
                "Ngày tạo: " + date(RepairUi.field(obj, "createdAt")),
            ),
        )
        val address = RepairUi.obj(obj, "address")
        val addressText =
            listOf("addressLine", "wardName", "provinceName")
                .map { RepairUi.field(address, it) }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(", ")
        sections.add(
            "Địa chỉ và hình thức sửa chữa",
            listOf(
                    if (RepairUi.number(obj, "repairMethod") == 1) "Sửa tại nhà"
                    else "Mang đến cửa hàng",
                    addressText,
                )
                .filter { it.isNotBlank() },
        )
        sections.add(
            "Dịch vụ và tình trạng thiết bị",
            listOf(RepairUi.field(obj, "description")).filter { it.isNotBlank() } +
                array(obj, "services").map { service ->
                    listOf("serviceName", "description", "note")
                        .map { RepairUi.field(service, it) }
                        .filter { it.isNotBlank() }
                        .joinToString("\n")
                },
        )
        val images = array(obj, "images")
        sections.body("Hình ảnh thiết bị") { box ->
            if (images.isEmpty())
                box.addView(
                    RepairUi.text(
                        this,
                        "Chưa có ảnh đính kèm.",
                        color = getColor(com.example.fixnear.R.color.text_primary_card),
                    )
                )
            images.forEach { image ->
                RepairRequestPhotos.add(
                    this,
                    box,
                    RepairUi.field(image, "imageUrl"),
                    RepairUi.field(image, "caption"),
                )
            }
        }
        sections.add(
            "Thời gian mong muốn",
            listOf(
                "Ngày: " +
                    RepairUi.field(obj, "preferredDate").take(10).ifBlank { "Chưa cung cấp" },
                "Khung giờ: " +
                    listOf("preferredTimeFrom", "preferredTimeTo")
                        .map { RepairUi.field(obj, it).take(5) }
                        .filter { it.isNotBlank() }
                        .joinToString(" – ")
                        .ifBlank { "Chưa cung cấp" },
            ),
        )
        fun schedules(key: String) =
            array(obj, key).map { item ->
                listOf(
                        com.example.fixnear.features.customer.schedule.ScheduleDisplay.time(
                            RepairUi.field(item, "startTime")
                        ) +
                            " – " +
                            com.example.fixnear.features.customer.schedule.ScheduleDisplay.time(
                                RepairUi.field(item, "endTime")
                            ),
                        RepairUi.field(item, "technicianName"),
                        RepairUi.field(item, "cancelReason"),
                    )
                    .filter { it.isNotBlank() }
                    .joinToString("\n")
            }
        val currentSchedules = array(obj, "schedules")
        if (currentSchedules.any { RepairUi.field(it, "customerConfirmedAt").isBlank() })
            expanded.add("Lịch hẹn sửa chữa hiện tại")
        sections.body("Lịch hẹn sửa chữa hiện tại") { box ->
            if (currentSchedules.isEmpty())
                box.addView(
                    RepairUi.text(
                        this,
                        "Chưa có lịch hẹn.",
                        color = getColor(com.example.fixnear.R.color.text_primary_card),
                    )
                )
            currentSchedules.forEach { item ->
                box.addView(
                    RepairUi.text(
                        this,
                        date(RepairUi.field(item, "startTime")) +
                            "\n" +
                            date(RepairUi.field(item, "endTime")) +
                            "\nKỹ thuật viên: " +
                            RepairUi.field(item, "technicianName"),
                        color = getColor(com.example.fixnear.R.color.text_primary_card),
                    )
                )
                val confirmed = RepairUi.field(item, "customerConfirmedAt").isNotBlank()
                box.addView(
                    RepairUi.text(
                        this,
                        if (confirmed) "Đã xác nhận lịch" else "Chờ bạn xác nhận",
                        color = getColor(com.example.fixnear.R.color.accent_brown),
                    )
                )
                if (
                    !confirmed &&
                        RepairUi.number(obj, "status") == 4 &&
                        RepairUi.number(item, "status") in 1..2
                ) {
                    listOf(true, false).forEach { accept ->
                        box.addView(
                            com.google.android.material.button.MaterialButton(this).apply {
                                text = if (accept) "Xác nhận lịch" else "Từ chối và ghi lý do"
                                isAllCaps = false
                                isEnabled =
                                    !accept ||
                                        com.example.fixnear.features.customer.schedule
                                            .ScheduleDisplay
                                            .isFuture(RepairUi.field(item, "startTime"))
                                backgroundTintList =
                                    android.content.res.ColorStateList.valueOf(
                                        getColor(
                                            if (accept) com.example.fixnear.R.color.accent_gold
                                            else com.example.fixnear.R.color.card_cream_variant
                                        )
                                    )
                                setTextColor(
                                    getColor(com.example.fixnear.R.color.text_primary_card)
                                )
                                setOnClickListener {
                                    com.example.fixnear.features.customer.schedule.ScheduleActions
                                        .respond(
                                            this@CustomerRepairDetailActivity,
                                            repairRequestId,
                                            RepairUi.number(item, "repairScheduleId"),
                                            accept,
                                        ) {
                                            loadDetail()
                                        }
                                }
                            }
                        )
                    }
                }
            }
        }
        sections.add("Lịch sử lịch hẹn", schedules("scheduleHistory"))
        binding.btnQuotes.text = "Báo giá của yêu cầu"
    }
}
