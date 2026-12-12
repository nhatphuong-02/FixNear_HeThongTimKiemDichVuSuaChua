package com.example.fixnear.data.model.technician

data class TechnicianSurveyResponse(
    val data: TechnicianSurveyReport?
)

data class TechnicianSurveyReport(
    val repairReportId: Int,
    val repairRequestId: Int,
    val diagnosis: String,
    val recommendation: String?
)