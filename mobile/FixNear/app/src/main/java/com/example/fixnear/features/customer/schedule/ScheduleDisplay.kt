package com.example.fixnear.features.customer.schedule

/** RepairScheduleStatus in backend. Confirmation is separate from the schedule status. */
object ScheduleDisplay {
    /** Không suy ra quá hạn nếu server trả ngày không hợp lệ. */
    fun isOverdue(value: String, now: java.time.Instant = java.time.Instant.now()): Boolean =
        runCatching {
                val zoned =
                    if (Regex("(Z|[+-][0-9]{2}:[0-9]{2})$").containsMatchIn(value)) value
                    else value + "Z"
                java.time.OffsetDateTime.parse(zoned).toInstant().isBefore(now)
            }
            .getOrDefault(false)

    fun time(value: String): String {
        // SQL DateTime columns store UTC but JSON can omit the offset.
        val zoned =
            if (Regex("(Z|[+-][0-9]{2}:[0-9]{2})$").containsMatchIn(value)) value else value + "Z"
        return com.example.fixnear.features.customer.repair.RepairUi.date(zoned)
    }

    fun isFuture(value: String): Boolean =
        runCatching {
                val zoned =
                    if (Regex("(Z|[+-][0-9]{2}:[0-9]{2})$").containsMatchIn(value)) value
                    else value + "Z"
                java.time.OffsetDateTime.parse(zoned).toInstant().isAfter(java.time.Instant.now())
            }
            .getOrDefault(false)

    fun status(value: String): String =
        when (value.lowercase()) {
            "1",
            "scheduled" -> "Đã đề xuất"
            "2",
            "rescheduled" -> "Đã đổi lịch"
            "3",
            "completed" -> "Đã hoàn thành"
            "4",
            "cancelled" -> "Đã hủy"
            else -> "Đang cập nhật"
        }
}
