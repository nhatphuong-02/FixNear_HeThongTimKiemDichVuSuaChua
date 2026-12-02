package com.example.fixnear.ui.account

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.doOnTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.R
import com.example.fixnear.data.local.SessionManager
import com.example.fixnear.data.model.technician.TechnicianReviewProfile
import com.example.fixnear.data.remote.RetrofitClient
import com.example.fixnear.ui.assignment.TechnicianCatalogService
import com.example.fixnear.ui.assignment.UpdateTechnicianProfileRequest
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale

class TechnicianProfessionalProfileActivity :
    AppCompatActivity() {

    private lateinit var sessionManager: SessionManager

    // =====================================
    // CAC THANH PHAN GIAO DIEN
    // =====================================

    private lateinit var btnBack: View
    private lateinit var btnRetry: View
    private lateinit var btnSave: MaterialButton

    private lateinit var layoutContent: View
    private lateinit var layoutLoading: View
    private lateinit var layoutError: View
    private lateinit var layoutActions: View
    private lateinit var progressSave: View

    private lateinit var tvLoadingMessage: TextView
    private lateinit var tvError: TextView

    private lateinit var tvFullName: TextView
    private lateinit var tvRating: TextView
    private lateinit var tvExperience: TextView
    private lateinit var tvSpecializationCount: TextView

    private lateinit var tvSelectedCount: TextView
    private lateinit var tvNoSelected: TextView
    private lateinit var tvUnavailableWarning: TextView
    private lateinit var tvCatalogCount: TextView
    private lateinit var tvNoServices: TextView

    private lateinit var tilExperience: TextInputLayout
    private lateinit var tilIntroduction: TextInputLayout

    private lateinit var edtExperience: TextInputEditText
    private lateinit var edtIntroduction: TextInputEditText
    private lateinit var edtSearch: TextInputEditText

    private lateinit var chipGroupSelected: ChipGroup

    private lateinit var layoutServiceList: LinearLayout

    // =====================================
    // DU LIEU
    // =====================================

    private var currentProfile: TechnicianReviewProfile? = null

    private val catalogServices =
        mutableListOf<TechnicianCatalogService>()

    private val selectedServiceIds =
        linkedSetOf<Int>()

    private val originalServiceNames =
        mutableMapOf<Int, String>()

    private var isLoading = false

    private var isSaving = false

    private var catalogLoaded = false

    // =====================================
    // ON CREATE
    // =====================================

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContentView(
            R.layout.activity_technician_professional_profile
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

        loadProfessionalProfile()
    }

    // =====================================
    // ANH XA GIAO DIEN
    // =====================================

    private fun setupViews() {

        btnBack = findViewById(
            R.id.btnBackProfessionalProfile
        )

        btnRetry = findViewById(
            R.id.btnRetryProfessionalProfile
        )

        btnSave = findViewById(
            R.id.btnSaveProfessionalProfile
        )

        layoutContent = findViewById(
            R.id.layoutProfessionalContent
        )

        layoutLoading = findViewById(
            R.id.layoutProfessionalLoading
        )

        layoutError = findViewById(
            R.id.layoutProfessionalError
        )

        layoutActions = findViewById(
            R.id.layoutProfessionalActions
        )

        progressSave = findViewById(
            R.id.progressSaveProfessionalProfile
        )

        tvLoadingMessage = findViewById(
            R.id.tvProfessionalLoadingMessage
        )

        tvError = findViewById(
            R.id.tvProfessionalError
        )

        tvFullName = findViewById(
            R.id.tvProfessionalFullName
        )

        tvRating = findViewById(
            R.id.tvProfessionalRating
        )

        tvExperience = findViewById(
            R.id.tvProfessionalExperience
        )

        tvSpecializationCount = findViewById(
            R.id.tvProfessionalSpecializationCount
        )

        tvSelectedCount = findViewById(
            R.id.tvProfessionalSelectedCount
        )

        tvNoSelected = findViewById(
            R.id.tvProfessionalNoSelected
        )

        tvUnavailableWarning = findViewById(
            R.id.tvProfessionalUnavailableWarning
        )

        tvCatalogCount = findViewById(
            R.id.tvProfessionalCatalogCount
        )

        tvNoServices = findViewById(
            R.id.tvProfessionalNoServices
        )

        tilExperience = findViewById(
            R.id.tilProfessionalExperience
        )

        tilIntroduction = findViewById(
            R.id.tilProfessionalIntroduction
        )

        edtExperience = findViewById(
            R.id.edtProfessionalExperience
        )

        edtIntroduction = findViewById(
            R.id.edtProfessionalIntroduction
        )

        edtSearch = findViewById(
            R.id.edtProfessionalSearch
        )

        chipGroupSelected = findViewById(
            R.id.chipGroupProfessionalSelected
        )

        layoutServiceList = findViewById(
            R.id.layoutProfessionalServiceList
        )
    }

    // =====================================
    // SU KIEN GIAO DIEN
    // =====================================

    private fun setupEvents() {

        btnBack.setOnClickListener {

            if (!isSaving) {
                confirmExit()
            }
        }

        btnRetry.setOnClickListener {

            loadProfessionalProfile()
        }

        btnSave.setOnClickListener {

            saveProfessionalProfile()
        }

        edtSearch.doOnTextChanged { text, _, _, _ ->

            if (!isLoading && catalogLoaded) {

                renderServiceList(
                    text?.toString().orEmpty()
                )
            }
        }

        edtExperience.doOnTextChanged { _, _, _, _ ->

            tilExperience.error = null

            updateSaveButton()
        }

        edtIntroduction.doOnTextChanged { _, _, _, _ ->

            tilIntroduction.error = null

            updateSaveButton()
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : androidx.activity.OnBackPressedCallback(
                true
            ) {

                override fun handleOnBackPressed() {

                    if (!isSaving) {
                        confirmExit()
                    }
                }
            }
        )
    }

    // =====================================
    // TAI HO SO CHUYEN MON
    // =====================================

    private fun loadProfessionalProfile() {

        if (isLoading || isSaving) return

        isLoading = true

        catalogLoaded = false

        showLoading(
            "Đang tải hồ sơ chuyên môn..."
        )

        lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.technicianApi
                        .getMyReviewProfile()

                val profile = response.body()?.data

                if (!response.isSuccessful ||
                    profile == null
                ) {

                    currentProfile = null

                    showError(
                        getErrorMessage(
                            response.errorBody()?.string(),
                            "Không thể tải hồ sơ chuyên môn."
                        )
                    )

                    return@launch
                }

                currentProfile = profile

                // Tai day du danh muc dich vu
                tvLoadingMessage.text =
                    "Đang tải danh mục chuyên môn..."

                val services = loadAllCatalogServices()

                catalogServices.clear()

                catalogServices.addAll(services)

                catalogLoaded = true

                bindProfessionalProfile(profile)

                showContent()

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                catalogLoaded = false

                showError(
                    e.message
                        ?: "Không thể tải hồ sơ. Vui lòng thử lại."
                )

            } finally {

                isLoading = false

                updateSaveButton()
            }
        }
    }

    // =====================================
    // TAI TAT CA CAC TRANG DICH VU
    // =====================================

    private suspend fun loadAllCatalogServices():
            List<TechnicianCatalogService> {

        val result =
            mutableListOf<TechnicianCatalogService>()

        var page = 1

        var totalPages = 1

        var expectedTotal: Int? = null

        do {

            tvLoadingMessage.text =
                "Đang tải danh mục chuyên môn - trang $page..."

            val response =
                RetrofitClient.technicianApi
                    .getProfessionalServices(
                        keyword = null,
                        categoryId = null,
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
                        "Không thể tải đầy đủ danh mục chuyên môn."
                    )
                )
            }

            if (body.page != page ||
                body.totalPages < 0 ||
                body.total < 0
            ) {

                throw IllegalStateException(
                    "Dữ liệu phân trang chuyên môn không hợp lệ."
                )
            }

            if (expectedTotal == null) {

                expectedTotal = body.total

            } else if (expectedTotal != body.total) {

                throw IllegalStateException(
                    "Danh mục chuyên môn vừa thay đổi. Vui lòng thử lại."
                )
            }

            result.addAll(body.data)

            totalPages = body.totalPages

            page++

        } while (page <= totalPages)

        val distinctServices =
            result.distinctBy { it.serviceId }

        if (distinctServices.size != expectedTotal) {

            throw IllegalStateException(
                "Danh mục chuyên môn chưa được tải đầy đủ."
            )
        }

        return distinctServices
            .sortedWith(
                compareBy(
                    { it.categoryName },
                    { it.serviceName }
                )
            )
    }

    // =====================================
    // HIEN THI HO SO
    // =====================================

    private fun bindProfessionalProfile(
        profile: TechnicianReviewProfile
    ) {

        tvFullName.text =
            profile.fullName
                .takeIf { it.isNotBlank() }
                ?: sessionManager.getFullName()
                        ?: "Kỹ thuật viên"

        tvRating.text = String.format(
            Locale.US,
            "%.1f",
            profile.ratingAverage
        )

        tvExperience.text =
            profile.experienceYears
                ?.toString()
                ?: "--"

        tvSpecializationCount.text =
            profile.specializations.size.toString()

        edtExperience.setText(
            profile.experienceYears
                ?.toString()
                .orEmpty()
        )

        edtIntroduction.setText(
            profile.introduction.orEmpty()
        )

        selectedServiceIds.clear()

        originalServiceNames.clear()

        profile.specializations.forEach { specialization ->

            selectedServiceIds.add(
                specialization.serviceId
            )

            originalServiceNames[
                specialization.serviceId
            ] = specialization.serviceName
        }

        edtSearch.setText("")

        renderSelectedServices()

        renderServiceList("")

        updateUnavailableWarning()
    }

    // =====================================
    // HIEN THI CHUYEN MON DA CHON
    // =====================================

    private fun renderSelectedServices() {

        chipGroupSelected.removeAllViews()

        val catalogMap =
            catalogServices.associateBy {
                it.serviceId
            }

        val selectedIds =
            selectedServiceIds.toList()

        tvSelectedCount.text =
            "Đã chọn ${selectedIds.size} chuyên môn"

        tvNoSelected.visibility =
            if (selectedIds.isEmpty()) {

                View.VISIBLE

            } else {

                View.GONE
            }

        selectedIds.forEach { serviceId ->

            val service =
                catalogMap[serviceId]

            val serviceName =
                service?.serviceName
                    ?: originalServiceNames[serviceId]
                    ?: "Dịch vụ #$serviceId"

            val chip = Chip(this).apply {

                id = View.generateViewId()

                text = if (service == null) {

                    "$serviceName (không khả dụng)"

                } else {

                    serviceName
                }

                isCheckable = false

                isCloseIconVisible = true

                isEnabled = !isSaving

                setTextColor(
                    getColorValue(
                        R.color.text_primary_card
                    )
                )

                chipBackgroundColor =
                    ColorStateList.valueOf(
                        getColorValue(
                            R.color.card_cream
                        )
                    )

                chipStrokeColor =
                    ColorStateList.valueOf(
                        getColorValue(
                            R.color.accent_gold_dark
                        )
                    )

                chipStrokeWidth = dp(1).toFloat()

                closeIconTint =
                    ColorStateList.valueOf(
                        getColorValue(
                            R.color.accent_gold_dark
                        )
                    )

                setOnCloseIconClickListener {

                    if (!isSaving) {

                        removeSelectedService(serviceId)
                    }
                }
            }

            chipGroupSelected.addView(chip)
        }

        updateUnavailableWarning()

        updateSaveButton()
    }

    // =====================================
    // XOA CHUYEN MON
    // =====================================

    private fun removeSelectedService(
        serviceId: Int
    ) {

        val isAvailable =
            catalogServices.any {
                it.serviceId == serviceId
            }

        if (!isAvailable) {

            MaterialAlertDialogBuilder(this)
                .setTitle("Xóa chuyên môn")
                .setMessage(
                    "Chuyên môn này không còn trong danh mục " +
                            "dịch vụ hiện hành. Bạn có muốn " +
                            "xóa khỏi hồ sơ không?"
                )
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa") { _, _ ->

                    selectedServiceIds.remove(
                        serviceId
                    )

                    refreshSelections()
                }
                .show()

        } else {

            selectedServiceIds.remove(serviceId)

            refreshSelections()
        }
    }

    private fun refreshSelections() {

        renderSelectedServices()

        renderServiceList(
            edtSearch.text
                ?.toString()
                .orEmpty()
        )
    }

    // =====================================
    // TIM KIEM VA HIEN THI DICH VU
    // =====================================

    private fun renderServiceList(
        keyword: String
    ) {

        layoutServiceList.removeAllViews()

        val normalizedKeyword =
            normalizeText(keyword.trim())

        val filteredServices =
            catalogServices.filter { service ->

                normalizedKeyword.isBlank() ||

                        normalizeText(
                            service.serviceName
                        ).contains(normalizedKeyword) ||

                        normalizeText(
                            service.categoryName
                        ).contains(normalizedKeyword) ||

                        normalizeText(
                            service.description.orEmpty()
                        ).contains(normalizedKeyword)
            }

        tvCatalogCount.text =
            "Hiển thị ${filteredServices.size}/" +
                    "${catalogServices.size} dịch vụ"

        tvNoServices.visibility =
            if (filteredServices.isEmpty()) {

                View.VISIBLE

            } else {

                View.GONE
            }

        val groupedServices =
            filteredServices.groupBy {
                it.categoryName
            }

        groupedServices.forEach { (category, services) ->

            val categoryTitle = TextView(this).apply {

                text = category

                textSize = 13f

                setTypeface(
                    null,
                    android.graphics.Typeface.BOLD
                )

                setTextColor(
                    getColorValue(
                        R.color.accent_brown
                    )
                )

                setPadding(
                    dp(4),
                    dp(14),
                    dp(4),
                    dp(6)
                )
            }

            layoutServiceList.addView(
                categoryTitle,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )

            services.forEach { service ->

                val checkBox =
                    MaterialCheckBox(this).apply {

                        id = View.generateViewId()

                        text = service.serviceName

                        textSize = 14f

                        minHeight = dp(48)

                        isChecked =
                            selectedServiceIds.contains(
                                service.serviceId
                            )

                        isEnabled = !isSaving

                        setTextColor(
                            getColorValue(
                                R.color.text_primary_card
                            )
                        )

                        buttonTintList =
                            ColorStateList(
                                arrayOf(
                                    intArrayOf(
                                        android.R.attr.state_checked
                                    ),
                                    intArrayOf()
                                ),
                                intArrayOf(
                                    getColorValue(
                                        R.color.accent_gold_dark
                                    ),
                                    getColorValue(
                                        R.color.text_secondary_card
                                    )
                                )
                            )

                        setOnCheckedChangeListener {
                                _, checked ->

                            if (!isSaving) {

                                if (checked) {

                                    selectedServiceIds.add(
                                        service.serviceId
                                    )

                                } else {

                                    selectedServiceIds.remove(
                                        service.serviceId
                                    )
                                }

                                renderSelectedServices()
                            }
                        }
                    }

                layoutServiceList.addView(
                    checkBox,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }
        }
    }

    // =====================================
    // CHUYEN MON KHONG CON TRONG DANH MUC
    // =====================================

    private fun getUnavailableServiceIds(): List<Int> {

        if (!catalogLoaded) {
            return emptyList()
        }

        val availableIds =
            catalogServices.map {
                it.serviceId
            }.toSet()

        return selectedServiceIds.filter {
            it !in availableIds
        }
    }

    private fun updateUnavailableWarning() {

        val unavailable =
            getUnavailableServiceIds()

        if (unavailable.isEmpty()) {

            tvUnavailableWarning.visibility =
                View.GONE

        } else {

            tvUnavailableWarning.visibility =
                View.VISIBLE

            tvUnavailableWarning.text =
                "Có ${unavailable.size} chuyên môn không còn " +
                        "trong danh mục hiện hành. Hãy kiểm tra " +
                        "và chủ động xóa trước khi lưu."
        }
    }

    // =====================================
    // KIEM TRA DU LIEU THAY DOI
    // =====================================

    private fun hasChanges(): Boolean {

        val profile =
            currentProfile ?: return false

        if (!catalogLoaded) return false

        val experienceText =
            edtExperience.text
                ?.toString()
                ?.trim()
                .orEmpty()

        val introduction =
            edtIntroduction.text
                ?.toString()
                ?.trim()
                .orEmpty()

        val originalIds =
            profile.specializations.map {
                it.serviceId
            }.toSet()

        return experienceText !=
                profile.experienceYears
                    ?.toString()
                    .orEmpty() ||

                introduction !=
                profile.introduction
                    ?.trim()
                    .orEmpty() ||

                selectedServiceIds.toSet() != originalIds
    }

    // =====================================
    // XAC NHAN KHI THOAT
    // =====================================

    private fun confirmExit() {

        if (!hasChanges()) {

            finish()

            return
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Thay đổi chưa được lưu")
            .setMessage(
                "Bạn có thông tin chuyên môn chưa lưu. " +
                        "Bạn có muốn rời khỏi màn hình không?"
            )
            .setNegativeButton(
                "Tiếp tục chỉnh sửa",
                null
            )
            .setPositiveButton(
                "Rời khỏi"
            ) { _, _ ->

                finish()
            }
            .show()
    }

    // =====================================
    // KIEM TRA VA LUU HO SO
    // =====================================

    private fun saveProfessionalProfile() {

        if (isLoading || isSaving ||
            !catalogLoaded
        ) return

        currentProfile ?: return

        tilExperience.error = null

        tilIntroduction.error = null

        val experienceText =
            edtExperience.text
                ?.toString()
                ?.trim()
                .orEmpty()

        val experienceYears =
            experienceText.toIntOrNull()

        if (experienceText.isNotBlank() &&
            (experienceYears == null ||
                    experienceYears !in 0..60)
        ) {

            tilExperience.error =
                "Số năm kinh nghiệm phải từ 0 đến 60."

            edtExperience.requestFocus()

            return
        }

        val introduction =
            edtIntroduction.text
                ?.toString()
                ?.trim()
                .orEmpty()

        if (introduction.length > 2000) {

            tilIntroduction.error =
                "Giới thiệu không vượt quá 2000 ký tự."

            edtIntroduction.requestFocus()

            return
        }

        if (getUnavailableServiceIds().isNotEmpty()) {

            showMessage(
                "Vui lòng xử lý các chuyên môn " +
                        "không còn khả dụng trước khi lưu."
            )

            return
        }

        if (!hasChanges()) {

            showMessage(
                "Bạn chưa thay đổi thông tin nào."
            )

            return
        }

        val request =
            UpdateTechnicianProfileRequest(

                experienceYears = experienceYears,

                introduction =
                    introduction.ifBlank { null },

                serviceIds =
                    selectedServiceIds.toList()
            )

        // Xac nhan neu nguoi dung xoa tat ca
        if (request.serviceIds.isEmpty() &&
            currentProfile
                ?.specializations
                ?.isNotEmpty() == true
        ) {

            MaterialAlertDialogBuilder(this)
                .setTitle("Xóa toàn bộ chuyên môn")
                .setMessage(
                    "Bạn đang bỏ chọn tất cả chuyên môn. " +
                            "Bạn có chắc chắn muốn lưu không?"
                )
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                    "Xác nhận"
                ) { _, _ ->

                    submitProfessionalProfile(request)
                }
                .show()

        } else {

            submitProfessionalProfile(request)
        }
    }

    // =====================================
    // GOI API PUT
    // =====================================

    private fun submitProfessionalProfile(
        request: UpdateTechnicianProfileRequest
    ) {

        if (isLoading || isSaving ||
            !catalogLoaded
        ) return

        isSaving = true

        updateSavingState(true)

        lifecycleScope.launch {

            var savedSuccessfully = false

            try {

                val response =
                    RetrofitClient.technicianApi
                        .updateProfessionalProfile(
                            request
                        )

                if (response.isSuccessful) {

                    showMessage(
                        response.body()?.message
                            ?: "Cập nhật hồ sơ chuyên môn thành công."
                    )

                    savedSuccessfully = true

                } else {

                    showMessage(
                        getErrorMessage(
                            response.errorBody()?.string(),
                            "Không thể cập nhật hồ sơ chuyên môn."
                        )
                    )
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                showMessage(
                    "Không thể xác nhận kết quả cập nhật. " +
                            "Vui lòng mở lại hồ sơ để kiểm tra."
                )

            } finally {

                isSaving = false

                updateSavingState(false)
            }

            if (savedSuccessfully) {

                loadProfessionalProfile()
            }
        }
    }

    // =====================================
    // TRANG THAI LOADING
    // =====================================

    private fun showLoading(message: String) {

        layoutLoading.visibility =
            View.VISIBLE

        layoutContent.visibility =
            View.GONE

        layoutError.visibility =
            View.GONE

        layoutActions.visibility =
            View.GONE

        tvLoadingMessage.text =
            message

        btnSave.isEnabled = false
    }

    private fun showContent() {

        layoutLoading.visibility =
            View.GONE

        layoutError.visibility =
            View.GONE

        layoutContent.visibility =
            View.VISIBLE

        layoutActions.visibility =
            View.VISIBLE
    }

    private fun showError(message: String) {

        layoutLoading.visibility =
            View.GONE

        layoutContent.visibility =
            View.GONE

        layoutActions.visibility =
            View.GONE

        layoutError.visibility =
            View.VISIBLE

        tvError.text =
            message

        btnSave.isEnabled = false
    }

    // =====================================
    // TRANG THAI LUU DU LIEU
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

        btnBack.isEnabled = !saving

        edtExperience.isEnabled = !saving

        edtIntroduction.isEnabled = !saving

        edtSearch.isEnabled = !saving

        renderSelectedServices()

        renderServiceList(
            edtSearch.text
                ?.toString()
                .orEmpty()
        )

        updateSaveButton()
    }

    private fun updateSaveButton() {

        btnSave.isEnabled =

            !isLoading &&

                    !isSaving &&

                    catalogLoaded &&

                    currentProfile != null &&

                    hasChanges()
    }

    // =====================================
    // TIM KIEM TIENG VIET KHONG DAU
    // =====================================

    private fun normalizeText(
        value: String
    ): String {

        return Normalizer.normalize(
            value,
            Normalizer.Form.NFD
        )
            .replace(
                Regex("\\p{InCombiningDiacriticalMarks}+"),
                ""
            )
            .replace("đ", "d")
            .replace("Đ", "D")
            .lowercase(Locale.ROOT)
    }

    // =====================================
    // DOC LOI BACKEND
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
    // HAM HO TRO
    // =====================================

    private fun getColorValue(
        colorRes: Int
    ): Int {

        return ContextCompat.getColor(
            this,
            colorRes
        )
    }

    private fun dp(value: Int): Int {

        return (
                value *
                        resources.displayMetrics.density
                ).toInt()
    }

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