package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class PartUsageRequest(
    val repairRequestId: Int,
    val repairPartId: Int,
    val quantity: Double,
    val note: String? = null,
)
