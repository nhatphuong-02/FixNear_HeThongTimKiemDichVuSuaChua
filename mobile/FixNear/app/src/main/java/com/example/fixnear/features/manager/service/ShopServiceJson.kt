package com.example.fixnear.features.manager.service

import com.example.fixnear.core.utils.CurrencyUtils

internal fun formatMoney(value: String): String =
    value.toDoubleOrNull()?.let { CurrencyUtils.formatNumber(it, maxFractionDigits = 0) } ?: value
