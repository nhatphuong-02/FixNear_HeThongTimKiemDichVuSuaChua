package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class TechnicianApprovedPart(
    val repairPartId: Int,
    val partName: String,
    val partCode: String,
    val unit: String?,
    val isActive: Boolean,
    val approvedQuantity: Double,
    val usedQuantity: Double,
    val remainingQuantity: Double,
    val unitPrice: Double?,
    val hasPriceConflict: Boolean,
    val canRecord: Boolean,
)
