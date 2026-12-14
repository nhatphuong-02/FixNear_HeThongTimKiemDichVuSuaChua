package com.example.fixnear.features.customer.repair

import com.google.gson.JsonObject

internal data class RepairProgressStep(
    val title: String,
    val phase: String,
    val timestamp: String,
    val note: String,
)

/** Thứ tự nghiệp vụ từ RepairRequestStatus; từ chối/hủy là nhánh kết thúc riêng. */
internal fun repairProgress(status: Int, history: List<JsonObject>): List<RepairProgressStep> {
    val stages =
        linkedMapOf(
            1 to "Chờ tiếp nhận",
            2 to "Đã tiếp nhận",
            4 to "Đã phân công",
            5 to "Đang khảo sát",
            6 to "Đã báo giá",
            7 to "Đã duyệt báo giá",
            8 to "Đang sửa chữa",
            9 to "Hoàn thành",
            10 to "Đã thanh toán",
        )
    val current = stages.keys.indexOf(status)
    val visited = history.map { RepairUiValue.number(it, "newStatus") }.toSet()
    val terminal = status in listOf(3, 11)
    if (terminal) stages[status] = if (status == 3) "Cửa hàng từ chối" else "Đã hủy yêu cầu"
    return stages.entries.mapIndexed { index, entry ->
        val event =
            history
                .filter { RepairUiValue.number(it, "newStatus") == entry.key }
                .maxByOrNull { RepairUiValue.text(it, "createdAt") }
        val phase =
            when {
                terminal && entry.key == status -> "stopped"
                entry.key == status && status != 10 -> "current"
                entry.key in visited || (!terminal && current >= 0 && index <= current) -> "done"
                else -> "pending"
            }
        RepairProgressStep(
            entry.value,
            phase,
            RepairUiValue.text(event, "createdAt"),
            RepairUiValue.text(event, "reason"),
        )
    }
}

/** Đọc JSON thuần để có thể kiểm thử tiến trình mà không khởi tạo Android UI. */
internal object RepairUiValue {
    fun text(obj: JsonObject?, key: String): String =
        obj?.get(key)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

    fun number(obj: JsonObject?, key: String): Int = text(obj, key).toIntOrNull() ?: 0
}
