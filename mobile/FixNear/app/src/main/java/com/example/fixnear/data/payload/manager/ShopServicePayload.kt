package com.example.fixnear.data.payload.manager

import com.google.gson.JsonElement
import com.google.gson.JsonObject

internal fun extractItems(body: JsonElement?): List<JsonObject> {

    if (body == null || !body.isJsonObject) {
        return emptyList()
    }

    val data = body.asJsonObject.get("data") ?: return emptyList()

    if (!data.isJsonArray) {
        return emptyList()
    }

    return data.asJsonArray.filter { it.isJsonObject }.map { it.asJsonObject }
}

internal fun getString(obj: JsonObject, name: String): String {
    val value = obj.get(name) ?: return ""

    if (value.isJsonNull || !value.isJsonPrimitive) {
        return ""
    }

    return value.asString
}

internal fun getInt(obj: JsonObject, name: String): Int {
    return getString(obj, name).toIntOrNull() ?: -1
}

internal fun getBoolean(obj: JsonObject, name: String): Boolean {
    return getString(obj, name).equals("true", ignoreCase = true)
}
