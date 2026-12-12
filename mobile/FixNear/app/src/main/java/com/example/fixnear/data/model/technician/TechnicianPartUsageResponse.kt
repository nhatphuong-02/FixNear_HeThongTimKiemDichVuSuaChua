package com.example.fixnear.data.model.technician

data class TechnicianPartUsageResponse(
    val message: String?,
    val data: List<TechnicianPartUsage>,
    val approvedParts: List<TechnicianApprovedPart>,
    val totalUsedAmount: Double
)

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
    val createdAt: String
)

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
    val canRecord: Boolean
)