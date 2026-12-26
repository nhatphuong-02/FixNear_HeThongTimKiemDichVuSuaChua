package com.example.fixnear.features.customer.schedule

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.*
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.CreamDialogs
import com.google.gson.JsonObject
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/** Uses the schedule version the user actually saw; backend handles races and permissions. */
object ScheduleActions {
    private fun token(a: AppCompatActivity) =
        "Bearer " + SessionManager(a).getToken().orEmpty().removePrefix("Bearer ")

    fun respond(
        a: AppCompatActivity,
        request: Int,
        schedule: Int,
        accept: Boolean,
        done: () -> Unit,
    ) {
        reason(
            a,
            if (accept) "Xác nhận lịch hẹn?" else "Từ chối lịch hẹn",
            !accept,
            { text ->
                RetrofitClient.customerRepairQueryApi.respondSchedule(
                    token(a),
                    request,
                    schedule,
                    JsonObject().apply {
                        addProperty("accept", accept)
                        if (!accept) addProperty("reason", text)
                    },
                )
            },
            done,
        )
    }

    fun cancel(
        a: AppCompatActivity,
        shop: Int,
        schedule: Int,
        onConflict: () -> Unit = {},
        done: () -> Unit,
    ) {
        reason(
            a,
            "Hủy lịch để đề xuất lại",
            true,
            { text ->
                RetrofitClient.managerRepairApi.cancelSchedule(
                    token = token(a),
                    schedule = schedule,
                    shop = shop,
                    input = JsonObject().apply { addProperty("reason", text) },
                )
            },
            done,
            onConflict,
        )
    }

    private fun reason(
        a: AppCompatActivity,
        title: String,
        required: Boolean,
        call: suspend (String) -> retrofit2.Response<JsonObject>,
        done: () -> Unit,
        onConflict: () -> Unit = done,
    ) {
        val builder = CreamDialogs.builder(a)
        val input =
            EditText(builder.context).apply {
                hint = "Lý do (tối đa 500 ký tự)"
                minLines = 3
            }
        val dialog =
            builder
                .setTitle(title)
                .setMessage(
                    if (required) "Nhập lý do để lưu lại lịch sử."
                    else "Vui lòng kiểm tra thời gian trước khi xác nhận."
                )
                .apply { if (required) setView(input) }
                .setNegativeButton("Quay lại", null)
                .setPositiveButton("Xác nhận", null)
                .create()
        dialog.setOnShowListener {
            dialog.getButton(-1).setOnClickListener {
                val text = input.text.toString().trim()
                if (required && (text.isBlank() || text.length > 500)) {
                    input.error = "Nhập lý do từ 1 đến 500 ký tự"
                    return@setOnClickListener
                }
                dialog.getButton(-1).isEnabled = false
                a.lifecycleScope.launch {
                    try {
                        when (val r = apiRequest { call(text) }) {
                            is ApiResult.Success -> {
                                dialog.dismiss()
                                done()
                            }
                            is ApiResult.Failure -> {
                                Toast.makeText(a, r.message, Toast.LENGTH_LONG).show()
                                if (r.statusCode == 409) {
                                    dialog.dismiss()
                                    // Xung đột chỉ tải lại trạng thái, không coi là hủy thành công
                                    // để mở form đề xuất lịch mới.
                                    onConflict()
                                }
                            }
                        }
                    } finally {
                        dialog.getButton(-1).isEnabled = true
                    }
                }
            }
        }
        dialog.show()
    }

    fun propose(a: AppCompatActivity, shop: Int, request: Int, technician: Int, done: () -> Unit) {
        val builder = CreamDialogs.builder(a)
        val box =
            LinearLayout(builder.context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(24, 12, 24, 12)
            }
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        var from =
            LocalDateTime.now(zone).plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0)
        var to = from.plusHours(1)
        val start = Button(builder.context)
        val end = Button(builder.context)
        fun render() {
            val f = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            start.text = "Từ: " + from.format(f)
            end.text = "Đến: " + to.format(f)
        }
        fun pick(isStart: Boolean) {
            val value = if (isStart) from else to
            DatePickerDialog(
                    a,
                    { _, y, m, d ->
                        TimePickerDialog(
                                a,
                                { _, h, min ->
                                    val chosen = LocalDateTime.of(y, m + 1, d, h, min)
                                    if (isStart) {
                                        from = chosen
                                        if (to <= from) to = from.plusHours(1)
                                    } else to = chosen
                                    render()
                                },
                                value.hour,
                                value.minute,
                                true,
                            )
                            .show()
                    },
                    value.year,
                    value.monthValue - 1,
                    value.dayOfMonth,
                )
                .apply { datePicker.minDate = System.currentTimeMillis() - 1000 }
                .show()
        }
        start.setOnClickListener { pick(true) }
        end.setOnClickListener { pick(false) }
        box.addView(start)
        box.addView(end)
        render()
        val dialog =
            builder
                .setTitle("Đề xuất lịch hẹn")
                .setMessage("Lịch được gửi cho khách hàng xác nhận. Giờ Việt Nam.")
                .setView(box)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Gửi đề xuất", null)
                .create()
        dialog.setOnShowListener {
            dialog.getButton(-1).setOnClickListener {
                if (from <= LocalDateTime.now(zone) || to <= from) {
                    Toast.makeText(
                            a,
                            "Chọn giờ trong tương lai và kết thúc sau bắt đầu.",
                            Toast.LENGTH_LONG,
                        )
                        .show()
                    return@setOnClickListener
                }
                dialog.getButton(-1).isEnabled = false
                a.lifecycleScope.launch {
                    try {
                        when (
                            val r = apiRequest {
                                RetrofitClient.managerRepairApi.proposeSchedule(
                                    token(a),
                                    shop,
                                    JsonObject().apply {
                                        addProperty("repairRequestId", request)
                                        addProperty("technicianId", technician)
                                        addProperty(
                                            "startTime",
                                            from.atZone(zone).toOffsetDateTime().toString(),
                                        )
                                        addProperty(
                                            "endTime",
                                            to.atZone(zone).toOffsetDateTime().toString(),
                                        )
                                    },
                                )
                            }
                        ) {
                            is ApiResult.Success -> {
                                dialog.dismiss()
                                done()
                            }
                            is ApiResult.Failure ->
                                Toast.makeText(a, r.message, Toast.LENGTH_LONG).show()
                        }
                    } finally {
                        dialog.getButton(-1).isEnabled = true
                    }
                }
            }
        }
        dialog.show()
    }
}
