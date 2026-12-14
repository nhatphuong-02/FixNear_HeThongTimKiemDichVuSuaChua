package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class TechnicianPartUsage(
    val repairPartUsageId: Int,
    val repairRequestId: Int,
    val repairPartId: Int,
    val partName: String,
    val partCode: String,
    val unit: String?,
    val quantity: Double,
    val unitPriceAtUsage: Double,
    val amount: Double,
    val note: String?,
    val createdAt: String,
)
