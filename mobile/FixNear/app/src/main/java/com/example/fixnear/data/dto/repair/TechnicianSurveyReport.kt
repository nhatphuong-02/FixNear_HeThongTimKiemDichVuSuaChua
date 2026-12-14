package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class TechnicianSurveyReport(
    val repairReportId: Int,
    val repairRequestId: Int,
    val diagnosis: String,
    val recommendation: String?,
)
