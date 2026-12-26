package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class ShopRepairItem(
    val shopRepairItemId: Int,
    val shopId: Int,
    val repairItemId: Int,
    val itemCode: String,
    val itemName: String,
    val description: String?,
    val unit: String?,
    val price: Double,
    val isActive: Boolean,
)
