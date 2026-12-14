package com.example.fixnear.domain.quote

import com.example.fixnear.features.technician.quote.logic.*
import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class QuoteDraftPolicyTest {
    private fun item(type: Int = 1, id: Int = 5, quantity: Double = 1.0, price: Double? = 100.0) =
        QuoteDraftItem(type, id, "Sửa chữa", quantity, price)

    @Test
    fun eachLineRoundsBeforeAddingToTheTotal() {
        assertEquals(
            BigDecimal("0.68"),
            QuoteDraftPolicy.estimatedTotal(listOf(item(price = 0.335), item(price = 0.335))),
        )
    }

    @Test
    fun unknownAndNonFinitePricesCannotProduceAnEstimate() {
        for (price in listOf(null, Double.NaN, Double.POSITIVE_INFINITY, -1.0)) assertNull(
            QuoteDraftPolicy.estimatedTotal(listOf(item(price = price)))
        )
    }

    @Test
    fun invalidQuantitiesAreRejected() {
        for (quantity in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) assertTrue(
            QuoteDraftPolicy.validate(1, null, listOf(item(quantity = quantity)))
                is QuoteDraftValidation.Invalid
        )
    }

    @Test
    fun requestUsesOnlyTheReferenceForItsItemType() {
        val result =
            QuoteDraftPolicy.validate(12, "2026-12-20", (1..3).map { item(type = it) })
                as QuoteDraftValidation.Valid
        assertEquals(12, result.request.repairRequestId)
        assertEquals("2026-12-20", result.request.validUntil)
        val details = result.request.details
        assertEquals(5, details[0].serviceRefId)
        assertNull(details[0].repairItemRefId)
        assertNull(details[0].repairPartRefId)
        assertNull(details[1].serviceRefId)
        assertEquals(5, details[1].repairItemRefId)
        assertNull(details[2].repairItemRefId)
        assertEquals(5, details[2].repairPartRefId)
    }

    @Test
    fun invalidIdentifiersTypesAndExcessiveDescriptionAreRejected() {
        for (entry in
            listOf(
                item(id = 0),
                item(type = 4),
                item().copy(description = "x".repeat(501)),
            )) assertTrue(
            QuoteDraftPolicy.validate(1, null, listOf(entry)) is QuoteDraftValidation.Invalid
        )
        assertTrue(
            QuoteDraftPolicy.validate(0, null, listOf(item())) is QuoteDraftValidation.Invalid
        )
    }

    @Test
    fun emptyDraftAndDecimalOverflowAreRejected() {
        assertTrue(QuoteDraftPolicy.validate(1, null, emptyList()) is QuoteDraftValidation.Invalid)
        assertTrue(
            QuoteDraftPolicy.validate(1, null, listOf(item(price = 1e16)))
                is QuoteDraftValidation.Invalid
        )
        assertTrue(
            QuoteDraftPolicy.validate(1, null, listOf(item(quantity = 1e16, price = 0.0)))
                is QuoteDraftValidation.Invalid
        )
    }
}
