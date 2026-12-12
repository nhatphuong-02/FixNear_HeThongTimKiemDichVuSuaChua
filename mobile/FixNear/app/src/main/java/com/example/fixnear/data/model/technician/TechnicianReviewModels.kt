package com.example.fixnear.data.model.technician

import com.example.fixnear.data.model.customer.ShopReview

// Thong tin ho so ky thuat vien
data class TechnicianReviewProfile(

    val technicianId: Int,

    val ratingAverage: Double,

    // Thong tin ca nhan
    val userId: Int = 0,

    val fullName: String = "",

    val email: String? = null,

    val phone: String? = null,

    val avatarUrl: String? = null,

    val dateOfBirth: String? = null,

    val gender: Boolean? = null,

    val status: Int? = null,

    val createdAt: String? = null,

    val updatedAt: String? = null,

    val lastLoginAt: String? = null,

    // Ho so chuyen mon
    val experienceYears: Int? = null,

    val introduction: String? = null,

    val specializations: List<TechnicianProfileSpecialization> =
        emptyList()
)

// Chuyen mon cua ky thuat vien
data class TechnicianProfileSpecialization(

    val serviceId: Int,

    val serviceName: String,

    val note: String? = null
)

// Danh sach danh gia
data class TechnicianReviewPage(

    val technicianId: Int,

    val totalCount: Int,

    val page: Int,

    val pageSize: Int,

    val reviews: List<ShopReview>
)