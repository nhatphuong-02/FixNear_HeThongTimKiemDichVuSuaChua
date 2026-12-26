package com.example.fixnear.data.dto.shop

import com.example.fixnear.core.constants.shop.*

data class TechnicianInvitation(
    val invitationId: Int,
    val shopId: Int,
    val shopName: String,
    val email: String,
    val status: Int,
    val createdAt: String,
    val expiresAt: String,
    val respondedAt: String? = null,
)
