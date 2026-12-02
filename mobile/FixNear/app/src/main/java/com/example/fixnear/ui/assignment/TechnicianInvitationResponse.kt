package com.example.fixnear.ui.assignment

data class TechnicianInvitationResponse(
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val totalPages: Int,
    val data: List<TechnicianInvitation>
)

data class TechnicianInvitation(
    val invitationId: Int,
    val shopId: Int,
    val shopName: String,
    val email: String,
    val status: Int,
    val createdAt: String,
    val expiresAt: String,
    val respondedAt: String? = null
)

data class TechnicianInvitationActionResponse(
    val message: String,
    val invitationId: Int,
    val shopId: Int? = null,
    val status: Int? = null
)

object TechnicianInvitationStatus {

    const val PENDING = 1

    const val ACCEPTED = 2

    const val REJECTED = 3

    const val EXPIRED = 4

    const val CANCELLED = 5
}