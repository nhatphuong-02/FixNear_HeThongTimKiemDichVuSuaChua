package com.example.fixnear.ui.account

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.R
import com.example.fixnear.data.local.SessionManager
import com.example.fixnear.data.model.technician.TechnicianReviewProfile
import com.example.fixnear.data.remote.RetrofitClient
import com.example.fixnear.ui.assignment.UpdateTechnicianPersonalInfoRequest
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class TechnicianPersonalInfoActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager

    private lateinit var btnBack: View
    private lateinit var btnRetry: View
    private lateinit var btnClearDate: View
    private lateinit var btnSave: MaterialButton

    private lateinit var layoutContent: View
    private lateinit var layoutLoading: View
    private lateinit var layoutError: View
    private lateinit var layoutActions: View
    private lateinit var progressSave: View

    private lateinit var tvError: TextView
    private lateinit var tvAvatarInitial: TextView
    private lateinit var imgAvatar: View
    private lateinit var tvDisplayName: TextView
    private lateinit var tvUserId: TextView
    private lateinit var tvAccountStatus: TextView
    private lateinit var tvEmail: TextView
    private lateinit var tvPhone: TextView
    private lateinit var tvCreatedAt: TextView
    private lateinit var tvUpdatedAt: TextView
    private lateinit var tvLastLoginAt: TextView

    private lateinit var tilFullName: TextInputLayout
    private lateinit var tilDateOfBirth: TextInputLayout

    private lateinit var edtFullName: TextInputEditText
    private lateinit var edtDateOfBirth: TextInputEditText

    private lateinit var rgGender: RadioGroup
    private lateinit var rbMale: RadioButton
    private lateinit var rbFemale: RadioButton
    private lateinit var rbUnspecified: RadioButton

    private var currentProfile: TechnicianReviewProfile? = null

    private var selectedDateOfBirth: String? = null

    private var isLoading = false
    private var isSaving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(
            R.layout.activity_technician_personal_info
        )

        sessionManager = SessionManager(this)

        if (!sessionManager.isLoggedIn() ||
            sessionManager.getRoleType() != 3
        ) {
            finish()
            return
        }

        setupViews()
        setupEvents()
        loadPersonalInfo()
    }

    // =====================================
    // ANH XA GIAO DIEN
    // =====================================

    private fun setupViews() {

        btnBack = findViewById(
            R.id.btnBackPersonalInfo
        )

        btnRetry = findViewById(
            R.id.btnRetryPersonalInfo
        )

        btnClearDate = findViewById(
            R.id.btnClearPersonalDateOfBirth
        )

        btnSave = findViewById(
            R.id.btnSavePersonalInfo
        )

        layoutContent = findViewById(
            R.id.layoutPersonalInfoContent
        )

        layoutLoading = findViewById(
            R.id.layoutPersonalInfoLoading
        )

        layoutError = findViewById(
            R.id.layoutPersonalInfoError
        )

        layoutActions = findViewById(
            R.id.layoutPersonalInfoActions
        )

        progressSave = findViewById(
            R.id.progressSavePersonalInfo
        )

        tvError = findViewById(
            R.id.tvPersonalInfoError
        )

        tvAvatarInitial = findViewById(
            R.id.tvPersonalAvatarInitial
        )

        imgAvatar = findViewById(
            R.id.imgPersonalAvatar
        )

        tvDisplayName = findViewById(
            R.id.tvPersonalDisplayName
        )

        tvUserId = findViewById(
            R.id.tvPersonalUserId
        )

        tvAccountStatus = findViewById(
            R.id.tvPersonalAccountStatus
        )

        tvEmail = findViewById(
            R.id.tvPersonalEmail
        )

        tvPhone = findViewById(
            R.id.tvPersonalPhone
        )

        tvCreatedAt = findViewById(
            R.id.tvPersonalCreatedAt
        )

        tvUpdatedAt = findViewById(
            R.id.tvPersonalUpdatedAt
        )

        tvLastLoginAt = findViewById(
            R.id.tvPersonalLastLoginAt
        )

        tilFullName = findViewById(
            R.id.tilPersonalFullName
        )

        tilDateOfBirth = findViewById(
            R.id.tilPersonalDateOfBirth
        )

        edtFullName = findViewById(
            R.id.edtPersonalFullName
        )

        edtDateOfBirth = findViewById(
            R.id.edtPersonalDateOfBirth
        )

        rgGender = findViewById(
            R.id.rgPersonalGender
        )

        rbMale = findViewById(
            R.id.rbPersonalMale
        )

        rbFemale = findViewById(
            R.id.rbPersonalFemale
        )

        rbUnspecified = findViewById(
            R.id.rbPersonalUnspecified
        )
    }

    // =====================================
    // SU KIEN GIAO DIEN
    // =====================================

    private fun setupEvents() {

        btnBack.setOnClickListener {

            if (!isSaving) {
                finish()
            }
        }

        btnRetry.setOnClickListener {
            loadPersonalInfo()
        }

        edtDateOfBirth.setOnClickListener {

            if (!isSaving) {
                showDatePicker()
            }
        }

        tilDateOfBirth.setEndIconOnClickListener {

            if (!isSaving) {
                showDatePicker()
            }
        }

        btnClearDate.setOnClickListener {

            if (!isSaving) {

                selectedDateOfBirth = null

                edtDateOfBirth.setText("")

                tilDateOfBirth.error = null
            }
        }

        btnSave.setOnClickListener {
            savePersonalInfo()
        }

        // Cho phep chon gioi tinh
        rgGender.isEnabled = true
        rbMale.isEnabled = true
        rbFemale.isEnabled = true
        rbUnspecified.isEnabled = true
    }

    // =====================================
    // TAI THONG TIN CA NHAN
    // =====================================

    private fun loadPersonalInfo() {

        if (isLoading || isSaving) return

        isLoading = true

        showLoading()

        lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.technicianApi
                        .getMyReviewProfile()

                val profile = response.body()?.data

                if (response.isSuccessful &&
                    profile != null
                ) {

                    currentProfile = profile

                    bindPersonalInfo(profile)

                    showContent()

                } else {

                    currentProfile = null

                    showError(
                        getErrorMessage(
                            response.errorBody()?.string(),
                            "Không thể tải thông tin cá nhân."
                        )
                    )
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                currentProfile = null

                showError(
                    "Không thể kết nối đến máy chủ. " +
                            "Vui lòng thử lại."
                )

            } finally {

                isLoading = false

                updateSaveButton()
            }
        }
    }

    // =====================================
    // HIEN THI THONG TIN
    // =====================================

    private fun bindPersonalInfo(
        profile: TechnicianReviewProfile
    ) {

        val fullName = profile.fullName
            .takeIf { it.isNotBlank() }
            ?: sessionManager.getFullName()
            ?: "Kỹ thuật viên"

        tvDisplayName.text = fullName

        edtFullName.setText(fullName)

        val initial = fullName.trim()
            .substringAfterLast(" ")
            .take(1)
            .uppercase()

        tvAvatarInitial.text =
            initial.ifBlank { "K" }

        imgAvatar.visibility = View.GONE

        tvAvatarInitial.visibility = View.VISIBLE

        val userId = if (profile.userId > 0) {
            profile.userId
        } else {
            sessionManager.getUserId()
        }

        tvUserId.text =
            "Mã tài khoản: $userId"

        tvAccountStatus.text =
            when (profile.status) {

                1 -> "Tài khoản đang hoạt động"

                null -> "Chưa xác định trạng thái"

                else -> "Trạng thái: ${profile.status}"
            }

        tvEmail.text =
            profile.email
                ?.takeIf { it.isNotBlank() }
                ?: "Chưa cập nhật"

        tvPhone.text =
            profile.phone
                ?.takeIf { it.isNotBlank() }
                ?: "Chưa cập nhật"

        selectedDateOfBirth =
            profile.dateOfBirth

        edtDateOfBirth.setText(
            formatDateOfBirth(
                selectedDateOfBirth
            )
        )

        // Hien thi gioi tinh hien tai
        rgGender.clearCheck()

        when (profile.gender) {
            true -> rgGender.check(R.id.rbPersonalMale)
            false -> rgGender.check(R.id.rbPersonalFemale)
            null -> rgGender.check(R.id.rbPersonalUnspecified)
        }

        tvCreatedAt.text =
            formatDateTime(profile.createdAt)

        tvUpdatedAt.text =
            formatDateTime(profile.updatedAt)

        tvLastLoginAt.text =
            formatDateTime(profile.lastLoginAt)

        sessionManager.updateFullName(fullName)
    }
    // =====================================
    // CHON NGAY SINH
    // =====================================

    private fun showDatePicker() {

        val calendar = Calendar.getInstance(
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        )

        val currentDate = selectedDateOfBirth

        if (!currentDate.isNullOrBlank()) {

            try {

                val parts = currentDate
                    .take(10)
                    .split("-")

                if (parts.size == 3) {

                    calendar.set(
                        parts[0].toInt(),
                        parts[1].toInt() - 1,
                        parts[2].toInt()
                    )
                }

            } catch (_: Exception) {
                // Su dung ngay hien tai
            }
        }

        val dialog = DatePickerDialog(

            this,

            { _, year, month, day ->

                selectedDateOfBirth = String.format(
                    Locale.US,
                    "%04d-%02d-%02d",
                    year,
                    month + 1,
                    day
                )

                edtDateOfBirth.setText(
                    formatDateOfBirth(
                        selectedDateOfBirth
                    )
                )

                tilDateOfBirth.error = null
            },

            calendar.get(Calendar.YEAR),

            calendar.get(Calendar.MONTH),

            calendar.get(Calendar.DAY_OF_MONTH)
        )

        dialog.datePicker.maxDate =
            System.currentTimeMillis()

        dialog.show()
    }

    // =====================================
    // LUU THONG TIN CA NHAN
    // =====================================

    private fun savePersonalInfo() {

        if (isLoading || isSaving) return

        val profile = currentProfile ?: return

        val fullName = edtFullName.text
            ?.toString()
            ?.trim()
            .orEmpty()

        tilFullName.error = null

        tilDateOfBirth.error = null

        if (fullName.length < 2 ||
            fullName.length > 200
        ) {

            tilFullName.error =
                "Họ và tên phải từ 2 đến 200 ký tự."

            edtFullName.requestFocus()

            return
        }

        // Lay gioi tinh duoc chon
        val gender: Boolean? = when (rgGender.checkedRadioButtonId) {
            R.id.rbPersonalMale -> true
            R.id.rbPersonalFemale -> false
            R.id.rbPersonalUnspecified -> null
            else -> profile.gender
        }

// Kiem tra thay doi thong tin
        if (fullName == profile.fullName &&
            selectedDateOfBirth == profile.dateOfBirth &&
            gender == profile.gender
        ) {
            showMessage("Bạn chưa thay đổi thông tin nào.")
            return
        }

        val request =
            UpdateTechnicianPersonalInfoRequest(

                fullName = fullName,

                dateOfBirth = selectedDateOfBirth,

                gender = gender
            )

        isSaving = true

        updateSavingState(true)

        lifecycleScope.launch {

            var savedSuccessfully = false

            try {

                val response =
                    RetrofitClient.technicianApi
                        .updatePersonalInfo(request)

                if (response.isSuccessful) {

                    sessionManager.updateFullName(
                        fullName
                    )

                    currentProfile = profile.copy(

                        fullName = fullName,

                        dateOfBirth = request.dateOfBirth,

                        gender = gender
                    )

                    tvDisplayName.text = fullName

                    tvAvatarInitial.text =
                        fullName.trim()
                            .substringAfterLast(" ")
                            .take(1)
                            .uppercase()

                    showMessage(
                        response.body()?.message
                            ?: "Cập nhật thông tin thành công."
                    )

                    savedSuccessfully = true

                } else {

                    showMessage(
                        getErrorMessage(
                            response.errorBody()?.string(),
                            "Không thể cập nhật thông tin."
                        )
                    )
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                showMessage(
                    "Không thể xác nhận kết quả cập nhật. " +
                            "Vui lòng mở lại thông tin cá nhân."
                )

            } finally {

                isSaving = false

                updateSavingState(false)
            }

            if (savedSuccessfully) {

                loadPersonalInfo()
            }
        }
    }

    // =====================================
    // TRANG THAI DANG TAI
    // =====================================

    private fun showLoading() {

        layoutLoading.visibility = View.VISIBLE

        layoutContent.visibility = View.GONE

        layoutError.visibility = View.GONE

        layoutActions.visibility = View.GONE
    }

    // =====================================
    // TRANG THAI THANH CONG
    // =====================================

    private fun showContent() {

        layoutLoading.visibility = View.GONE

        layoutError.visibility = View.GONE

        layoutContent.visibility = View.VISIBLE

        layoutActions.visibility = View.VISIBLE
    }

    // =====================================
    // TRANG THAI LOI
    // =====================================

    private fun showError(message: String) {

        layoutLoading.visibility = View.GONE

        layoutContent.visibility = View.GONE

        layoutActions.visibility = View.GONE

        layoutError.visibility = View.VISIBLE

        tvError.text = message
    }

    // =====================================
    // TRANG THAI DANG LUU
    // =====================================

    private fun updateSavingState(
        saving: Boolean
    ) {

        progressSave.visibility =
            if (saving) {
                View.VISIBLE
            } else {
                View.GONE
            }

        btnSave.text =
            if (saving) {
                "Đang lưu..."
            } else {
                "Lưu thay đổi"
            }

        edtFullName.isEnabled = !saving
        rgGender.isEnabled = !saving
        rbMale.isEnabled = !saving
        rbFemale.isEnabled = !saving
        rbUnspecified.isEnabled = !saving

        edtDateOfBirth.isEnabled = !saving

        btnClearDate.isEnabled = !saving

        btnBack.isEnabled = !saving

        updateSaveButton()
    }

    private fun updateSaveButton() {

        btnSave.isEnabled =
            !isLoading &&
                    !isSaving &&
                    currentProfile != null
    }

    // =====================================
    // DINH DANG NGAY SINH
    // =====================================

    private fun formatDateOfBirth(
        value: String?
    ): String {

        if (value.isNullOrBlank()) {
            return ""
        }

        return try {

            val parts = value
                .take(10)
                .split("-")

            if (parts.size == 3) {

                "${parts[2]}/${parts[1]}/${parts[0]}"

            } else {

                value
            }

        } catch (_: Exception) {

            value
        }
    }

    // =====================================
    // DINH DANG THOI GIAN
    // =====================================

    private fun formatDateTime(
        value: String?
    ): String {

        if (value.isNullOrBlank()) {

            return "Chưa cập nhật"
        }

        return try {

            val inputFormat = SimpleDateFormat(

                "yyyy-MM-dd'T'HH:mm:ss",

                Locale.US
            )

            inputFormat.timeZone =
                TimeZone.getTimeZone("UTC")

            inputFormat.isLenient = false

            val date = inputFormat.parse(
                value.take(19)
            )

            val outputFormat = SimpleDateFormat(

                "dd/MM/yyyy - HH:mm",

                Locale("vi", "VN")
            )

            outputFormat.timeZone =
                TimeZone.getTimeZone(
                    "Asia/Ho_Chi_Minh"
                )

            if (date != null) {

                outputFormat.format(date)

            } else {

                value
            }

        } catch (_: Exception) {

            value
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