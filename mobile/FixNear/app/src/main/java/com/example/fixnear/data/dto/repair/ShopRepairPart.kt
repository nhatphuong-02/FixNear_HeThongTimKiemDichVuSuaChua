package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class ShopRepairPart(
    val shopRepairPartId: Int,
    val shopId: Int,
    val repairPartId: Int,
    val partCode: String,
    val partName: String,
    val description: String?,
    val unit: String?,
    val price: Double,
    val isActive: Boolean,
)
