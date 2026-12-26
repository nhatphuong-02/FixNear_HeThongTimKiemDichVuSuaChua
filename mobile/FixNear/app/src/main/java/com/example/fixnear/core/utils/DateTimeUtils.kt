package com.example.fixnear.core.utils

object DateTimeUtils {

    /** Chuyển ngày từ yyyy-MM-dd sang dd/MM/yyyy. Không thực hiện chuyển đổi múi giờ. */
    fun formatDate(value: String?, fallback: String = "--"): String {

        if (value.isNullOrBlank()) {
            return fallback
        }

        val parts = value.take(10).split("-")

        return if (parts.size == 3) {
            "${parts[2]}/${parts[1]}/${parts[0]}"
        } else {
            value
        }
    }

    /** Định dạng ngày giờ từ chuỗi ISO của Backend. Giữ nguyên giờ được Backend trả về. */
    fun formatDateTime(value: String?, fallback: String = "--", suffix: String = ""): String {

        if (value.isNullOrBlank()) {
            return fallback
        }

        val parts = value.take(10).split("-")

        if (parts.size != 3) {
            return value
        }

        val date = formatDate(value, fallback)

        val time = value.substringAfter("T", "").take(5)

        return if (time.isNotBlank()) {
            "$date $time$suffix"
        } else {
            date
        }
    }

    /** Định dạng ngày giờ dạng yyyy-MM-dd HH:mm:ss. */
    fun formatServerDateTime(value: String?, fallback: String = ""): String {

        if (value.isNullOrBlank()) {
            return fallback
        }

        return value.replace("T", " ").substringBefore(".").take(19)
    }
}
