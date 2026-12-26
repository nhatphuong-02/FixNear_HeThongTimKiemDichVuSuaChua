package com.example.fixnear.features.technician.assignment.logic

import com.example.fixnear.core.constants.repair.AssignStatus
import com.example.fixnear.core.constants.repair.RepairStatus

data class AssignmentActions(
    val groupChat: Boolean = false,
    val viewQuotes: Boolean = false,
    val startSurvey: Boolean = false,
    val surveyForm: Boolean = false,
    val surveyDone: Boolean = false,
    val saveSurvey: Boolean = false,
    val createQuote: Boolean = false,
    val repairProgress: Boolean = false,
)

/** Presentation rules only; API authorization remains enforced by the backend. */
object AssignmentActionPolicy {
    fun evaluate(
        fresh: Boolean,
        assignmentStatus: Int?,
        repairStatus: Int,
        surveyLoaded: Boolean,
        surveyExists: Boolean,
    ): AssignmentActions {
        if (!fresh || assignmentStatus != AssignStatus.ACCEPTED) return AssignmentActions()
        val inspecting = repairStatus == RepairStatus.INSPECTING
        val pastSurvey = repairStatus in RepairStatus.QUOTED..10
        return AssignmentActions(
            groupChat = true,
            viewQuotes = repairStatus in RepairStatus.INSPECTING..10,
            startSurvey = repairStatus == RepairStatus.ASSIGNED,
            surveyForm = surveyLoaded && (inspecting || (pastSurvey && surveyExists)),
            surveyDone = surveyLoaded && surveyExists && (inspecting || pastSurvey),
            saveSurvey = inspecting && surveyLoaded && !surveyExists,
            createQuote = inspecting && surveyLoaded && surveyExists,
            repairProgress = pastSurvey,
        )
    }
}
