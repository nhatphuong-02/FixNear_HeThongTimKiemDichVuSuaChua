package com.example.fixnear.domain.repair

import com.example.fixnear.core.constants.repair.AssignStatus
import com.example.fixnear.core.constants.repair.RepairStatus
import com.example.fixnear.features.technician.assignment.logic.*
import org.junit.Assert.*
import org.junit.Test

class AssignmentActionPolicyTest {
    @Test
    fun staleDataCannotExposeActions() {
        assertEquals(
            AssignmentActions(),
            AssignmentActionPolicy.evaluate(false, AssignStatus.ACCEPTED, 5, true, true),
        )
    }

    @Test
    fun unacceptedAssignmentCannotExposeActions() {
        for (status in
            listOf(
                null,
                AssignStatus.OFFERED,
                AssignStatus.REJECTED,
                AssignStatus.CANCELLED,
            )) assertEquals(
            AssignmentActions(),
            AssignmentActionPolicy.evaluate(true, status, 5, true, true),
        )
    }

    @Test
    fun assignedWorkStartsWithSurvey() {
        val actions =
            AssignmentActionPolicy.evaluate(
                true,
                AssignStatus.ACCEPTED,
                RepairStatus.ASSIGNED,
                false,
                false,
            )
        assertTrue(actions.startSurvey)
        assertFalse(actions.createQuote)
        assertFalse(actions.repairProgress)
    }

    @Test
    fun quoteRequiresASavedSurveyAndNoDuplicateSurveySave() {
        val before =
            AssignmentActionPolicy.evaluate(
                true,
                AssignStatus.ACCEPTED,
                RepairStatus.INSPECTING,
                true,
                false,
            )
        assertTrue(before.saveSurvey)
        assertFalse(before.createQuote)
        val after =
            AssignmentActionPolicy.evaluate(
                true,
                AssignStatus.ACCEPTED,
                RepairStatus.INSPECTING,
                true,
                true,
            )
        assertFalse(after.saveSurvey)
        assertTrue(after.createQuote)
    }

    @Test
    fun surveyFormWaitsForTheServerResult() {
        val actions =
            AssignmentActionPolicy.evaluate(
                true,
                AssignStatus.ACCEPTED,
                RepairStatus.INSPECTING,
                false,
                false,
            )
        assertFalse(actions.surveyForm)
        assertFalse(actions.saveSurvey)
        assertFalse(actions.createQuote)
    }

    @Test
    fun completedWorkflowShowsHistoryRatherThanNewSurveyOrQuote() {
        for (status in RepairStatus.QUOTED..10) {
            val actions =
                AssignmentActionPolicy.evaluate(true, AssignStatus.ACCEPTED, status, true, true)
            assertTrue(actions.repairProgress)
            assertTrue(actions.viewQuotes)
            assertTrue(actions.surveyDone)
            assertFalse(actions.saveSurvey)
            assertFalse(actions.createQuote)
        }
    }
}
