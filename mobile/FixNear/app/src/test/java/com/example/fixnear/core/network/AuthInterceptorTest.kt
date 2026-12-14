package com.example.fixnear.core.network

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import org.junit.Assert.*
import org.junit.Test

class AuthInterceptorTest {
    private fun header(token: String?, explicit: String? = null): String? {
        var captured: String? = null
        val client =
            OkHttpClient.Builder()
                .addInterceptor(AuthInterceptor { token })
                .addInterceptor { chain ->
                    captured = chain.request().header("Authorization")
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(ResponseBody.create(null, ""))
                        .build()
                }
                .build()
        val request =
            Request.Builder()
                .url("https://example.invalid/")
                .apply { if (explicit != null) header("Authorization", explicit) }
                .build()
        client.newCall(request).execute().use { assertEquals(200, it.code()) }
        return captured
    }

    @Test
    fun rawTokenReceivesExactlyOnePrefix() {
        assertEquals("Bearer token", header("token"))
    }

    @Test
    fun existingPrefixIsNormalized() {
        assertEquals("Bearer token", header("  bearer token  "))
    }

    @Test
    fun explicitAuthorizationIsPreserved() {
        assertEquals("Bearer explicit", header("session", "Bearer explicit"))
    }

    @Test
    fun anonymousRequestHasNoAuthorization() {
        assertNull(header(null))
        assertNull(header("  "))
        assertNull(header("Bearer "))
    }
}
