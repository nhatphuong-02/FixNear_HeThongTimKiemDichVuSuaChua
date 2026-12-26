package com.example.fixnear.core.extensions

import com.example.fixnear.core.utils.CurrencyUtils

/** Chuyển số thành chuỗi tiền Việt Nam. */
fun Number.toVnd(maxFractionDigits: Int = 3): String {
    return CurrencyUtils.formatVnd(this, maxFractionDigits)
}

/** Định dạng chuỗi số tiền. */
fun String.toVnd(): String {
    return CurrencyUtils.formatVnd(this)
}

/** Định dạng số theo chuẩn Việt Nam. */
fun Number.toVietnameseNumber(maxFractionDigits: Int = 3): String {
    return CurrencyUtils.formatNumber(this, maxFractionDigits)
}
