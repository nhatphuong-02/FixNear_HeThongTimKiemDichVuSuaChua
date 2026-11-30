package com.example.fixnear.ui.account

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.R
import com.example.fixnear.data.local.SessionManager
import com.example.fixnear.data.remote.RetrofitClient
import com.example.fixnear.ui.assignment.TechnicianInvitation
import com.example.fixnear.ui.assignment.TechnicianInvitationStatus
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

class TechnicianInvitationsActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager

    private lateinit var adapter: TechnicianInvitationAdapter

    // =====================================
    // CAC THANH PHAN GIAO DIEN
    // =====================================

    private lateinit var btnBack: View

    private lateinit var btnRefresh: View

    private lateinit var btnRetry: View

    private lateinit var layoutContent: View

    private lateinit var layoutLoading: View

    private lateinit var layoutEmpty: View

    private lateinit var layoutError: View

    private lateinit var tvLoadingMessage: TextView

    private lateinit var tvError: TextView

    private lateinit var tvEmpty: TextView

    private lateinit var tvTotalInvitations: TextView

    private lateinit var tvPendingInvitations: TextView

    private lateinit var tvAcceptedInvitations: TextView

    private lateinit var chipGroupFilter: ChipGroup

    private lateinit var rvInvitations: RecyclerView

    // =====================================
    // DU LIEU
    // =====================================

    private var allInvitations:
            List<TechnicianInvitation> = emptyList()

    private var selectedStatus: Int? = null

    private var isLoading = false

    private var isSubmitting = false

    private var isConfirming = false

    private var hasLoaded = false

    // =====================================
    // ON CREATE
    // =====================================

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContentView(
            R.layout.activity_technician_invitations
        )

        sessionManager = SessionManager(this)

        if (!sessionManager.isLoggedIn() ||
            sessionManager.getRoleType() != 3
        ) {
            finish()
            return
        }

        setupViews()

        setupRecyclerView()

        setupEvents()

        loadInvitations()
    }

    // =====================================
    // ON RESUME
    // =====================================

    override fun onResume() {

        super.onResume()

        if (hasLoaded &&
            !isLoading &&
            !isSubmitting
        ) {

            updateStatistics()

            applyFilter()
        }
    }

    // =====================================
    // ANH XA GIAO DIEN
    // =====================================

    private fun setupViews() {

        btnBack = findViewById(
            R.id.btnBackInvitations
        )

        btnRefresh = findViewById(
            R.id.btnRefreshInvitations
        )

        btnRetry = findViewById(
            R.id.btnRetryInvitations
        )

        layoutContent = findViewById(
            R.id.layoutInvitationsContent
        )

        layoutLoading = findViewById(
            R.id.layoutInvitationsLoading
        )

        layoutEmpty = findViewById(
            R.id.layoutInvitationsEmpty
        )

        layoutError = findViewById(
            R.id.layoutInvitationsError
        )

        tvLoadingMessage = findViewById(
            R.id.tvInvitationsLoadingMessage
        )

        tvError = findViewById(
            R.id.tvInvitationsError
        )

        tvEmpty = findViewById(
            R.id.tvInvitationsEmpty
        )

        tvTotalInvitations = findViewById(
            R.id.tvTotalInvitations
        )

        tvPendingInvitations = findViewById(
            R.id.tvPendingInvitations
        )

        tvAcceptedInvitations = findViewById(
            R.id.tvAcceptedInvitations
        )

        chipGroupFilter = findViewById(
            R.id.chipGroupInvitationFilter
        )

        rvInvitations = findViewById(
            R.id.rvTechnicianInvitations
        )
    }

    // =====================================
    // KHOI TAO RECYCLERVIEW
    // =====================================

    private fun setupRecyclerView() {

        adapter = TechnicianInvitationAdapter(

            onAcceptClick = { invitation ->

                confirmAcceptInvitation(invitation)
            },

            onRejectClick = { invitation ->

                confirmRejectInvitation(invitation)
            }
        )

        rvInvitations.layoutManager =
            LinearLayoutManager(this)

        rvInvitations.adapter = adapter
    }

    // =====================================
    // SU KIEN GIAO DIEN
    // =====================================

    private fun setupEvents() {

        btnBack.setOnClickListener {

            if (!isSubmitting) {

                finish()
            }
        }

        btnRefresh.setOnClickListener {

            loadInvitations()
        }

        btnRetry.setOnClickListener {

            loadInvitations()
        }

        chipGroupFilter.check(
            R.id.chipInvitationAll
        )

        chipGroupFilter.setOnCheckedChangeListener {
                _, checkedId ->

            selectedStatus = when (checkedId) {

                R.id.chipInvitationPending ->
                    TechnicianInvitationStatus.PENDING

                R.id.chipInvitationAccepted ->
                    TechnicianInvitationStatus.ACCEPTED

                R.id.chipInvitationRejected ->
                    TechnicianInvitationStatus.REJECTED

                R.id.chipInvitationExpired ->
                    TechnicianInvitationStatus.EXPIRED

                R.id.chipInvitationCancelled ->
                    TechnicianInvitationStatus.CANCELLED

                else -> null
            }

            if (hasLoaded && !isLoading) {

                updateStatistics()

                applyFilter()
            }
        }

        onBackPressedDispatcher.addCallback(

            this,

            object : OnBackPressedCallback(true) {

                override fun handleOnBackPressed() {

                    if (!isSubmitting) {

                        finish()

                    } else {

                        showMessage(
                            "Đang xử lý lời mời hợp tác."
                        )
                    }
                }
            }
        )
    }

    // =====================================
    // TAI DANH SACH LOI MOI
    // =====================================

    private fun loadInvitations() {

        if (isLoading ||
            isSubmitting ||
            isConfirming
        ) return

        isLoading = true

        hasLoaded = false

        showLoading()

        lifecycleScope.launch {

            try {

                val invitations =
                    loadAllInvitationPages()

                allInvitations = invitations

                hasLoaded = true

                updateStatistics()

                showContent()

                applyFilter()

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                allInvitations = emptyList()

                hasLoaded = false

                adapter.submitList(emptyList())

                showError(
                    e.message
                        ?: "Không thể tải danh sách lời mời. " +
                        "Vui lòng thử lại."
                )

            } finally {

                isLoading = false

                updateControlState()
            }
        }
    }

    // =====================================
    // TAI DAY DU CAC TRANG
    // =====================================

    private suspend fun loadAllInvitationPages():
            List<TechnicianInvitation> {

        val result =
            mutableListOf<TechnicianInvitation>()

        var page = 1

        var totalPages = 1

        var expectedTotal: Int? = null

        do {

            tvLoadingMessage.text =
                "Đang tải lời mời hợp tác - trang $page..."

            val response =
                RetrofitClient.technicianApi
                    .getMyInvitations(

                        page = page,

                        pageSize = 50
                    )

            val body = response.body()

            if (!response.isSuccessful ||
                body == null
            ) {

                throw IllegalStateException(
                    getErrorMessage(

                        response.errorBody()?.string(),

                        "Không thể tải danh sách lời mời."
                    )
                )
            }

            // Kiem tra du lieu phan trang
            if (body.page != page ||
                body.total < 0 ||
                body.totalPages < 0
            ) {

                throw IllegalStateException(
                    "Dữ liệu phân trang lời mời không hợp lệ."
                )
            }

            if (expectedTotal == null) {

                expectedTotal = body.total

            } else if (expectedTotal != body.total) {

                throw IllegalStateException(
                    "Danh sách lời mời vừa thay đổi. " +
                            "Vui lòng thử lại."
                )
            }

            result.addAll(body.data)

            totalPages = body.totalPages

            page++

        } while (page <= totalPages)

        val distinctInvitations =
            result.distinctBy {
                it.invitationId
            }

        if (distinctInvitations.size != expectedTotal) {

            throw IllegalStateException(
                "Danh sách lời mời chưa được tải đầy đủ."
            )
        }

        // Giu nguyen thu tu moi nhat tu Backend
        return distinctInvitations
    }

    // =====================================
    // THONG KE LOI MOI
    // =====================================

    private fun updateStatistics() {

        val total = allInvitations.size

        val pending = allInvitations.count {

            TechnicianInvitationAdapter
                .getEffectiveStatus(it) ==
                    TechnicianInvitationStatus.PENDING
        }

        val accepted = allInvitations.count {

            TechnicianInvitationAdapter
                .getEffectiveStatus(it) ==
                    TechnicianInvitationStatus.ACCEPTED
        }

        tvTotalInvitations.text =
            total.toString()

        tvPendingInvitations.text =
            pending.toString()

        tvAcceptedInvitations.text =
            accepted.toString()
    }

    // =====================================
    // LOC LOI MOI THEO TRANG THAI
    // =====================================

    private fun applyFilter() {

        if (!hasLoaded) return

        val filteredInvitations =
            if (selectedStatus == null) {

                allInvitations

            } else {

                allInvitations.filter { invitation ->

                    TechnicianInvitationAdapter
                        .getEffectiveStatus(invitation) ==
                            selectedStatus
                }
            }

        adapter.submitList(
            filteredInvitations
        )

        val isEmpty =
            filteredInvitations.isEmpty()

        layoutEmpty.visibility =
            if (isEmpty) {

                View.VISIBLE

            } else {

                View.GONE
            }

        rvInvitations.visibility =
            if (isEmpty) {

                View.GONE

            } else {

                View.VISIBLE
            }

        tvEmpty.text =
            when (selectedStatus) {

                TechnicianInvitationStatus.PENDING ->
                    "Không có lời mời đang chờ"

                TechnicianInvitationStatus.ACCEPTED ->
                    "Chưa có lời mời được chấp nhận"

                TechnicianInvitationStatus.REJECTED ->
                    "Chưa có lời mời bị từ chối"

                TechnicianInvitationStatus.EXPIRED ->
                    "Không có lời mời hết hạn"

                TechnicianInvitationStatus.CANCELLED ->
                    "Không có lời mời đã hủy"

                else ->
                    "Chưa có lời mời hợp tác"
            }
    }

    // =====================================
    // KIEM TRA LOI MOI HIEN TAI
    // =====================================

    private fun getCurrentInvitation(
        invitationId: Int
    ): TechnicianInvitation? {

        return allInvitations.firstOrNull {

            it.invitationId == invitationId
        }
    }

    // =====================================
    // XAC NHAN CHAP NHAN LOI MOI
    // =====================================

    private fun confirmAcceptInvitation(
        invitation: TechnicianInvitation
    ) {

        if (isLoading ||
            isSubmitting ||
            isConfirming ||
            !hasLoaded
        ) return

        val current =
            getCurrentInvitation(
                invitation.invitationId
            ) ?: return

        if (!TechnicianInvitationAdapter
                .canRespond(current)
        ) {

            showMessage(
                "Lời mời không còn đủ điều kiện phản hồi."
            )

            updateStatistics()

            applyFilter()

            return
        }

        isConfirming = true

        val dialog = MaterialAlertDialogBuilder(this)

            .setTitle("Chấp nhận lời mời")

            .setMessage(
                "Bạn có muốn tham gia hợp tác với " +
                        "cửa hàng ${current.shopName} không?\n\n" +
                        "Mỗi kỹ thuật viên chỉ được hợp tác " +
                        "với một cửa hàng tại một thời điểm."
            )

            .setNegativeButton(
                "Hủy",
                null
            )

            .setPositiveButton(
                "Chấp nhận"
            ) { _, _ ->

                isConfirming = false

                submitInvitationResponse(

                    invitationId = current.invitationId,

                    accept = true
                )
            }

            .create()

        dialog.setOnDismissListener {

            isConfirming = false
        }

        dialog.show()
    }

    // =====================================
    // XAC NHAN TU CHOI LOI MOI
    // =====================================

    private fun confirmRejectInvitation(
        invitation: TechnicianInvitation
    ) {

        if (isLoading ||
            isSubmitting ||
            isConfirming ||
            !hasLoaded
        ) return

        val current =
            getCurrentInvitation(
                invitation.invitationId
            ) ?: return

        if (!TechnicianInvitationAdapter
                .canRespond(current)
        ) {

            showMessage(
                "Lời mời không còn đủ điều kiện phản hồi."
            )

            updateStatistics()

            applyFilter()

            return
        }

        isConfirming = true

        val dialog = MaterialAlertDialogBuilder(this)

            .setTitle("Từ chối lời mời")

            .setMessage(
                "Bạn có chắc chắn muốn từ chối " +
                        "lời mời hợp tác từ " +
                        "${current.shopName} không?"
            )

            .setNegativeButton(
                "Hủy",
                null
            )

            .setPositiveButton(
                "Từ chối"
            ) { _, _ ->

                isConfirming = false

                submitInvitationResponse(

                    invitationId = current.invitationId,

                    accept = false
                )
            }

            .create()

        dialog.setOnDismissListener {

            isConfirming = false
        }

        dialog.show()
    }

    // =====================================
    // GOI API PHAN HOI LOI MOI
    // =====================================

    private fun submitInvitationResponse(

        invitationId: Int,

        accept: Boolean
    ) {

        if (isLoading ||
            isSubmitting ||
            !hasLoaded
        ) return

        val invitation =
            getCurrentInvitation(invitationId)
                ?: return

        // Kiem tra lai ngay truoc khi gui API
        if (!TechnicianInvitationAdapter
                .canRespond(invitation)
        ) {

            showMessage(
                "Lời mời đã hết hạn hoặc đã được xử lý."
            )

            loadInvitations()

            return
        }

        isSubmitting = true

        adapter.setProcessingInvitation(
            invitationId
        )

        updateControlState()

        lifecycleScope.launch {

            var shouldReload = false

            try {

                val response =
                    if (accept) {

                        RetrofitClient.technicianApi
                            .acceptInvitation(
                                invitationId
                            )

                    } else {

                        RetrofitClient.technicianApi
                            .rejectInvitation(
                                invitationId
                            )
                    }

                if (response.isSuccessful) {

                    val result = response.body()

                    val message =
                        if (accept) {

                            result?.message
                                ?: "Đã chấp nhận lời mời hợp tác."

                        } else if (
                            result?.status ==
                            TechnicianInvitationStatus.EXPIRED
                        ) {

                            "Lời mời đã hết hạn."

                        } else if (
                            result?.status ==
                            TechnicianInvitationStatus.REJECTED
                        ) {

                            "Đã từ chối lời mời hợp tác."

                        } else {

                            result?.message
                                ?: "Đã xử lý lời mời."
                        }

                    showMessage(message)

                    shouldReload = true

                } else {

                    val defaultMessage =
                        when (response.code()) {

                            401 ->
                                "Phiên đăng nhập không hợp lệ."

                            403 ->
                                "Bạn không có quyền phản hồi lời mời."

                            404 ->
                                "Không tìm thấy lời mời hợp tác."

                            409 ->
                                "Lời mời không còn đủ điều kiện phản hồi."

                            else ->
                                "Không thể xử lý lời mời hợp tác."
                        }

                    showMessage(
                        getErrorMessage(

                            response.errorBody()?.string(),

                            defaultMessage
                        )
                    )

                    // Tai lai neu Backend tra ve xung dot
                    // hoac loi moi khong con ton tai
                    if (response.code() == 409 ||
                        response.code() == 404 ||
                        response.code() >= 500
                    ) {

                        shouldReload = true
                    }
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                showMessage(
                    "Không thể xác nhận kết quả phản hồi. " +
                            "Đang tải lại danh sách lời mời."
                )

                // Khong tu dong gui lai POST
                // Vi Backend co the da xu ly thanh cong
                shouldReload = true

            } finally {

                isSubmitting = false

                adapter.setProcessingInvitation(null)

                updateControlState()
            }

            if (shouldReload) {

                loadInvitations()

            } else {

                updateStatistics()

                applyFilter()
            }
        }
    }

    // =====================================
    // TRANG THAI DANG TAI
    // =====================================

    private fun showLoading() {

        layoutLoading.visibility =
            View.VISIBLE

        layoutContent.visibility =
            View.GONE

        layoutEmpty.visibility =
            View.GONE

        layoutError.visibility =
            View.GONE

        tvLoadingMessage.text =
            "Đang tải lời mời hợp tác..."

        updateControlState()
    }

    // =====================================
    // TRANG THAI THANH CONG
    // =====================================

    private fun showContent() {

        layoutLoading.visibility =
            View.GONE

        layoutError.visibility =
            View.GONE

        layoutContent.visibility =
            View.VISIBLE
    }

    // =====================================
    // TRANG THAI LOI
    // =====================================

    private fun showError(
        message: String
    ) {

        layoutLoading.visibility =
            View.GONE

        layoutContent.visibility =
            View.GONE

        layoutEmpty.visibility =
            View.GONE

        layoutError.visibility =
            View.VISIBLE

        tvError.text =
            message
    }

    // =====================================
    // KHOA NUT KHI DANG XU LY
    // =====================================

    private fun updateControlState() {

        val canInteract =
            !isLoading && !isSubmitting

        btnRefresh.isEnabled =
            canInteract

        btnRetry.isEnabled =
            canInteract

        btnBack.isEnabled =
            !isSubmitting

        chipGroupFilter.isEnabled =
            canInteract

        for (index in 0 until
                chipGroupFilter.childCount
        ) {

            chipGroupFilter
                .getChildAt(index)
                .isEnabled = canInteract
        }
    }

    // =====================================
    // DOC LOI TU BACKEND
    // =====================================

    private fun getErrorMessage(

        errorBody: String?,

        defaultMessage: String

    ): String {

        if (errorBody.isNullOrBlank()) {

            return defaultMessage
        }

        return try {

            val json = JSONObject(errorBody)

            json.optString(

                "message",

                defaultMessage

            ).ifBlank {

                defaultMessage
            }

        } catch (_: Exception) {

            defaultMessage
        }
    }

    // =====================================
    // HIEN THI THONG BAO
    // =====================================

    private fun showMessage(
        message: String
    ) {

        Toast.makeText(

            this,

            message,

            Toast.LENGTH_SHORT

        ).show()
    }
}