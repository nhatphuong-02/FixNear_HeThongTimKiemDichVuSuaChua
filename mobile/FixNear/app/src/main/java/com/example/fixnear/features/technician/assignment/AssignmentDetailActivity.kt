package com.example.fixnear.features.technician.assignment

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.constants.repair.AssignStatus
import com.example.fixnear.core.constants.repair.RepairStatus
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.data.dto.chat.ChatConversationCreate
import com.example.fixnear.data.dto.repair.SurveyRequest
import com.example.fixnear.data.dto.repair.TechnicianAssignment
import com.example.fixnear.databinding.ActivityAssignmentDetailBinding
import com.example.fixnear.features.shared.chat.ChatUi
import com.example.fixnear.features.shared.chat.CustomerChatActivity
import com.example.fixnear.features.technician.invoice.TechnicianInvoiceActivity
import com.example.fixnear.features.technician.payment.TechnicianPaymentActivity
import com.example.fixnear.features.technician.quote.CreateQuoteActivity
import com.example.fixnear.features.technician.quote.QuoteDetailActivity
import com.example.fixnear.features.technician.repair.RepairProgressActivity
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

class AssignmentDetailActivity : AppCompatActivity() {

    private val detailRenderer by lazy { AssignmentDetailRenderer(binding) }
    private val actionRenderer by lazy { AssignmentActionRenderer(binding, btnGroupChat) }

    private fun detailUiState() =
        AssignmentDetailUiState(
            currentAssignment,
            currentRepairStatus,
            hasFreshAssignment,
            surveyStateLoaded,
            surveyExists,
            isLoading || isSubmitting || isOpeningChat || isLoadingQuotes,
        )

    private lateinit var binding: ActivityAssignmentDetailBinding

    private lateinit var btnGroupChat: TextView

    private var assignmentId = -1

    private var currentAssignment: TechnicianAssignment? = null

    private var currentRepairStatus = -1

    private var isLoading = false

    private var isSubmitting = false

    private var isOpeningChat = false

    private var hasFreshAssignment = false

    // Trang thai bao cao lay tu Backend
    private var surveyExists = false
    private var surveyStateLoaded = false
    private var isLoadingQuotes = false

    // ====================================
    // ON CREATE
    // ====================================

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        binding = ActivityAssignmentDetailBinding.inflate(layoutInflater)

        setContentView(binding.root)

        btnGroupChat = binding.btnGroupChat

        assignmentId = intent.getIntExtra("assignmentId", -1)

        // QUAY LAI
        binding.btnBack.setOnClickListener { finish() }

        // BAT DAU KHAO SAT
        binding.btnStartSurvey.setOnClickListener { startSurvey() }

        // LUU KHAO SAT
        binding.btnSaveSurvey.setOnClickListener { submitSurvey() }

        // TAO BAO GIA
        binding.btnCreateQuote.setOnClickListener { openCreateQuote() }

        binding.btnViewRepairQuotes.setOnClickListener { openSavedQuotes() }

        // NHAN TIN NHOM
        btnGroupChat.setOnClickListener { openGroupChat() }

        // QUAN LY SUA CHUA
        binding.btnRepairProgress.setOnClickListener {
            if (isOpeningChat) {
                return@setOnClickListener
            }

            val assignment = currentAssignment

            if (assignment == null || assignment.repairRequestId <= 0) {

                Toast.makeText(this, "Chưa có thông tin yêu cầu sửa chữa", Toast.LENGTH_SHORT)
                    .show()
            } else {

                val intent =
                    Intent(this@AssignmentDetailActivity, RepairProgressActivity::class.java)

                intent.putExtra("repairRequestId", assignment.repairRequestId)

                startActivity(intent)
            }
        }

        // UI06 - MO MAN HINH HOA DON
        binding.btnViewInvoice.setOnClickListener {
            if (isOpeningChat) {
                return@setOnClickListener
            }

            val repairRequestId = currentAssignment?.repairRequestId ?: -1

            if (repairRequestId <= 0) {

                showMessage("Chưa có thông tin yêu cầu sửa chữa")

                return@setOnClickListener
            }

            val intent =
                Intent(this@AssignmentDetailActivity, TechnicianInvoiceActivity::class.java).apply {
                    putExtra("repairRequestId", repairRequestId)
                }

            startActivity(intent)
        }

        // UI07 - MO MAN HINH THANH TOAN
        binding.btnViewPayment.setOnClickListener {
            if (isOpeningChat) {
                return@setOnClickListener
            }

            val repairRequestId = currentAssignment?.repairRequestId ?: -1

            if (repairRequestId <= 0) {

                showMessage("Chưa có thông tin yêu cầu sửa chữa")

                return@setOnClickListener
            }

            val intent =
                Intent(this@AssignmentDetailActivity, TechnicianPaymentActivity::class.java).apply {
                    putExtra("repairRequestId", repairRequestId)
                }

            startActivity(intent)
        }

        if (assignmentId <= 0) {

            showMessage("Không tìm thấy mã công việc")

            finish()

            return
        }

        actionRenderer.hideAllActions()

        loadAssignmentDetail()
    }

    // ====================================
    // ON RESUME
    // ====================================

    override fun onResume() {

        super.onResume()

        if (
            assignmentId > 0 &&
                currentAssignment != null &&
                !isLoading &&
                !isSubmitting &&
                !isOpeningChat
        ) {

            loadAssignmentDetail()
        }
    }

    // ====================================
    // ON RESTART
    // ====================================

    override fun onRestart() {

        super.onRestart()

        if (assignmentId > 0 && !isFinishing) {

            loadAssignmentDetail()
        }
    }

    // ====================================
    // LOAD ASSIGNMENT DETAIL
    // ====================================

    private fun loadAssignmentDetail() {

        if (isLoading || isSubmitting || isOpeningChat) return

        isLoading = true

        hasFreshAssignment = false
        surveyExists = false
        surveyStateLoaded = false

        actionRenderer.updateEnabled(detailUiState())

        actionRenderer.hideAllActions()

        lifecycleScope.launch {
            try {

                val response = RetrofitClient.technicianApi.getAssignment(assignmentId)

                if (response.isSuccessful) {

                    val assignment = response.body()?.data

                    if (assignment == null) {

                        currentAssignment = null

                        currentRepairStatus = -1

                        showMessage("Không tìm thấy dữ liệu công việc")
                    } else {

                        currentAssignment = assignment

                        currentRepairStatus = assignment.repairStatus

                        detailRenderer.bindAssignmentData(assignment)

                        detailRenderer.bindRepairStatus(assignment.repairStatus)

                        hasFreshAssignment = true
                        if (
                            assignment.assignmentStatus == AssignStatus.ACCEPTED &&
                                assignment.repairStatus in 5..10
                        ) {
                            loadSavedSurvey(assignment.repairRequestId)
                        }
                    }
                } else {

                    showMessage(
                        getHttpErrorMessage(response.code(), response.errorBody()?.string())
                    )
                }
            } catch (e: CancellationException) {

                throw e
            } catch (e: IOException) {

                showMessage("Không thể kết nối Backend. " + "Vui lòng kiểm tra mạng.")
            } catch (e: Exception) {

                showMessage(e.message ?: "Không thể tải chi tiết công việc")
            } finally {

                isLoading = false

                actionRenderer.render(detailUiState())

                actionRenderer.updateEnabled(detailUiState())
            }
        }
    }

    // ====================================
    // DOC BAO CAO KHAO SAT TU BACKEND
    // ====================================

    private suspend fun loadSavedSurvey(repairRequestId: Int) {

        surveyExists = false
        surveyStateLoaded = false

        try {

            val response = RetrofitClient.technicianApi.getSurveyReport(repairRequestId)

            if (response.isSuccessful) {

                val report = response.body()?.data

                if (
                    report == null ||
                        report.repairReportId <= 0 ||
                        report.repairRequestId != repairRequestId
                ) {
                    showMessage("Dữ liệu báo cáo khảo sát không hợp lệ.")
                    return
                }

                surveyExists = true
                surveyStateLoaded = true

                binding.edtDiagnosis.setText(report.diagnosis)

                binding.edtRecommendation.setText(report.recommendation.orEmpty())
            } else if (response.code() == 404) {

                val message =
                    try {

                        JSONObject(response.errorBody()?.string() ?: "{}").optString("message")
                    } catch (_: Exception) {
                        ""
                    }

                if (message == "Chưa có báo cáo khảo sát") {

                    surveyExists = false
                    surveyStateLoaded = true
                } else {

                    showMessage("Không thể xác minh báo cáo khảo sát.")
                }
            } else {

                showMessage("Không tải được báo cáo khảo sát " + "(HTTP ${response.code()}).")
            }
        } catch (e: CancellationException) {

            throw e
        } catch (_: Exception) {

            showMessage(
                "Không thể tải báo cáo khảo sát. " + "Vui lòng mở lại công việc để thử lại."
            )
        }
    }

    // ====================================
    // MO NHOM TRO CHUYEN
    // ====================================

    private fun openGroupChat() {

        if (isLoading || isSubmitting || isOpeningChat) return

        val assignment = currentAssignment

        if (assignment == null || !hasFreshAssignment) {

            showMessage("Chưa tải được thông tin công việc mới nhất.")

            return
        }

        // CHI TECHNICIAN DA NHAN VIEC MOI DUOC CHAT

        if (assignment.assignmentStatus != AssignStatus.ACCEPTED) {

            showMessage("Bạn cần chấp nhận công việc trước khi nhắn tin.")

            return
        }

        val repairRequestId = assignment.repairRequestId

        if (repairRequestId <= 0) {

            showMessage("Yêu cầu sửa chữa không hợp lệ.")

            return
        }

        // LAY JWT TU SESSION MANAGER

        val token = ChatUi.token(this)

        if (token.isNullOrBlank()) {

            showMessage("Vui lòng đăng nhập lại.")

            return
        }

        // KHOA CAC THAO TAC KHI DANG MO CHAT

        isOpeningChat = true

        actionRenderer.updateEnabled(detailUiState())

        btnGroupChat.text = "Đang mở hội thoại..."

        lifecycleScope.launch {
            var shouldReload = false

            try {

                // TAO HOAC LAY HOI THOAI HIEN CO

                val response =
                    RetrofitClient.customerChatApi.create(
                        token,
                        ChatConversationCreate(repairRequestId = repairRequestId),
                    )

                if (response.isSuccessful) {

                    val result = response.body()

                    val conversationId = result?.conversationId ?: 0

                    if (conversationId <= 0) {

                        showMessage("Không tìm thấy hội thoại hợp lệ.")

                        return@launch
                    }

                    // KIEM TRA ACTIVITY CON HOAT DONG

                    if (isFinishing || isDestroyed) {

                        return@launch
                    }

                    // MO GIAO DIEN CHAT DUNG CHUNG

                    val intent =
                        Intent(this@AssignmentDetailActivity, CustomerChatActivity::class.java)
                            .apply { putExtra("CONVERSATION_ID", conversationId) }

                    startActivity(intent)
                } else {

                    val defaultMessage =
                        when (response.code()) {
                            401 -> "Phiên đăng nhập đã hết hạn."

                            403 -> "Bạn không có quyền tham gia hội thoại."

                            404 -> "Không tìm thấy yêu cầu sửa chữa."

                            409 -> "Hội thoại đang có xung đột dữ liệu."

                            else -> "Không thể mở nhóm trò chuyện."
                        }

                    val errorBody = response.errorBody()?.string()

                    val message =
                        try {

                            if (errorBody.isNullOrBlank()) {

                                defaultMessage
                            } else {

                                JSONObject(errorBody).optString("message", defaultMessage).ifBlank {
                                    defaultMessage
                                }
                            }
                        } catch (_: Exception) {

                            defaultMessage
                        }

                    showMessage(message)

                    if (
                        response.code() == 403 || response.code() == 404 || response.code() == 409
                    ) {

                        shouldReload = true
                    }
                }
            } catch (e: CancellationException) {

                throw e
            } catch (e: IOException) {

                showMessage("Không thể kết nối Backend. " + "Vui lòng thử lại.")
            } catch (e: Exception) {

                showMessage(e.message ?: "Không thể mở nhóm trò chuyện.")
            } finally {

                isOpeningChat = false

                btnGroupChat.text = "Nhắn tin nhóm"

                actionRenderer.updateEnabled(detailUiState())
            }

            if (shouldReload && !isFinishing && !isDestroyed) {

                loadAssignmentDetail()
            }
        }
    }

    // ====================================
    // START SURVEY
    // ====================================

    private fun startSurvey() {

        val assignment = currentAssignment
        if (!hasFreshAssignment) {

            showMessage("Chưa tải được trạng thái công việc mới nhất.")

            return
        }
        if (assignment == null) {

            showMessage("Chưa tải thông tin công việc")

            return
        }

        if (isLoading || isSubmitting || isOpeningChat) return

        if (
            assignment.assignmentStatus != AssignStatus.ACCEPTED ||
                currentRepairStatus != RepairStatus.ASSIGNED
        ) {

            showMessage("Công việc chưa đủ điều kiện khảo sát")

            return
        }

        isSubmitting = true

        actionRenderer.updateEnabled(detailUiState())

        lifecycleScope.launch {
            try {

                val response = RetrofitClient.technicianApi.startSurvey(assignment.repairRequestId)

                if (response.isSuccessful) {

                    showMessage(response.body()?.message ?: "Bắt đầu khảo sát thành công")

                    // CAP NHAT TRANG THAI TAM THOI

                    currentRepairStatus = RepairStatus.INSPECTING

                    detailRenderer.bindRepairStatus(currentRepairStatus)
                } else {

                    showMessage(
                        getHttpErrorMessage(response.code(), response.errorBody()?.string())
                    )
                }
            } catch (e: CancellationException) {

                throw e
            } catch (e: IOException) {

                showMessage("Không thể kết nối Backend")
            } catch (e: Exception) {

                showMessage(e.message ?: "Không thể bắt đầu khảo sát")
            } finally {

                isSubmitting = false

                actionRenderer.render(detailUiState())

                actionRenderer.updateEnabled(detailUiState())

                // LAY LAI TRANG THAI THUC TE

                if (!isFinishing && !isDestroyed) {

                    loadAssignmentDetail()
                }
            }
        }
    }

    // ====================================
    // SUBMIT SURVEY
    // ====================================

    private fun submitSurvey() {

        val assignment = currentAssignment
        if (!hasFreshAssignment || !surveyStateLoaded) {

            showMessage("Chưa xác minh được trạng thái khảo sát.")

            return
        }

        if (surveyExists) {

            showMessage("Công việc đã có báo cáo khảo sát.")

            return
        }

        if (assignment == null) {

            showMessage("Chưa tải thông tin công việc")

            return
        }

        if (isLoading || isSubmitting || isOpeningChat) return

        if (
            assignment.assignmentStatus != AssignStatus.ACCEPTED ||
                currentRepairStatus != RepairStatus.INSPECTING
        ) {

            showMessage("Công việc không ở trạng thái khảo sát")

            return
        }

        val diagnosis = binding.edtDiagnosis.text.toString().trim()

        val recommendation = binding.edtRecommendation.text.toString().trim()

        // VALIDATE DIAGNOSIS

        if (diagnosis.length !in 5..2000) {

            binding.edtDiagnosis.error = "Chẩn đoán phải từ 5 đến 2000 ký tự"

            binding.edtDiagnosis.requestFocus()

            return
        }

        // VALIDATE RECOMMENDATION

        if (recommendation.length > 1000) {

            binding.edtRecommendation.error = "Đề xuất tối đa 1000 ký tự"

            binding.edtRecommendation.requestFocus()

            return
        }

        val request =
            SurveyRequest(diagnosis = diagnosis, recommendation = recommendation.ifBlank { null })

        isSubmitting = true

        actionRenderer.updateEnabled(detailUiState())

        lifecycleScope.launch {
            try {

                val response =
                    RetrofitClient.technicianApi.submitSurvey(assignment.repairRequestId, request)

                if (response.isSuccessful) {

                    showMessage(response.body()?.message ?: "Lưu khảo sát thành công")

                    // BACKEND VAN GIU REPAIR STATUS = 5
                    // SAU KHI LUU BAO CAO KHAO SAT

                } else {

                    showMessage(
                        getHttpErrorMessage(response.code(), response.errorBody()?.string())
                    )
                }
            } catch (e: CancellationException) {

                throw e
            } catch (e: IOException) {

                showMessage("Không thể kết nối Backend")
            } catch (e: Exception) {

                showMessage(e.message ?: "Không thể lưu khảo sát")
            } finally {

                isSubmitting = false

                actionRenderer.render(detailUiState())

                actionRenderer.updateEnabled(detailUiState())

                if (!isFinishing && !isDestroyed) {

                    loadAssignmentDetail()
                }
            }
        }
    }

    private fun openSavedQuotes() {

        if (isLoading || isSubmitting || isOpeningChat || isLoadingQuotes || !hasFreshAssignment)
            return

        val assignment = currentAssignment ?: return

        if (assignment.assignmentStatus != AssignStatus.ACCEPTED) return

        val repairRequestId = assignment.repairRequestId

        if (repairRequestId <= 0) return

        isLoadingQuotes = true

        actionRenderer.updateEnabled(detailUiState())

        binding.btnViewRepairQuotes.text = "Đang tải báo giá..."

        lifecycleScope.launch {
            try {

                val response = RetrofitClient.technicianApi.getRepairQuotes(repairRequestId)

                if (!response.isSuccessful) {

                    showMessage(
                        getHttpErrorMessage(response.code(), response.errorBody()?.string())
                    )

                    return@launch
                }

                val result = response.body()

                if (result == null) {

                    showMessage("Dữ liệu báo giá không hợp lệ.")

                    return@launch
                }

                val quotes =
                    result.data
                        .filter { it.quoteId > 0 && it.repairRequestId == repairRequestId }
                        .distinctBy { it.quoteId }

                if (quotes.isEmpty()) {

                    showMessage("Công việc chưa có báo giá.")

                    return@launch
                }

                if (isFinishing || isDestroyed) {
                    return@launch
                }

                val labels =
                    quotes
                        .map { quote ->
                            val type =
                                if (quote.isSupplemental) {
                                    "Báo giá bổ sung"
                                } else {
                                    "Báo giá ban đầu"
                                }

                            val payable =
                                quote.totalAmount?.let {
                                    it +
                                        if (quote.isSupplemental) 0.0
                                        else (quote.travelFee ?: 0.0) + (quote.platformFee ?: 0.0)
                                }
                            val money =
                                payable
                                    ?.let {
                                        java.text.NumberFormat.getNumberInstance(
                                                java.util.Locale.forLanguageTag("vi-VN")
                                            )
                                            .format(it) + " đ · "
                                    }
                                    .orEmpty()
                            "$type · $money${com.example.fixnear.features.customer.quote.QuoteUi.status(quote.status)}"
                        }
                        .toTypedArray()

                com.example.fixnear.core.ui.CreamDialogs.builder(this@AssignmentDetailActivity)
                    .setTitle("Báo giá của công việc")
                    .setItems(labels) { _, position ->
                        val quote = quotes[position]

                        val intent =
                            Intent(this@AssignmentDetailActivity, QuoteDetailActivity::class.java)
                                .apply { putExtra("quoteId", quote.quoteId) }

                        startActivity(intent)
                    }
                    .setNegativeButton("Đóng", null)
                    .show()
            } catch (e: CancellationException) {

                throw e
            } catch (_: Exception) {

                showMessage("Không thể tải danh sách báo giá.")
            } finally {

                isLoadingQuotes = false

                binding.btnViewRepairQuotes.text = "Xem báo giá đã lập"

                actionRenderer.updateEnabled(detailUiState())
            }
        }
    }

    // ====================================
    // OPEN UI03 - CREATE QUOTE
    // ====================================

    private fun openCreateQuote() {

        val assignment = currentAssignment
        if (!hasFreshAssignment || !surveyStateLoaded || !surveyExists) {

            showMessage("Cần hoàn thành khảo sát trước khi lập báo giá.")

            return
        }
        if (assignment == null) {

            showMessage("Chưa tải thông tin công việc")

            return
        }

        if (isLoading || isSubmitting || isOpeningChat) return

        if (assignment.assignmentStatus != AssignStatus.ACCEPTED) {

            showMessage("Bạn chưa được phép tạo báo giá")

            return
        }

        if (currentRepairStatus != RepairStatus.INSPECTING) {

            showMessage("Trạng thái hiện tại không cho phép " + "tạo báo giá ban đầu")

            return
        }

        if (assignment.repairRequestId <= 0 || assignment.shopId <= 0) {

            showMessage("Thiếu thông tin yêu cầu sửa chữa hoặc cửa hàng")

            return
        }

        // BACKEND SE KIEM TRA BAO CAO KHAO SAT
        // TRUOC KHI CHO PHEP TAO BAO GIA

        val intent =
            Intent(this, CreateQuoteActivity::class.java).apply {
                putExtra("repairRequestId", assignment.repairRequestId)

                putExtra("shopId", assignment.shopId)
            }

        if (intent.resolveActivity(packageManager) == null) {

            showMessage("UI03 chưa được đăng ký trong AndroidManifest")

            return
        }

        startActivity(intent)
    }

    // ====================================
    // BIND ASSIGNMENT DATA
    // ====================================

    private fun getHttpErrorMessage(statusCode: Int, errorBody: String?): String {

        val backendMessage =
            try {

                JSONObject(errorBody ?: "{}").optString("message")
            } catch (_: Exception) {

                ""
            }

        return when (statusCode) {
            400 -> backendMessage.ifBlank { "Dữ liệu không hợp lệ." }

            401 -> "Phiên đăng nhập đã hết hạn. " + "Vui lòng đăng nhập lại."

            403 -> "Bạn không có quyền thực hiện thao tác này."

            404 -> "Không tìm thấy công việc hoặc yêu cầu sửa chữa."

            409 ->
                backendMessage.ifBlank {
                    "Trạng thái công việc đã thay đổi. " + "Vui lòng kiểm tra lại."
                }

            else -> backendMessage.ifBlank { "Lỗi Backend (HTTP $statusCode)" }
        }
    }

    // ====================================
    // SHOW MESSAGE
    // ====================================

    private fun showMessage(message: String) {

        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
