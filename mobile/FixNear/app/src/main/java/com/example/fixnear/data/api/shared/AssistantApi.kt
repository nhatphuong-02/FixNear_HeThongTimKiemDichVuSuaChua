package com.example.fixnear.data.api.shared

import com.example.fixnear.data.dto.assistant.*
import retrofit2.Response
import retrofit2.http.*

interface AssistantApi {
    @POST("api/services/suggestions")
    suspend fun diagnose(@Body input: DiagnosisInput): Response<DiagnosisResult>

    @GET("api/chatbot/conversations")
    suspend fun conversations(@Query("page") page: Int): Response<List<Conversation>>

    @POST("api/chatbot/conversations")
    suspend fun create(@Body input: ConversationInput): Response<Conversation>

    @GET("api/chatbot/conversations/context")
    suspend fun context(@Query("keyword") keyword: String? = null): Response<AssistantContext>

    @GET("api/chatbot/conversations/{id}/messages")
    suspend fun messages(
        @Path("id") id: Int,
        @Query("beforeId") before: Int? = null,
    ): Response<List<AssistantMessage>>

    @POST("api/chatbot/conversations/{id}/messages")
    suspend fun send(@Path("id") id: Int, @Body input: AssistantInput): Response<AssistantTurn>

    @PATCH("api/chatbot/conversations/{id}")
    suspend fun rename(@Path("id") id: Int, @Body input: ConversationInput): Response<Unit>

    @DELETE("api/chatbot/conversations/{id}")
    suspend fun delete(@Path("id") id: Int): Response<Unit>
}
