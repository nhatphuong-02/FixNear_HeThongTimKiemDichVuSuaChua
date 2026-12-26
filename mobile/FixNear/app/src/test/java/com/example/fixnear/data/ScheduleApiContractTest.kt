package com.example.fixnear.data

import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.core.network.apiRequest
import com.example.fixnear.data.api.customer.CustomerRepairQueryApi
import com.example.fixnear.data.api.manager.ManagerRepairApi
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** Đi qua Retrofit thật, chặn HTTP tại client; không hủy hoặc tạo lịch trên DB. */
class ScheduleApiContractTest {
    private var captured: Request? = null

    private fun retrofit(code: Int = 200, message: String = "Đã hủy lịch."): Retrofit =
        Retrofit.Builder()
            .baseUrl("https://example.invalid/")
            .addConverterFactory(GsonConverterFactory.create())
            .client(
                OkHttpClient.Builder().addInterceptor { chain ->
                    captured = chain.request()
                    okhttp3.Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(code)
                        .message("Test response")
                        .body(ResponseBody.create(MediaType.parse("application/json"),
                            JsonObject().apply { addProperty("message", message) }.toString()))
                        .build()
                }.build()
            )
            .build()

    @Test
    fun managerCancellationReachesCorrectRouteAndReadsSuccess() = runBlocking {
        val api = retrofit().create(ManagerRepairApi::class.java)
        val input = JsonObject().apply { addProperty("reason", "Khách cần đổi lịch") }
        val result = apiRequest { api.cancelSchedule(token = "Bearer test", shop = 17, schedule = 29, input = input) }
        assertTrue("Retrofit phải tạo được HTTP request: $result", result is ApiResult.Success)
        val request = requireNotNull(captured)
        assertEquals("POST", request.method())
        assertEquals("/api/manager/repair-schedules/29/cancel", request.url().encodedPath())
        assertEquals("17", request.url().queryParameter("shopId"))
        assertEquals("Bearer test", request.header("Authorization"))
        val buffer = Buffer()
        request.body()!!.writeTo(buffer)
        assertEquals("Khách cần đổi lịch", JsonParser.parseString(buffer.readUtf8()).asJsonObject.get("reason").asString)
    }

    @Test
    fun changedSchedulePreservesConflictAndBusinessMessage() = runBlocking {
        val api = retrofit(409, "Chỉ hủy lịch trước khi bắt đầu khảo sát.")
            .create(ManagerRepairApi::class.java)
        val result = apiRequest {
            api.cancelSchedule(token = "Bearer test", shop = 17, schedule = 29,
                input = JsonObject().apply { addProperty("reason", "Đổi lịch") })
        }
        assertTrue(result is ApiResult.Failure)
        result as ApiResult.Failure
        assertEquals(409, result.statusCode)
        assertEquals("Chỉ hủy lịch trước khi bắt đầu khảo sát.", result.message)
    }

    @Test
    fun proposalAndCustomerResponseKeepTheirBackendContracts() = runBlocking {
        val retrofit = retrofit()
        val manager = retrofit.create(ManagerRepairApi::class.java)
        assertTrue(apiRequest { manager.proposeSchedule("Bearer test", 17, JsonObject()) } is ApiResult.Success)
        assertEquals("/api/manager/repair-schedules", captured!!.url().encodedPath())
        assertEquals("17", captured!!.url().queryParameter("shopId"))

        val customer = retrofit.create(CustomerRepairQueryApi::class.java)
        assertTrue(apiRequest { customer.respondSchedule("Bearer test", 31, 29,
            JsonObject().apply { addProperty("accept", true) }) } is ApiResult.Success)
        assertEquals("/api/customers/me/repair-requests/31/schedules/29/respond", captured!!.url().encodedPath())
    }
}
