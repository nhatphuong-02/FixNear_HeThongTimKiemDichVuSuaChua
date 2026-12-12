package com.example.fixnear.ui.assignment

data class UpdateTechnicianProfileRequest(
    val experienceYears: Int?,
    val introduction: String?,
    val serviceIds: List<Int>
)