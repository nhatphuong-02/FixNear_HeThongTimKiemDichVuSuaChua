package com.example.fixnear.ui.assignment

data class UpdateTechnicianPersonalInfoRequest(
    val fullName: String,
    val dateOfBirth: String?,
    val gender: Boolean?
)