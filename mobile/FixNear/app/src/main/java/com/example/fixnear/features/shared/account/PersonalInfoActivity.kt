package com.example.fixnear.features.shared.account

import android.app.DatePickerDialog
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.profile.PersonalProfileUpdate
import java.time.LocalDate
import okhttp3.MediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody

/** Thông tin cá nhân và ảnh đại diện có cùng bố cục ở mọi vai trò. */
open class PersonalInfoActivity : FeatureScreen() {
    private var dob: String? = null
    private val pickAvatar =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val type = contentResolver.getType(uri)
                if (type !in listOf("image/jpeg", "image/png")) message("Chọn ảnh PNG hoặc JPEG.")
                else {
                    val bytes =
                        try {
                            contentResolver.openInputStream(uri)?.use {
                                it.readBytesBounded(2 * 1024 * 1024)
                            }
                        } catch (_: Exception) {
                            null
                        }
                    if (bytes == null) message("Ảnh không đọc được hoặc lớn hơn 2 MB.")
                    else
                        request({
                            RetrofitClient.profileApi.avatar(
                                MultipartBody.Part.createFormData(
                                    "file",
                                    if (type == "image/png") "avatar.png" else "avatar.jpg",
                                    RequestBody.create(MediaType.parse(type!!), bytes),
                                )
                            )
                        }) {
                            message("Đã cập nhật ảnh đại diện.")
                        }
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading("Thông tin cá nhân", "Giữ hồ sơ chính xác để cửa hàng và khách hàng dễ liên hệ.")
        useActorNavigation(showBack = true)
        load()
    }

    private fun load() =
        request({ RetrofitClient.profileApi.me() }) { p ->
            while (content.childCount > 2) content.removeViewAt(2)
            cardText(
                card(),
                p.fullName,
                "${p.email.orEmpty()}\n${p.phone.orEmpty()}\nEmail và SĐT được cập nhật trong mục Bảo mật.",
            )
            action("Đổi ảnh đại diện") { pickAvatar.launch(arrayOf("image/jpeg", "image/png")) }
            action("Xóa ảnh đại diện") {
                request({ RetrofitClient.profileApi.deleteAvatar() }) {
                    message("Đã xóa ảnh đại diện.")
                }
            }
            section("Cập nhật hồ sơ")
            val name = field("Họ và tên").apply { setText(p.fullName) }
            dob =
                savedValue("birthday")?.let { it.takeIf { value -> value.isNotBlank() } }
                    ?: p.dateOfBirth
            if (savedValue("birthday") == "") dob = null
            val date = action("Ngày sinh: ${dob ?: "Chưa cung cấp"}") {}
            date.setOnClickListener {
                val initial =
                    runCatching { LocalDate.parse(dob) }
                        .getOrDefault(LocalDate.now().minusYears(18))
                DatePickerDialog(
                        this,
                        { _, y, m, d ->
                            dob = LocalDate.of(y, m + 1, d).toString()
                            rememberValue("birthday", dob)
                            date.text = "Ngày sinh: $dob"
                        },
                        initial.year,
                        initial.monthValue - 1,
                        initial.dayOfMonth,
                    )
                    .apply {
                        datePicker.maxDate = System.currentTimeMillis()
                        show()
                    }
            }
            val gender =
                selector("Giới tính", listOf("Chưa cung cấp", "Nữ", "Nam")).apply {
                    setSelection(
                        savedValue("gender")?.toIntOrNull()
                            ?: when (p.gender) {
                                false -> 1
                                true -> 2
                                null -> 0
                            }
                    )
                }
            gender.onItemSelectedListener =
                object : android.widget.AdapterView.OnItemSelectedListener {
                    override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit

                    override fun onItemSelected(
                        parent: android.widget.AdapterView<*>?,
                        view: android.view.View?,
                        pos: Int,
                        id: Long,
                    ) {
                        rememberValue("gender", pos.toString())
                    }
                }
            action("Lưu thông tin", primary = true) {
                val fullName = name.text.toString().trim()
                if (fullName.length !in 3..200) {
                    name.error = "Nhập họ tên từ 3–200 ký tự"
                    return@action
                }
                request({
                    RetrofitClient.profileApi.update(
                        PersonalProfileUpdate(
                            fullName,
                            dob,
                            if (gender.selectedItemPosition == 0) null
                            else gender.selectedItemPosition - 1,
                        )
                    )
                }) {
                    SessionManager(this).updateFullName(it.fullName)
                    message("Đã lưu thông tin cá nhân.")
                }
            }
        }
}

/** Dừng đọc ngay khi vượt giới hạn, tránh nạp một tệp ảnh lớn vào RAM. */
private fun java.io.InputStream.readBytesBounded(limit: Int): ByteArray? {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val n = read(buffer)
        if (n < 0) break
        if (out.size() + n > limit) return null
        out.write(buffer, 0, n)
    }
    return out.toByteArray().takeIf { it.isNotEmpty() }
}
