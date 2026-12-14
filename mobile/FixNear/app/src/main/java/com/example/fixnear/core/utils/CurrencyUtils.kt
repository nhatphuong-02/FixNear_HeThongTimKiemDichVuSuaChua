package com.example.fixnear.core.utils

import java.text.NumberFormat
import java.util.Locale

object CurrencyUtils {

    private val vietnameseLocale = Locale.forLanguageTag("vi-VN")

    /** Định dạng số theo chuẩn Việt Nam. */
    fun formatNumber(value: Number, maxFractionDigits: Int = 3): String {

        val formatter = NumberFormat.getNumberInstance(vietnameseLocale)

        formatter.maximumFractionDigits = maxFractionDigits

        return formatter.format(value)
    }

    /** Định dạng số tiền Việt Nam */
    fun formatVnd(value: Number, maxFractionDigits: Int = 3): String {
        return "${formatNumber(value, maxFractionDigits)} đ"
    }

    /** Định dạng chuỗi số tiền nhận từ Backend. */
    fun formatVnd(value: String): String {

        val amount = value.toDoubleOrNull() ?: return "$value đ"

        return formatVnd(amount)
    }

    /** Định dạng khoảng giá dịch vụ. */
    fun formatPriceRange(minPrice: Number, maxPrice: Number): String {

        val min = formatNumber(minPrice)
        val max = formatNumber(maxPrice)

        return "$min - $max đ"
    }
}
