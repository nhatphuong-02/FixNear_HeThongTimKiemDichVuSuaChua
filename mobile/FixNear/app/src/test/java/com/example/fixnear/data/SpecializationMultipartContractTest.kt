package com.example.fixnear.data

import com.example.fixnear.data.api.partner.PartnerApi
import java.lang.reflect.ParameterizedType
import kotlinx.coroutines.runBlocking
import okhttp3.*
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class SpecializationMultipartContractTest {
    @Test
    fun retrofitSendsRepeatedServiceIdsAndEvidenceWithoutWildcardFailure() = runBlocking {
        val parameter =
            PartnerApi::class
                .java
                .methods
                .first { it.name == "specializations" }
                .genericParameterTypes[0]
                as ParameterizedType
        assertEquals(MultipartBody.Part::class.java, parameter.actualTypeArguments.single())
        var wire = ""
        val client =
            OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val buffer = Buffer()
                    chain.request().body()!!.writeTo(buffer)
                    wire = buffer.readUtf8()
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(
                            ResponseBody.create(
                                MediaType.parse("application/json"),
                                """{"partnerRequestId":77,"state":2}""",
                            )
                        )
                        .build()
                }
                .build()
        val api =
            Retrofit.Builder()
                .baseUrl("http://fixture.invalid/")
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(PartnerApi::class.java)
        val response =
            api.specializations(
                listOf(3, 8).map { MultipartBody.Part.createFormData("serviceIds", it.toString()) },
                RequestBody.create(MediaType.parse("text/plain"), "5"),
                RequestBody.create(MediaType.parse("text/plain"), "Kinh nghiệm sửa chữa"),
                listOf(
                    MultipartBody.Part.createFormData(
                        "evidence",
                        "proof.png",
                        RequestBody.create(MediaType.parse("image/png"), byteArrayOf(1, 2, 3)),
                    )
                ),
            )
        assertTrue(response.isSuccessful)
        assertEquals(77, response.body()!!.get("partnerRequestId").asInt)
        assertEquals(2, Regex("name=\"serviceIds\"").findAll(wire).count())
        assertTrue(wire.contains("name=\"evidence\"; filename=\"proof.png\""))
        assertTrue(wire.contains("name=\"experienceYears\""))
        client.dispatcher().executorService().shutdown()
    }
}
