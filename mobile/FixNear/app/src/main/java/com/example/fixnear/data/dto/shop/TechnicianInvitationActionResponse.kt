package com.example.fixnear.data.dto.shop

import com.example.fixnear.core.constants.shop.*

data class TechnicianInvitationActionResponse(
    val message: String,
    val invitationId: Int,
    val shopId: Int? = null,
    val status: Int? = null,
)
