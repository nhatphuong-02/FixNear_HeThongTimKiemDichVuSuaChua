package com.example.fixnear.ui.notification

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.R
import com.example.fixnear.data.remote.RetrofitClient
import com.example.fixnear.ui.assignment.TechnicianNotification
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException
import android.content.Intent
import androidx.appcompat.app.AlertDialog
import com.example.fixnear.ui.assignment.AssignmentDetailActivity
import com.example.fixnear.ui.account.TechnicianInvitationsActivity
import com.example.fixnear.ui.account.TechnicianScheduleActivity
import com.example.fixnear.ui.account.TechnicianMyShopsActivity
import com.example.fixnear.ui.quote.QuoteDetailActivity
import com.example.fixnear.ui.review.TechnicianReviewsActivity
import com.example.fixnear.ui.home.CustomerConversationsActivity

class TechnicianNotificationActivity : AppCompatActivity() {

    private lateinit var adapter: TechnicianNotificationAdapter

    private val notifications =
        mutableListOf<TechnicianNotification>()

    private var currentPage = 0
    private var totalPages = 0

    private val pageSize = 20

    private var unreadOnly = false
    private var isLoading = false
    private var isUpdating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_technician_notification)

        setupRecyclerView()
        setupActions()

        loadNotifications(reset = true)
    }

    // =====================================
    // RECYCLERVIEW
    // =====================================

    private fun setupRecyclerView() {

        adapter = TechnicianNotificationAdapter { notification ->

            openNotification(notification)
        }

        val recyclerView = findViewById<RecyclerView>(
            R.id.rvNotifications
        )

        recyclerView.layoutManager =
            LinearLayoutManager(this)

        recyclerView.adapter = adapter
    }

    // =====================================
    // SU KIEN GIAO DIEN
    // =====================================

    private fun setupActions() {

        findViewById<View>(
            R.id.btnBackNotification
        ).setOnClickListener {
            finish()
        }

        findViewById<ChipGroup>(
            R.id.chipGroupNotification
        ).setOnCheckedStateChangeListener { _, checkedIds ->

            val newFilter = checkedIds.contains(
                R.id.chipNotificationUnread
            )

            if (!isLoading &&
                !isUpdating &&
                newFilter != unreadOnly
            ) {
                unreadOnly = newFilter

                loadNotifications(reset = true)
            }
        }

        findViewById<View>(
            R.id.btnReadAllNotifications
        ).setOnClickListener {
            markAllAsRead()
        }

        findViewById<View>(
            R.id.btnRetryNotification
        ).setOnClickListener {
            loadNotifications(reset = true)
        }

        findViewById<View>(
            R.id.btnLoadMoreNotifications
        ).setOnClickListener {
            loadNotifications(reset = false)
        }
    }

    // =====================================
    // TAI DANH SACH THONG BAO
    // =====================================

    private fun loadNotifications(reset: Boolean) {

        if (isLoading || isUpdating) return

        if (!reset && currentPage >= totalPages) return

        val requestedPage =
            if (reset) 1 else currentPage + 1

        isLoading = true
        updateControls()

        if (reset) {
            showLoading()
        }

        lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.technicianApi
                        .getNotifications(
                            page = requestedPage,
                            pageSize = pageSize,
                            isRead = if (unreadOnly) false else null
                        )

                if (response.isSuccessful) {

                    val result = response.body()

                    if (result != null) {

                        if (reset) {
                            notifications.clear()
                        }

                        notifications.addAll(result.data)

                        val uniqueItems = notifications
                            .distinctBy {
                                it.userNotificationId
                            }

                        notifications.clear()
                        notifications.addAll(uniqueItems)

                        currentPage = result.page
                        totalPages = result.totalPages

                        adapter.submitList(
                            notifications.toList()
                        )

                        showListState()

                    } else {

                        handleLoadError(
                            "Không tìm thấy dữ liệu thông báo.",
                            reset
                        )
                    }

                } else {

                    handleLoadError(
                        getErrorMessage(response.code()),
                        reset
                    )
                }

                loadUnreadCount()

            } catch (e: CancellationException) {
                throw e

            } catch (e: IOException) {

                handleLoadError(
                    "Không thể kết nối Backend.",
                    reset
                )

            } catch (e: Exception) {

                handleLoadError(
                    "Không thể tải dữ liệu thông báo.",
                    reset
                )

            } finally {

                isLoading = false
                updateControls()
            }
        }
    }

    // =====================================
    // DEM THONG BAO CHUA DOC
    // =====================================

    private suspend fun loadUnreadCount() {

        try {

            val response =
                RetrofitClient.technicianApi
                    .getUnreadCount()

            val result = response.body()

            if (response.isSuccessful && result != null) {

                setText(
                    R.id.tvUnreadNotificationCount,
                    result.unreadCount.toString()
                )

            } else {

                setText(
                    R.id.tvUnreadNotificationCount,
                    "--"
                )
            }

        } catch (e: CancellationException) {
            throw e

        } catch (e: Exception) {

            setText(
                R.id.tvUnreadNotificationCount,
                "--"
            )
        }
    }

    // =====================================
    // DANH DAU MOT THONG BAO DA DOC
    // =====================================

    private fun openNotification(
        notification: TechnicianNotification
    ) {

        if (isLoading || isUpdating) return

        isUpdating = true

        updateControls()

        lifecycleScope.launch {

            try {

                // DANH DAU DA DOC NEU CAN

                if (!notification.isRead) {

                    val response =
                        RetrofitClient.technicianApi
                            .markNotificationAsRead(
                                notification.userNotificationId
                            )

                    if (!response.isSuccessful) {

                        showMessage(
                            getErrorMessage(response.code())
                        )

                        return@launch
                    }
                }

                if (isFinishing || isDestroyed) {
                    return@launch
                }

                navigateNotification(notification)

            } catch (e: CancellationException) {

                throw e

            } catch (e: IOException) {

                showMessage(
                    "Không thể kết nối Backend."
                )

            } catch (_: Exception) {

                showMessage(
                    "Không thể mở thông báo."
                )

            } finally {

                isUpdating = false

                if (!isFinishing && !isDestroyed) {

                    updateControls()

                    loadNotifications(reset = true)
                }
            }
        }
    }

    // =====================================
    // DANH DAU TAT CA DA DOC
    // =====================================

    private suspend fun navigateNotification(
        notification: TechnicianNotification
    ) {

        val refId = notification.refId ?: 0

        when (notification.refType) {

            // LOI MOI HOP TAC
            1 -> {

                startActivity(
                    Intent(
                        this,
                        TechnicianInvitationsActivity::class.java
                    )
                )
            }

            // YEU CAU SUA CHUA
            2 -> {

                if (refId > 0) {

                    openRepairRequest(
                        refId,
                        notification
                    )

                } else {

                    showNotificationDetail(notification)
                }
            }

            // PHAN CONG CONG VIEC
            3 -> {

                if (refId > 0) {

                    openAssignment(refId)

                } else {

                    showNotificationDetail(notification)
                }
            }

            // LICH SUA CHUA
            4 -> {

                startActivity(
                    Intent(
                        this,
                        TechnicianScheduleActivity::class.java
                    )
                )
            }

            // BAO GIA
            5 -> {

                if (refId > 0) {

                    val intent = Intent(
                        this,
                        QuoteDetailActivity::class.java
                    ).apply {

                        putExtra("quoteId", refId)
                    }

                    startActivity(intent)

                } else {

                    showNotificationDetail(notification)
                }
            }

            // DANH GIA
            8 -> {

                startActivity(
                    Intent(
                        this,
                        TechnicianReviewsActivity::class.java
                    )
                )
            }

            // CUA HANG
            11 -> {

                startActivity(
                    Intent(
                        this,
                        TechnicianMyShopsActivity::class.java
                    )
                )
            }

            // TIN NHAN
            12 -> {

                startActivity(
                    Intent(
                        this,
                        CustomerConversationsActivity::class.java
                    )
                )
            }

            // CAC LOAI CHUA CO MAN HINH PHU HOP
            else -> {

                showNotificationDetail(notification)
            }
        }
    }

    private suspend fun openRepairRequest(
        repairRequestId: Int,
        notification: TechnicianNotification
    ) {

        val response =
            RetrofitClient.technicianApi
                .getAssignments()

        if (!response.isSuccessful) {

            showMessage(
                "Không tải được thông tin công việc."
            )

            showNotificationDetail(notification)

            return
        }

        val assignment = response.body()?.data
            ?.filter {
                it.repairRequestId == repairRequestId
            }
            ?.maxByOrNull {
                it.repairAssignmentId
            }

        if (assignment == null) {

            showMessage(
                "Công việc không còn trong danh sách phân công."
            )

            showNotificationDetail(notification)

            return
        }

        openAssignment(
            assignment.repairAssignmentId
        )
    }

    private fun openAssignment(
        assignmentId: Int
    ) {

        if (assignmentId <= 0 ||
            isFinishing ||
            isDestroyed
        ) return

        val intent = Intent(
            this,
            AssignmentDetailActivity::class.java
        ).apply {

            putExtra(
                "assignmentId",
                assignmentId
            )
        }

        startActivity(intent)
    }

    private fun showNotificationDetail(
        notification: TechnicianNotification
    ) {

        if (isFinishing || isDestroyed) return

        val content = buildString {

            append(
                notification.body
                    ?.takeIf { it.isNotBlank() }
                    ?: "Không có nội dung."
            )

            notification.refId
                ?.takeIf { it > 0 }
                ?.let {

                    append("\n\nMã tham chiếu: #$it")
                }
        }

        AlertDialog.Builder(this)
            .setTitle(notification.title)
            .setMessage(content)
            .setPositiveButton("Đóng", null)
            .show()
    }

    private fun markAllAsRead() {

        if (isUpdating || isLoading) return

        isUpdating = true

        updateControls()

        lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.technicianApi
                        .markAllNotificationsAsRead()

                if (response.isSuccessful) {

                    showMessage(
                        "Đã đọc tất cả thông báo."
                    )

                } else {

                    showMessage(
                        getErrorMessage(response.code())
                    )
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: IOException) {

                showMessage(
                    "Không thể kết nối Backend."
                )

            } catch (e: Exception) {

                showMessage(
                    "Không thể cập nhật thông báo."
                )

            } finally {

                isUpdating = false

                updateControls()
            }

            loadNotifications(reset = true)
        }
    }
    // =====================================
    // TRANG THAI LOADING
    // =====================================

    private fun showLoading() {

        setVisible(
            R.id.layoutNotificationLoading, true
        )

        setVisible(
            R.id.layoutNotificationEmpty, false
        )

        setVisible(
            R.id.layoutNotificationError, false
        )

        setVisible(
            R.id.rvNotifications, false
        )

        setVisible(
            R.id.btnLoadMoreNotifications, false
        )
    }

    // =====================================
    // TRANG THAI DANH SACH
    // =====================================

    private fun showListState() {

        setVisible(
            R.id.layoutNotificationLoading, false
        )

        setVisible(
            R.id.layoutNotificationError, false
        )

        if (notifications.isEmpty()) {

            setVisible(
                R.id.rvNotifications, false
            )

            setVisible(
                R.id.layoutNotificationEmpty, true
            )

            setText(
                R.id.tvNotificationEmpty,

                if (unreadOnly) {
                    "Không có thông báo chưa đọc"
                } else {
                    "Chưa có thông báo"
                }
            )

        } else {

            setVisible(
                R.id.layoutNotificationEmpty, false
            )

            setVisible(
                R.id.rvNotifications, true
            )
        }

        setVisible(
            R.id.btnLoadMoreNotifications,
            currentPage < totalPages
        )
    }

    // =====================================
    // TRANG THAI LOI
    // =====================================

    private fun handleLoadError(
        message: String,
        reset: Boolean
    ) {

        if (reset || notifications.isEmpty()) {

            showError(message)

        } else {

            showMessage(message)
            showListState()
        }
    }

    private fun showError(message: String) {

        setVisible(
            R.id.layoutNotificationLoading, false
        )

        setVisible(
            R.id.layoutNotificationEmpty, false
        )

        setVisible(
            R.id.rvNotifications, false
        )

        setVisible(
            R.id.btnLoadMoreNotifications, false
        )

        setVisible(
            R.id.layoutNotificationError, true
        )

        setText(
            R.id.tvNotificationError, message
        )
    }

    // =====================================
    // KHOA THAO TAC KHI DANG XU LY
    // =====================================

    private fun updateControls() {

        val enabled = !isLoading && !isUpdating

        findViewById<View>(
            R.id.chipNotificationAll
        ).isEnabled = enabled

        findViewById<View>(
            R.id.chipNotificationUnread
        ).isEnabled = enabled

        findViewById<View>(
            R.id.btnReadAllNotifications
        ).isEnabled = enabled

        findViewById<View>(
            R.id.btnRetryNotification
        ).isEnabled = enabled

        findViewById<View>(
            R.id.btnLoadMoreNotifications
        ).isEnabled = enabled

        findViewById<View>(
            R.id.btnReadAllNotifications
        ).alpha = if (enabled) 1f else 0.5f
    }

    // =====================================
    // HAM HO TRO
    // =====================================

    private fun setText(
        id: Int,
        value: String
    ) {
        findViewById<TextView>(id).text = value
    }

    private fun setVisible(
        id: Int,
        visible: Boolean
    ) {
        findViewById<View>(id).visibility =
            if (visible) View.VISIBLE else View.GONE
    }

    private fun getErrorMessage(code: Int): String {

        return when (code) {

            400 -> "Dữ liệu yêu cầu không hợp lệ."

            401 -> "Phiên đăng nhập không hợp lệ."

            403 -> "Bạn không có quyền thực hiện."

            404 -> "Không tìm thấy thông báo."

            else -> "Lỗi xử lý yêu cầu ($code)."
        }
    }

    private fun showMessage(message: String) {

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}