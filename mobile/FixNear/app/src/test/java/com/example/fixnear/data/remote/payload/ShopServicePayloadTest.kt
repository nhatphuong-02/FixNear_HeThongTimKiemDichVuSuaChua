package com.example.fixnear.data.remote.payload

import com.example.fixnear.data.payload.manager.*
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class ShopServicePayloadTest {
    @Test
    fun missingAndMalformedEnvelopesAreEmpty() {
        assertTrue(extractItems(null).isEmpty())
        assertTrue(extractItems(JsonParser.parseString("[]")).isEmpty())
        assertTrue(extractItems(JsonParser.parseString("""{"data":null}""")).isEmpty())
    }

    @Test
    fun mixedArrayOnlyExposesObjectEntries() {
        val items =
            extractItems(JsonParser.parseString("""{"data":[null,1,{"shopServiceId":7}]}"""))
        assertEquals(1, items.size)
        assertEquals(7, getInt(items.single(), "shopServiceId"))
    }

    @Test
    fun missingAndNestedFieldsDoNotCrashTheScreen() {
        val item =
            JsonParser.parseString("""{"name":{},"id":"invalid","active":true}""").asJsonObject
        assertEquals("", getString(item, "name"))
        assertEquals("", getString(item, "missing"))
        assertEquals(-1, getInt(item, "id"))
        assertTrue(getBoolean(item, "active"))
        assertFalse(getBoolean(item, "missing"))
    }
}
