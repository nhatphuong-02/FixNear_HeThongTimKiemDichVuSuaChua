package com.example.fixnear.data.payload.manager

import com.google.gson.JsonElement
import com.google.gson.JsonObject

internal fun extractRequests(body: JsonElement?): List<JsonObject>? {
    if (body == null || body.isJsonNull) return null

    val array =
        when {
            body.isJsonArray -> body.asJsonArray

            body.isJsonObject -> {
                val data = body.asJsonObject.get("data")

                when {
                    data?.isJsonArray == true -> {
                        data.asJsonArray
                    }

                    data?.isJsonObject == true -> {
                        val nested = data.asJsonObject

                        val list =
                            nested.get("items")
                                ?: nested.get("results")
                                ?: nested.get("repairRequests")

                        if (list?.isJsonArray == true) {
                            list.asJsonArray
                        } else {
                            return null
                        }
                    }

                    else -> return null
                }
            }

            else -> return null
        }

    return array.mapNotNull { element ->
        if (element.isJsonObject) {
            element.asJsonObject
        } else {
            null
        }
    }
}

internal fun JsonObject.textValue(vararg keys: String): String {
    for (key in keys) {
        val value =
            entrySet().firstOrNull { entry -> entry.key.equals(key, ignoreCase = true) }?.value

        if (value != null && !value.isJsonNull && value.isJsonPrimitive) {
            return value.asString
        }
    }

    return ""
}

internal fun JsonObject.intValue(vararg keys: String): Int {
    return textValue(*keys).toIntOrNull() ?: -1
}
