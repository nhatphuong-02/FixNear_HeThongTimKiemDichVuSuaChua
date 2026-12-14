package com.example.fixnear.features.warranty

import com.example.fixnear.data.dto.warranty.WarrantyRules
import org.junit.Assert.*
import org.junit.Test

class WarrantyRulesTest {
    @Test
    fun customerCanCancelOnlyBeforeAssignment() {
        assertEquals(listOf("cancel"), WarrantyRules.actions(1, 1, null, false))
        (2..4).forEach { assertTrue(WarrantyRules.actions(1, it, null, false).isEmpty()) }
    }

    @Test
    fun feedbackIsOfferedOnlyOnceAfterResolution() {
        assertEquals(listOf("feedback"), WarrantyRules.actions(1, 5, true, false))
        assertTrue(WarrantyRules.actions(1, 5, true, true).isEmpty())
    }

    @Test
    fun technicianMustInspectBeforeCompletionAndCannotReject() {
        assertEquals(listOf("inspection"), WarrantyRules.actions(3, 3, null, false))
        assertEquals(listOf("complete"), WarrantyRules.actions(3, 3, true, false))
        assertTrue(WarrantyRules.actions(3, 3, false, false).isEmpty())
        (1..7).forEach { assertFalse("reject" in WarrantyRules.actions(3, it, false, false)) }
    }

    @Test
    fun managerCanRejectInProgressOnlyAfterUncoveredInspection() {
        assertFalse("reject" in WarrantyRules.actions(2, 3, null, false))
        assertFalse("reject" in WarrantyRules.actions(2, 3, true, false))
        assertTrue("reject" in WarrantyRules.actions(2, 3, false, false))
    }

    @Test
    fun terminalStatesAndUnknownRolesHaveNoMutation() {
        (1..3).forEach { role ->
            (6..7).forEach { assertTrue(WarrantyRules.actions(role, it, true, false).isEmpty()) }
        }
        assertTrue(WarrantyRules.actions(4, 1, null, false).isEmpty())
    }
}
