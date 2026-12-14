package com.example.fixnear.features.repair

import com.example.fixnear.features.customer.repair.repairProgress
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class RepairProgressTest {
    @Test
    fun paidRequestCompletesAllNineMilestones() {
        val steps = repairProgress(10, emptyList())
        assertEquals(9, steps.size)
        assertTrue(steps.all { it.phase == "done" })
    }

    @Test
    fun repairingLeavesCompletionAndPaymentPending() {
        val steps = repairProgress(8, emptyList())
        assertEquals("current", steps[6].phase)
        assertEquals("pending", steps[7].phase)
        assertEquals("pending", steps[8].phase)
    }

    @Test
    fun cancelledRequestDoesNotMarkUnperformedRepairAsDone() {
        val event =
            JsonParser.parseString("""{"newStatus":2,"createdAt":"2026-12-13T08:00:00"}""")
                .asJsonObject
        val steps = repairProgress(11, listOf(event))
        assertEquals("done", steps[1].phase)
        assertEquals("pending", steps[6].phase)
        assertEquals("stopped", steps.last().phase)
    }
}
