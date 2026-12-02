package com.example.fixnear.ui.account

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.R
import com.example.fixnear.data.local.SessionManager
import com.example.fixnear.data.model.technician.AssignStatus
import com.example.fixnear.data.model.technician.TechnicianSchedule
import com.example.fixnear.data.remote.RetrofitClient
import com.example.fixnear.ui.assignment.AssignmentActivity
import com.example.fixnear.ui.assignment.AssignmentDetailActivity
import com.example.fixnear.ui.review.TechnicianReviewsActivity
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class TechnicianScheduleActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager
    private lateinit var adapter: TechnicianScheduleAdapter

    private lateinit var tvWeekDay: TextView
    private lateinit var tvDate: TextView
    private lateinit var tvTotal: TextView
    private lateinit var tvError: TextView

    private lateinit var layoutLoading: View
    private lateinit var layoutEmpty: View
    private lateinit var layoutError: View

    private lateinit var rvSchedules: RecyclerView
    private lateinit var tabScheduleSection: TabLayout

    private lateinit var btnPrevious: View
    private lateinit var btnNext: View
    private lateinit var btnSelectDate: View
    private lateinit var btnToday: View
    private lateinit var btnRefresh: View
    private lateinit var btnRetry: View

    private val vietnamTimeZone =
        TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    private val selectedDate =
        Calendar.getInstance(vietnamTimeZone)

    private var loadJob: Job? = null
    private var requestVersion = 0

    private var isOpeningDetail = false

    // =====================================
    // ON CREATE
    // =====================================

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_technician_schedule)

        sessionManager = SessionManager(this)

        if (!sessionManager.isLoggedIn() ||
            sessionManager.getRoleType() != 3
        ) {
            finish()
            return
        }

        savedInstanceState?.let {
            selectedDate.timeInMillis = it.getLong(
                "SELECTED_DATE",
                selectedDate.timeInMillis
            )
        }

        setupViews()
        setupRecyclerView()
        setupEvents()
        setupNavigation()
    }

    override fun onResume() {

        super.onResume()

        if (::adapter.isInitialized && !isFinishing) {
            loadSchedules()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {

        outState.putLong(
            "SELECTED_DATE",
            selectedDate.timeInMillis
        )

        super.onSaveInstanceState(outState)
    }

    // =====================================
    // ANH XA GIAO DIEN
    // =====================================

    private fun setupViews() {

        tvWeekDay = findViewById(
            R.id.tvScheduleWeekDay
        )

        tvDate = findViewById(
            R.id.tvScheduleDate
        )

        tvTotal = findViewById(
            R.id.tvScheduleTotal
        )

        tvError = findViewById(
            R.id.tvScheduleError
        )

        layoutLoading = findViewById(
            R.id.layoutScheduleLoading
        )

        layoutEmpty = findViewById(
            R.id.layoutScheduleEmpty
        )

        layoutError = findViewById(
            R.id.layoutScheduleError
        )

        rvSchedules = findViewById(
            R.id.rvTechnicianSchedules
        )

        tabScheduleSection = findViewById(
            R.id.tabScheduleSection
        )

        btnPrevious = findViewById(
            R.id.btnPreviousScheduleDay
        )

        btnNext = findViewById(
            R.id.btnNextScheduleDay
        )

        btnSelectDate = findViewById(
            R.id.btnSelectScheduleDate
        )

        btnToday = findViewById(
            R.id.btnScheduleToday
        )

        btnRefresh = findViewById(
            R.id.btnRefreshSchedule
        )

        btnRetry = findViewById(
            R.id.btnRetrySchedule
        )
    }

    // =====================================
    // RECYCLERVIEW
    // =====================================

    private fun setupRecyclerView() {

        adapter = TechnicianScheduleAdapter { schedule ->
            openAssignmentDetail(schedule)
        }

        rvSchedules.layoutManager =
            LinearLayoutManager(this)

        rvSchedules.adapter = adapter
    }

    // =====================================
    // SU KIEN CHON NGAY
    // =====================================

    private fun setupEvents() {

        btnPrevious.setOnClickListener {

            selectedDate.add(
                Calendar.DAY_OF_MONTH,
                -1
            )

            loadSchedules()
        }

        btnNext.setOnClickListener {

            selectedDate.add(
                Calendar.DAY_OF_MONTH,
                1
            )

            loadSchedules()
        }

        btnSelectDate.setOnClickListener {
            showDatePicker()
        }

        btnToday.setOnClickListener {

            selectedDate.timeInMillis =
                System.currentTimeMillis()

            loadSchedules()
        }

        btnRefresh.setOnClickListener {
            loadSchedules()
        }

        btnRetry.setOnClickListener {
            loadSchedules()
        }
    }

    private fun showDatePicker() {

        DatePickerDialog(

            this,

            { _, year, month, day ->

                selectedDate.set(
                    Calendar.YEAR,
                    year
                )

                selectedDate.set(
                    Calendar.MONTH,
                    month
                )

                selectedDate.set(
                    Calendar.DAY_OF_MONTH,
                    day
                )

                loadSchedules()
            },

            selectedDate.get(Calendar.YEAR),

            selectedDate.get(Calendar.MONTH),

            selectedDate.get(Calendar.DAY_OF_MONTH)

        ).show()
    }

    // =====================================
    // CAP NHAT NGAY HIEN TAI
    // =====================================

    private fun updateDateHeader() {

        val dateFormatter = SimpleDateFormat(
            "dd/MM/yyyy",
            Locale("vi", "VN")
        ).apply {
            timeZone = vietnamTimeZone
        }

        val dayFormatter = SimpleDateFormat(
            "EEEE",
            Locale("vi", "VN")
        ).apply {
            timeZone = vietnamTimeZone
        }

        val today = Calendar.getInstance(
            vietnamTimeZone
        )

        val isToday =
            dateFormatter.format(today.time) ==
                    dateFormatter.format(selectedDate.time)

        tvWeekDay.text = if (isToday) {
            "Hôm nay"
        } else {
            dayFormatter.format(selectedDate.time)
        }

        tvDate.text = dateFormatter.format(
            selectedDate.time
        )
    }

    // =====================================
    // TAO KHOANG THOI GIAN UTC
    // =====================================

    private fun getDateRange(): Pair<String, String> {

        val start =
            selectedDate.clone() as Calendar

        start.set(Calendar.HOUR_OF_DAY, 0)
        start.set(Calendar.MINUTE, 0)
        start.set(Calendar.SECOND, 0)
        start.set(Calendar.MILLISECOND, 0)

        val end = start.clone() as Calendar

        end.add(Calendar.DAY_OF_MONTH, 1)
        end.add(Calendar.MILLISECOND, -1)

        val formatter = SimpleDateFormat(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            Locale.US
        ).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        return Pair(
            formatter.format(start.time),
            formatter.format(end.time)
        )
    }

    // =====================================
    // LOAD LICH LAM VIEC
    // =====================================

    private fun loadSchedules() {

        val version = ++requestVersion

        loadJob?.cancel()

        updateDateHeader()

        showLoading()

        val (from, to) = getDateRange()

        loadJob = lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.technicianApi
                        .getSchedules(from, to)

                if (version != requestVersion) {
                    return@launch
                }

                if (!response.isSuccessful) {

                    val message = getErrorMessage(

                        response.errorBody()?.string(),

                        "Không thể tải lịch làm việc " +
                                "(HTTP ${response.code()})."
                    )

                    showError(message)

                    return@launch
                }

                val schedules = response.body()?.data

                if (schedules == null) {

                    showError(
                        "Dữ liệu lịch làm việc không hợp lệ."
                    )

                    return@launch
                }

                val sortedSchedules =
                    schedules.distinctBy {
                        it.repairScheduleId
                    }.sortedBy {

                        TechnicianScheduleAdapter
                            .parseServerDate(it.startTime)
                            ?.time ?: Long.MAX_VALUE
                    }

                adapter.submitList(sortedSchedules)

                tvTotal.text =
                    sortedSchedules.size.toString()

                showContent(
                    sortedSchedules.isNotEmpty()
                )

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                if (version == requestVersion) {

                    showError(
                        "Không thể kết nối máy chủ. " +
                                "Vui lòng thử lại."
                    )
                }

            } finally {

                if (version == requestVersion) {
                    layoutLoading.visibility = View.GONE
                }
            }
        }
    }

    // =====================================
    // MO CHI TIET CONG VIEC
    // =====================================

    private fun openAssignmentDetail(
        schedule: TechnicianSchedule
    ) {

        if (isOpeningDetail || isFinishing) return

        isOpeningDetail = true

        showMessage(
            "Đang tải thông tin công việc..."
        )

        lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.technicianApi
                        .getAssignments()

                if (!response.isSuccessful) {

                    showMessage(
                        "Không thể tải thông tin phân công."
                    )

                    return@launch
                }

                val assignment = response.body()
                    ?.data.orEmpty()
                    .filter {

                        it.repairRequestId ==
                                schedule.repairRequestId &&
                                it.assignmentStatus ==
                                AssignStatus.ACCEPTED

                    }.maxByOrNull {

                        it.repairAssignmentId
                    }

                if (assignment == null) {

                    showMessage(
                        "Không tìm thấy công việc được phân công."
                    )

                    return@launch
                }

                if (isFinishing || isDestroyed) {
                    return@launch
                }

                val intent = Intent(
                    this@TechnicianScheduleActivity,
                    AssignmentDetailActivity::class.java
                ).apply {

                    putExtra(
                        "assignmentId",
                        assignment.repairAssignmentId
                    )
                }

                startActivity(intent)

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                showMessage(
                    "Không thể mở chi tiết công việc."
                )

            } finally {

                isOpeningDetail = false
            }
        }
    }

    // =====================================
    // LOADING
    // =====================================

    private fun showLoading() {

        adapter.submitList(emptyList())

        tvTotal.text = "--"

        layoutLoading.visibility = View.VISIBLE

        layoutEmpty.visibility = View.GONE

        layoutError.visibility = View.GONE

        rvSchedules.visibility = View.GONE
    }

    // =====================================
    // CONTENT
    // =====================================

    private fun showContent(hasItems: Boolean) {

        layoutLoading.visibility = View.GONE

        layoutError.visibility = View.GONE

        layoutEmpty.visibility =
            if (hasItems) View.GONE else View.VISIBLE

        rvSchedules.visibility =
            if (hasItems) View.VISIBLE else View.GONE
    }

    // =====================================
    // ERROR
    // =====================================

    private fun showError(message: String) {

        layoutLoading.visibility = View.GONE

        layoutEmpty.visibility = View.GONE

        rvSchedules.visibility = View.GONE

        layoutError.visibility = View.VISIBLE

        tvError.text = message

        tvTotal.text = "--"
    }

    private fun getErrorMessage(
        body: String?,
        fallback: String
    ): String {

        return try {

            JSONObject(body ?: "{}")
                .optString("message", fallback)
                .ifBlank { fallback }

        } catch (_: Exception) {
            fallback
        }
    }

    // =====================================
    // BOTTOM NAVIGATION
    // =====================================

    private fun setupNavigation() {

        tabScheduleSection.getTabAt(2)?.select()

        tabScheduleSection.addOnTabSelectedListener(

            object : TabLayout.OnTabSelectedListener {

                override fun onTabSelected(
                    tab: TabLayout.Tab
                ) {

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

    @Suppress("DEPRECATION")
    private fun navigateTo(activity: Class<*>) {

        if (this::class.java == activity ||
            isFinishing
        ) return

        val intent = Intent(this, activity).apply {

            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
        }

        startActivity(intent)

        finish()

        overridePendingTransition(0, 0)
    }

    private fun showMessage(message: String) {

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}