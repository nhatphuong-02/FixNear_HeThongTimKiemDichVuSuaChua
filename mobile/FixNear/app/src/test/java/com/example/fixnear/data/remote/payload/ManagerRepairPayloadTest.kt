package com.example.fixnear.data.remote.payload

import com.example.fixnear.data.payload.manager.*
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class ManagerRepairPayloadTest {
    @Test
    fun acceptsBothFlatAndNestedListEnvelopes() {
        for (json in
            listOf(
                """[{"repairRequestId":7}]""",
                """{"data":[{"repairRequestId":7}]}""",
                """{"data":{"items":[{"repairRequestId":7}]}}""",
            )) {
            val items = extractRequests(JsonParser.parseString(json))!!
            assertEquals(7, items.single().intValue("repairRequestId", "id"))
        }
    }

    @Test
    fun invalidEnvelopeIsDifferentFromAValidEmptyList() {
        assertNull(extractRequests(JsonParser.parseString("""{"data":null}""")))
        assertEquals(emptyList<Any>(), extractRequests(JsonParser.parseString("[]")))
    }

    @Test
    fun keyAliasesAreCaseInsensitiveAndNestedObjectsAreIgnored() {
        val item =
            JsonParser.parseString("""{"ID":12,"CustomerFullName":"Lan","description":{}}""")
                .asJsonObject
        assertEquals(12, item.intValue("repairRequestId", "id"))
        assertEquals("Lan", item.textValue("customerName", "customerFullName"))
        assertEquals("", item.textValue("description"))
    }
}
