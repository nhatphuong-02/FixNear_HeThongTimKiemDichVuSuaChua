package com.example.fixnear.features.technician.profile

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import androidx.activity.result.contract.ActivityResultContracts
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.technician.UpdateTechnicianProfileRequest
import com.example.fixnear.features.partner.requests.PartnerRequestsActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody

/** Chuyên môn hiện hành chỉ đổi sau khi admin duyệt; hồ sơ minh chứng dùng multipart thật. */
class TechnicianProfessionalProfileActivity : FeatureScreen() {
    private val selected = linkedMapOf<Int, String>()
    private var original = setOf<Int>()
    private var evidence = emptyList<Uri>()
    private lateinit var skills: android.widget.LinearLayout
    private lateinit var files: android.widget.TextView
    private val picker =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.size > 5) message("Chọn tối đa 5 ảnh minh chứng.")
            else {
                if (uris.isEmpty()) return@registerForActivityResult
                evidence = uris
                rememberValue(
                    "professional.evidence",
                    com.google.gson.Gson().toJson(uris.map { it.toString() }),
                )
                if (::files.isInitialized) files.text = "Đã chọn " + uris.size + " ảnh minh chứng"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading("Hồ sơ chuyên môn", "Kinh nghiệm, kỹ năng và hồ sơ xét duyệt của bạn.")
        action("Hồ sơ xác minh & yêu cầu đã gửi") {
            startActivity(Intent(this, PartnerRequestsActivity::class.java))
        }
        val verify =
            action("Đăng ký xác minh kỹ thuật viên", primary = true) {
                request({ RetrofitClient.partnerApi.verifyTechnician() }) { openRequest(it) }
            }
        loadOptions({ RetrofitClient.profileApi.me() }) {
            if (it.isTechnicianVerified) verify.visibility = android.view.View.GONE
        }
        savedValue("professional.evidence")?.let { raw ->
            runCatching {
                evidence =
                    com.google.gson.JsonParser.parseString(raw).asJsonArray.map {
                        Uri.parse(it.asString)
                    }
            }
        }
        load()
    }

    private fun openRequest(result: com.google.gson.JsonObject) {
        startActivity(
            Intent(this, PartnerRequestsActivity::class.java)
                .putExtra("REQUEST_ID", result.get("partnerRequestId")?.asInt ?: 0)
        )
    }

    private fun load() =
        request({ RetrofitClient.technicianApi.getMyReviewProfile() }) { response ->
            val p = response.data ?: return@request
            cardText(
                card(),
                p.fullName,
                "Kinh nghiệm: " +
                    (p.experienceYears ?: 0) +
                    " năm · " +
                    p.specializations.size +
                    " chuyên môn",
            )
            val years =
                field("Số năm kinh nghiệm", input = InputType.TYPE_CLASS_NUMBER).apply {
                    setText(p.experienceYears?.toString().orEmpty())
                }
            val intro =
                field("Giới thiệu chuyên môn (tối đa 1.000 ký tự)", multiline = true).apply {
                    setText(p.introduction)
                }
            // Màu chữ đen trên nền kem, không phụ thuộc theme nhập liệu của máy OEM.
            listOf(years, intro).forEach { input ->
                input.setTextColor(getColor(com.example.fixnear.R.color.text_primary_card))
                input.background =
                    android.graphics.drawable.GradientDrawable().apply {
                        setColor(getColor(com.example.fixnear.R.color.card_cream))
                        cornerRadius = dp(16).toFloat()
                    }
            }
            p.specializations.forEach { selected[it.serviceId] = it.serviceName }
            original = selected.keys.toSet()
            savedValue("professional.skills")?.let { raw ->
                runCatching {
                    val values = com.google.gson.JsonParser.parseString(raw).asJsonObject
                    selected.clear()
                    values.entrySet().forEach { selected[it.key.toInt()] = it.value.asString }
                }
            }
            section("Kỹ năng hiện có")
            skills = card()
            renderSkills()
            action("Chọn chuyên môn cần cập nhật") { chooseSkills() }
            section("Minh chứng khi đổi chuyên môn")
            files = label("Chọn 1–5 ảnh PNG/JPEG, mỗi ảnh tối đa 5 MB.")
            content.addView(files, spaced())
            action("Chọn ảnh minh chứng") { picker.launch(arrayOf("image/png", "image/jpeg")) }
            action("Lưu / gửi xét duyệt", primary = true) {
                val count = years.text.toString().toIntOrNull()
                if (count != null && count !in 0..60) {
                    years.error = "Từ 0 đến 60 năm"
                    return@action
                }
                if (intro.length() > 1000 || selected.isEmpty()) {
                    message("Chọn chuyên môn và giới thiệu tối đa 1.000 ký tự.")
                    return@action
                }
                if (selected.keys == original) {
                    request({
                        RetrofitClient.technicianApi.updateProfessionalProfile(
                            UpdateTechnicianProfileRequest(
                                count,
                                intro.text.toString().takeIf { it.isNotBlank() },
                                selected.keys.toList(),
                            )
                        )
                    }) {
                        message("Đã lưu thông tin chuyên môn.")
                    }
                } else {
                    if (evidence.isEmpty()) {
                        message("Cần ảnh minh chứng để gửi thay đổi chuyên môn.")
                        return@action
                    }
                    request({
                        val parts =
                            withContext(Dispatchers.IO) {
                                evidence.map { uri ->
                                    val mime = contentResolver.getType(uri)
                                    require(mime in listOf("image/png", "image/jpeg")) {
                                        "Ảnh phải là PNG/JPEG."
                                    }
                                    val bytes =
                                        contentResolver.openInputStream(uri)!!.use { stream ->
                                            val out = java.io.ByteArrayOutputStream()
                                            val buf = ByteArray(8192)
                                            while (true) {
                                                val n = stream.read(buf)
                                                if (n < 0) break
                                                require(out.size() + n <= 5 * 1024 * 1024) {
                                                    "Mỗi ảnh tối đa 5 MB."
                                                }
                                                out.write(buf, 0, n)
                                            }
                                            out.toByteArray()
                                        }
                                    MultipartBody.Part.createFormData(
                                        "evidence",
                                        if (mime == "image/png") "evidence.png" else "evidence.jpg",
                                        RequestBody.create(MediaType.parse(mime!!), bytes),
                                    )
                                }
                            }
                        fun body(v: String) = RequestBody.create(MediaType.parse("text/plain"), v)
                        RetrofitClient.partnerApi.specializations(
                            selected.keys.map {
                                MultipartBody.Part.createFormData("serviceIds", it.toString())
                            },
                            count?.let { body(it.toString()) },
                            body(intro.text.toString()),
                            parts,
                        )
                    }) {
                        message(
                            "Đã gửi chuyên môn để xét duyệt. Kỹ năng hiện tại được giữ đến khi duyệt."
                        )
                        openRequest(it)
                    }
                }
            }
        }

    private fun renderSkills() {
        skills.removeAllViews()
        cardText(
            skills,
            "Chuyên môn của bạn",
            "Chọn thêm hoặc bỏ chuyên môn trong bộ chọn bên dưới.",
        )
        if (selected.isEmpty()) {
            skills.addView(label("Chưa có chuyên môn", 14f, light = false), spaced())
            return
        }
        val group =
            com.google.android.material.chip.ChipGroup(this).apply {
                chipSpacingHorizontal = dp(8)
                chipSpacingVertical = dp(6)
            }
        selected.values.forEach { name ->
            group.addView(
                com.google.android.material.chip.Chip(this).apply {
                    text = name
                    textSize = 13f
                    maxWidth = resources.displayMetrics.widthPixels - dp(100)
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    isCheckable = false
                    isClickable = false
                    setTextColor(getColor(com.example.fixnear.R.color.text_primary_card))
                    chipBackgroundColor =
                        android.content.res.ColorStateList.valueOf(
                            getColor(com.example.fixnear.R.color.card_cream_variant)
                        )
                }
            )
        }
        skills.addView(group, spaced())
    }

    private fun chooseSkills() {
        showProfessionalSkillsDialog(this, selected) { chosen ->
            selected.clear()
            selected.putAll(chosen)
            rememberValue("professional.skills", com.google.gson.Gson().toJson(selected))
            renderSkills()
        }
    }
}
