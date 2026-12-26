package com.example.fixnear.core.network

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Response

class ApiRequestTest {
    @Test
    fun businessFailureExplainsWhatTheUserMustFix() = runBlocking {
        val result =
            apiRequest<String> {
                Response.error(
                    409,
                    ResponseBody.create(
                        null,
                        """{"message":"Vui lòng bổ sung giấy phép kinh doanh."}""",
                    ),
                )
            }
                as ApiResult.Failure
        assertEquals("Vui lòng bổ sung giấy phép kinh doanh.", result.message)
    }

    @Test
    fun validationResponseShowsFieldMessagesWithoutInternalKeys() = runBlocking {
        val result =
            apiRequest<String> {
                Response.error(
                    400,
                    ResponseBody.create(
                        null,
                        """{"errors":{"RecipientEmail":["Email không hợp lệ"]}}""",
                    ),
                )
            }
                as ApiResult.Failure
        assertEquals("Email không hợp lệ", result.message)
    }

    @Test
    fun serverFailureNeverDisplaysRawDetails() = runBlocking {
        val result =
            apiRequest<String> {
                Response.error(
                    500,
                    ResponseBody.create(null, """{"message":"internal database detail"}"""),
                )
            }
                as ApiResult.Failure
        assertFalse(result.message.contains("database"))
    }

    @Test
    fun successfulResponsePreservesData() = runBlocking {
        assertEquals(
            ApiResult.Success(listOf("service")),
            apiRequest { Response.success(listOf("service")) },
        )
    }

    @Test
    fun emptyListIsValidButMissingBodyIsAnError() = runBlocking {
        assertEquals(
            ApiResult.Success(emptyList<String>()),
            apiRequest { Response.success(emptyList<String>()) },
        )
        assertTrue(apiRequest { Response.success<String>(null) } is ApiResult.Failure)
    }

    @Test
    fun unauthorizedResponsePreservesStatusAndHidesServerDetails() = runBlocking {
        val result = apiRequest {
            Response.error<String>(401, ResponseBody.create(null, "private server detail"))
        }
        assertTrue(result is ApiResult.Failure)
        result as ApiResult.Failure
        assertEquals(401, result.statusCode)
        assertFalse(result.message.contains("private"))
    }

    @Test
    fun connectionFailureHasAnActionableMessage() = runBlocking {
        val result =
            apiRequest<String> { throw IOException("internal address") } as ApiResult.Failure
        assertTrue(result.message.contains("Kiểm tra mạng"))
        assertNull(result.statusCode)
    }

    @Test
    fun cancellationIsNeverConvertedToAnError() = runBlocking {
        try {
            apiRequest<String> { throw CancellationException("screen closed") }
            fail("Cancellation must reach the caller")
        } catch (expected: CancellationException) {
            assertEquals("screen closed", expected.message)
        }
    }
}
