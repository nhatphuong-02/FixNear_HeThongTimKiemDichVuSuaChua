package com.example.fixnear.data

import com.example.fixnear.features.customer.schedule.ScheduleDisplay
import com.example.fixnear.features.partner.requests.requestDocuments
import com.example.fixnear.features.shared.operations.quoteTotalWithFees
import com.google.gson.JsonParser
import java.math.BigDecimal
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class WorkflowParityTest {
    @Test
    fun baseQuoteAddsBothSnapshotFeesExactlyOnce() {
        val quote =
            JsonParser.parseString(
                    """{"totalAmount":580000,"travelFee":20000,"platformFee":15000,"isSupplemental":false}"""
                )
                .asJsonObject
        assertEquals(BigDecimal("615000"), quoteTotalWithFees(quote))
    }

    @Test
    fun supplementalQuoteDoesNotChargeBaseFeesAgain() {
        val quote =
            JsonParser.parseString(
                    """{"totalAmount":100000,"travelFee":20000,"platformFee":15000,"isSupplemental":true}"""
                )
                .asJsonObject
        assertEquals(BigDecimal("100000"), quoteTotalWithFees(quote))
    }

    @Test
    fun documentsFollowWorkflowKindRatherThanAllPossibleTypes() {
        assertFalse(requestDocuments(1).any { it.type == "qualification" })
        assertFalse(requestDocuments(2).any { it.type == "business_license" })
        assertTrue(requestDocuments(3).any { it.type == "transfer_agreement" })
        assertFalse(requestDocuments(4).any { it.type == "transfer_agreement" })
        assertTrue(requestDocuments(5).any { it.type == "experience" })
    }

    @Test
    fun overdueClockHandlesUtcOffsetsAndRejectsMalformedDates() {
        val now = Instant.parse("2026-12-15T10:00:00Z")
        assertTrue(ScheduleDisplay.isOverdue("2026-12-15T09:00:00", now))
        assertTrue(ScheduleDisplay.isOverdue("2026-12-15T16:00:00+07:00", now))
        assertFalse(ScheduleDisplay.isOverdue("2026-12-15T11:00:00Z", now))
        assertFalse(ScheduleDisplay.isOverdue("ngày không hợp lệ", now))
    }
}
