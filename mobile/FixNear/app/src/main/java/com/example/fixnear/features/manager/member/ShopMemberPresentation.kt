package com.example.fixnear.features.manager.member

import com.google.gson.JsonElement
import com.google.gson.JsonObject

/** Đồng bộ Domain.Enums.TechnicianShopInvitationStatus; không trả mã số ra UI. */
internal fun invitationStatusLabel(status: String): String =
    when (status.lowercase()) {
        "1",
        "pending" -> "Chờ phản hồi"
        "2",
        "accepted" -> "Đã chấp nhận"
        "3",
        "rejected" -> "Đã từ chối"
        "4",
        "expired" -> "Đã hết hạn"
        "5",
        "cancelled" -> "Đã hủy"
        else -> "Đang cập nhật"
    }

internal fun memberRows(body: JsonElement?): List<JsonObject> {
    val data = if (body?.isJsonObject == true) body.asJsonObject.get("data") else body
    return data
        ?.takeIf { it.isJsonArray }
        ?.asJsonArray
        ?.mapNotNull { it.takeIf { row -> row.isJsonObject }?.asJsonObject }
        .orEmpty()
}

internal fun JsonObject.memberText(vararg keys: String): String =
    keys
        .firstNotNullOfOrNull { key ->
            get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
        }
        .orEmpty()
