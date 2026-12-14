package com.example.fixnear.core.extensions

import com.example.fixnear.core.utils.DateTimeUtils

/** Định dạng ngày. */
fun String?.toDisplayDate(fallback: String = "--"): String {
    return DateTimeUtils.formatDate(this, fallback)
}

/** Định dạng ngày và giờ. */
fun String?.toDisplayDateTime(fallback: String = "--", suffix: String = ""): String {
    return DateTimeUtils.formatDateTime(this, fallback, suffix)
}

/** Định dạng ngày giờ của Backend. */
fun String?.toServerDateTime(fallback: String = ""): String {
    return DateTimeUtils.formatServerDateTime(this, fallback)
}
