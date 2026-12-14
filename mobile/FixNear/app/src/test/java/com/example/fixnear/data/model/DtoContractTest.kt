package com.example.fixnear.data.model

import com.example.fixnear.data.dto.catalog.CustomerServiceItem
import com.example.fixnear.features.technician.quote.logic.QuoteDraftItem
import com.example.fixnear.features.technician.quote.logic.QuoteDraftPolicy
import com.example.fixnear.features.technician.quote.logic.QuoteDraftValidation
import com.google.gson.Gson
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class DtoContractTest {
    private val gson = Gson()

    @Test
    fun catalogJsonKeepsBackendFieldNamesAfterPackageMoves() {
        val service =
            gson.fromJson(
                """{"serviceId":7,"categoryId":2,"categoryName":"Điện lạnh","serviceName":"Điều hòa","description":null}""",
                CustomerServiceItem::class.java,
            )
        assertEquals(7, service.serviceId)
        assertEquals(2, service.categoryId)
        assertNull(service.description)
    }

    @Test
    fun quoteRequestDoesNotSendEstimatedPricesToTheBackend() {
        val validation =
            QuoteDraftPolicy.validate(42, null, listOf(QuoteDraftItem(1, 9, "Dịch vụ", 2.0, 500.0)))
                as QuoteDraftValidation.Valid
        val json = JsonParser.parseString(gson.toJson(validation.request)).asJsonObject
        assertEquals(42, json.get("repairRequestId").asInt)
        val detail = json.getAsJsonArray("details")[0].asJsonObject
        assertEquals(9, detail.get("serviceRefId").asInt)
        assertEquals(2.0, detail.get("quantity").asDouble, 0.0)
        assertFalse(detail.has("unitPrice"))
        assertFalse(detail.has("totalAmount"))
    }
}
