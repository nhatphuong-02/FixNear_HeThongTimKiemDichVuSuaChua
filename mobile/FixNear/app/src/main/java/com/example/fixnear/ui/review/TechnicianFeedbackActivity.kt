package com.example.fixnear.ui.review

import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.R
import com.example.fixnear.data.remote.RetrofitClient
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import android.content.Intent
import com.example.fixnear.ui.assignment.AssignmentActivity
import com.example.fixnear.ui.account.TechnicianAccountActivity
import com.example.fixnear.ui.notification.TechnicianNotificationActivity
import com.google.android.material.tabs.TabLayout

class TechnicianFeedbackActivity : AppCompatActivity() {

    private lateinit var adapter: TechnicianReviewAdapter

    private lateinit var rvFeedback: RecyclerView
    private lateinit var layoutState: View
    private lateinit var tvStateTitle: TextView
    private lateinit var tvStateMessage: TextView
    private lateinit var tvFeedbackCount: TextView
    private lateinit var btnRetry: MaterialButton
    private lateinit var btnLoadMore: MaterialButton
    private lateinit var progressFeedback: ProgressBar
    private lateinit var progressMore: ProgressBar

    private var technicianId = -1
    private var currentPage = 0
    private var totalReviews = 0
    private var loadedReviews = 0
    private var displayedComments = 0
    private var hasMore = false
    private var isLoading = false

    companion object {
        private const val PAGE_SIZE = 10
    }

    // =====================================
    // KHOI TAO ACTIVITY
    // =====================================

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_technician_feedback)

        setupViews()
        setupRecyclerView()
        setupEvents()
        setupNavigation()

        loadFeedback(1)
    }

    override fun onResume() {
        super.onResume()

        loadUnreadNotificationCount()
    }

    // =====================================
    // THANH DIEU HUONG
    // =====================================

    private fun setupNavigation() {

        val tabLayout = findViewById<TabLayout>(
            R.id.tabFeedbackSection
        )

        tabLayout.getTabAt(2)?.select()

        tabLayout.addOnTabSelectedListener(
            object : TabLayout.OnTabSelectedListener {

                override fun onTabSelected(tab: TabLayout.Tab) {
                    when (tab.position) {

                        0 -> navigateTo(
                            AssignmentActivity::class.java
                        )

                        1 -> navigateTo(
                            TechnicianReviewsActivity::class.java
                        )

                        2 -> Unit

                        3 -> navigateTo(
                            TechnicianAccountActivity::class.java
                        )
                    }
                }

                override fun onTabUnselected(
                    tab: TabLayout.Tab
                ) = Unit

                override fun onTabReselected(
                    tab: TabLayout.Tab
                ) = Unit
            }
        )
    }

    private fun navigateTo(activity: Class<*>) {

        val intent = Intent(this, activity).apply {

            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        startActivity(intent)
        finish()
    }

    // =====================================
    // ANH XA GIAO DIEN
    // =====================================

    private fun setupViews() {

        rvFeedback = findViewById(
            R.id.rvTechnicianFeedback
        )

        layoutState = findViewById(
            R.id.layoutFeedbackState
        )

        tvStateTitle = findViewById(
            R.id.tvFeedbackStateTitle
        )

        tvStateMessage = findViewById(
            R.id.tvFeedbackStateMessage
        )

        tvFeedbackCount = findViewById(
            R.id.tvFeedbackCount
        )

        btnRetry = findViewById(
            R.id.btnRetryFeedback
        )

        btnLoadMore = findViewById(
            R.id.btnLoadMoreFeedback
        )

        progressFeedback = findViewById(
            R.id.progressFeedback
        )

        progressMore = findViewById(
            R.id.progressMoreFeedback
        )
    }

    // =====================================
    // RECYCLERVIEW
    // =====================================

    private fun setupRecyclerView() {

        adapter = TechnicianReviewAdapter()

        rvFeedback.layoutManager =
            LinearLayoutManager(this)

        rvFeedback.adapter = adapter
    }

    // =====================================
    // CAC SU KIEN GIAO DIEN
    // =====================================

    private fun setupEvents() {

        // Quay ve man hinh chinh
        findViewById<TextView>(
            R.id.btnBackFeedback
        ).setOnClickListener {

            navigateTo(
                AssignmentActivity::class.java
            )
        }

        // Mo man hinh thong bao
        findViewById<View>(
            R.id.btnNotification
        ).setOnClickListener {

            val intent = Intent(
                this,
                TechnicianNotificationActivity::class.java
            )

            startActivity(intent)
        }

        // Thu lai khi tai du lieu that bai
        btnRetry.setOnClickListener {
            loadFeedback(1)
        }

        // Tai them nhan xet
        btnLoadMore.setOnClickListener {
            loadFeedback(currentPage + 1)
        }
    }

    // =====================================
    // DEM THONG BAO CHUA DOC
    // =====================================

    private fun loadUnreadNotificationCount() {

        val badge = findViewById<TextView>(
            R.id.tvNotificationBadge
        )

        val notificationButton = findViewById<View>(
            R.id.btnNotification
        )

        badge.visibility = View.GONE

        notificationButton.contentDescription =
            "Thông báo"

        lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.technicianApi
                        .getUnreadCount()

                val result = response.body()

                if (response.isSuccessful &&
                    result != null
                ) {

                    val count = result.unreadCount

                    badge.text =
                        if (count > 99) {
                            "99+"
                        } else {
                            count.toString()
                        }

                    badge.visibility =
                        if (count > 0) {
                            View.VISIBLE
                        } else {
                            View.GONE
                        }

                    notificationButton.contentDescription =
                        if (count > 0) {
                            "Thông báo, $count chưa đọc"
                        } else {
                            "Thông báo"
                        }

                } else {

                    badge.visibility = View.GONE

                    notificationButton.contentDescription =
                        "Thông báo"
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                badge.visibility = View.GONE

                notificationButton.contentDescription =
                    "Thông báo"
            }
        }
    }

    // =====================================
    // TAI DANH SACH PHAN HOI
    // =====================================

    private fun loadFeedback(page: Int) {

        if (isLoading) return

        if (page > 1 &&
            (!hasMore || currentPage == 0)
        ) {
            return
        }

        if (page == 1) {

            currentPage = 0
            totalReviews = 0
            loadedReviews = 0
            displayedComments = 0
            hasMore = false

            adapter.submitReviews(emptyList())

            tvFeedbackCount.text =
                "Số nhận xét: --"
        }

        isLoading = true

        showLoading(page)

        lifecycleScope.launch {

            try {

                // Lay technicianId tu ho so tai khoan
                if (page == 1) {

                    val profileResponse =
                        RetrofitClient.technicianApi
                            .getMyReviewProfile()

                    if (!profileResponse.isSuccessful) {

                        throw IllegalStateException(
                            "Không thể tải hồ sơ kỹ thuật viên " +
                                    "(HTTP ${profileResponse.code()})."
                        )
                    }

                    val profile =
                        profileResponse.body()?.data

                    if (profile == null ||
                        profile.technicianId <= 0
                    ) {

                        throw IllegalStateException(
                            "Không tìm thấy hồ sơ kỹ thuật viên."
                        )
                    }

                    technicianId = profile.technicianId
                }

                if (technicianId <= 0) {

                    throw IllegalStateException(
                        "Mã kỹ thuật viên không hợp lệ."
                    )
                }

                // Lay trang danh gia tu Backend
                val response =
                    RetrofitClient.technicianApi
                        .getTechnicianReviews(
                            technicianId = technicianId,
                            page = page,
                            pageSize = PAGE_SIZE
                        )

                if (!response.isSuccessful) {

                    throw IllegalStateException(
                        "Không thể tải nhận xét " +
                                "(HTTP ${response.code()})."
                    )
                }

                val result = response.body()?.data
                    ?: throw IllegalStateException(
                        "Dữ liệu nhận xét không hợp lệ."
                    )

                // UI09 chi hien thi danh gia co binh luan
                val comments = result.reviews.filter {
                    !it.comment.isNullOrBlank()
                }

                adapter.submitReviews(
                    reviews = comments,
                    append = page > 1
                )

                currentPage = result.page

                totalReviews = result.totalCount

                // Dem tong review da doc, ke ca review chi co sao
                loadedReviews += result.reviews.size

                // Dem so binh luan da hien thi
                displayedComments += comments.size

                hasMore =
                    result.reviews.isNotEmpty() &&
                            loadedReviews < totalReviews

                tvFeedbackCount.text =
                    "Số nhận xét đã tải: $displayedComments"

                updateContentState()

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                if (page == 1) {

                    hasMore = false

                    showState(
                        title = "Không thể tải phản hồi",
                        message = e.message
                            ?: "Vui lòng kiểm tra kết nối và thử lại.",
                        showRetry = true
                    )

                } else {

                    // Giu nguyen du lieu trang truoc
                    Toast.makeText(
                        this@TechnicianFeedbackActivity,
                        e.message
                            ?: "Không thể tải thêm nhận xét.",
                        Toast.LENGTH_LONG
                    ).show()
                }

            } finally {

                isLoading = false

                progressFeedback.visibility =
                    View.GONE

                progressMore.visibility =
                    View.GONE

                btnLoadMore.visibility =
                    if (hasMore) {
                        View.VISIBLE
                    } else {
                        View.GONE
                    }
            }
        }
    }

    // =====================================
    // CAP NHAT TRANG THAI NOI DUNG
    // =====================================

    private fun updateContentState() {

        if (displayedComments > 0) {

            rvFeedback.visibility =
                View.VISIBLE

            layoutState.visibility =
                View.GONE

        } else {

            val message = if (hasMore) {

                "Chưa tìm thấy nhận xét trong các đánh giá " +
                        "đã tải. Nhấn Xem thêm để tiếp tục."

            } else {

                "Khách hàng chưa để lại nhận xét bằng chữ."
            }

            showState(
                title = "Chưa có nhận xét",
                message = message,
                showRetry = false
            )
        }
    }

    // =====================================
    // TRANG THAI DANG TAI
    // =====================================

    private fun showLoading(page: Int) {

        btnRetry.visibility = View.GONE

        btnLoadMore.visibility = View.GONE

        if (page == 1) {

            rvFeedback.visibility = View.GONE

            layoutState.visibility = View.GONE

            progressFeedback.visibility =
                View.VISIBLE

        } else {

            progressMore.visibility =
                View.VISIBLE
        }
    }

    // =====================================
    // TRANG THAI RONG VA LOI
    // =====================================

    private fun showState(
        title: String,
        message: String,
        showRetry: Boolean
    ) {

        rvFeedback.visibility = View.GONE

        layoutState.visibility = View.VISIBLE

        tvStateTitle.text = title

        tvStateMessage.text = message

        btnRetry.visibility =
            if (showRetry) {
                View.VISIBLE
            } else {
                View.GONE
            }
    }
}