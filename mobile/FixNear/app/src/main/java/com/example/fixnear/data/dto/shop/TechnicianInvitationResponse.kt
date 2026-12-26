package com.example.fixnear.data.dto.shop

import com.example.fixnear.core.constants.shop.*

data class TechnicianInvitationResponse(
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val totalPages: Int,
    val data: List<TechnicianInvitation>,
)
