package com.example.fixnear.ui.assignment

data class TechnicianShopSummary(

    val technicianShopId: Int,

    val shopId: Int,

    val shopName: String,

    val logoUrl: String? = null,

    val phone: String? = null,

    val status: Int,

    val isPrimary: Boolean,

    val joinedAt: String
)