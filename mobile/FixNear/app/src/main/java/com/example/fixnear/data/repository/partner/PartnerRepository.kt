package com.example.fixnear.data.repository.partner

import com.example.fixnear.core.network.apiRequest
import com.example.fixnear.data.api.partner.PartnerApi
import com.google.gson.JsonObject

class PartnerRepository(private val api: PartnerApi) {
    suspend fun shops(page: Int) = apiRequest { api.shops(page) }

    suspend fun requests(page: Int) = apiRequest { api.requests(page) }

    suspend fun verify(id: Int) = apiRequest { api.verify(id) }

    suspend fun operational(id: Int, active: Boolean) = apiRequest { api.operational(id, active) }

    suspend fun close(id: Int, reason: String) = apiRequest {
        api.close(id, JsonObject().apply { addProperty("reason", reason) })
    }

    suspend fun transfer(id: Int, email: String, reason: String) = apiRequest {
        api.transfer(
            id,
            JsonObject().apply {
                addProperty("recipientEmail", email)
                addProperty("reason", reason)
            },
        )
    }
}
