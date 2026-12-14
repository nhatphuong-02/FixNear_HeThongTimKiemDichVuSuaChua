package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class CompleteRequest(
    val result: String,
    val workDescription: String? = null,
    val recommendation: String? = null,
)
