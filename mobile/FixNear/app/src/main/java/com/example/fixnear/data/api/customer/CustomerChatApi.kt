package com.example.fixnear.data.api.customer

import com.example.fixnear.data.api.auth.*
import com.example.fixnear.data.api.manager.*
import com.example.fixnear.data.api.shared.*
import com.example.fixnear.data.api.technician.*
import com.example.fixnear.data.dto.chat.ChatConversation
import com.example.fixnear.data.dto.chat.ChatConversationCreate
import com.example.fixnear.data.dto.chat.ChatConversationCreated
import com.example.fixnear.data.dto.chat.ChatConversationDetail
import com.example.fixnear.data.dto.chat.ChatMessage
import com.example.fixnear.data.dto.chat.ChatPage
import com.example.fixnear.data.dto.chat.ChatSendMessage
import com.example.fixnear.data.dto.chat.ChatUnreadCount
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface CustomerChatApi {
    @GET("api/conversations")
    suspend fun list(
        @Header("Authorization") token: String,
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int = 10,
    ): Response<ChatPage<ChatConversation>>

    @POST("api/conversations")
    suspend fun create(
        @Header("Authorization") token: String,
        @Body request: ChatConversationCreate,
    ): Response<ChatConversationCreated>

    @GET("api/conversations/{id}")
    suspend fun detail(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
    ): Response<ChatConversationDetail>

    @GET("api/conversations/{id}/messages")
    suspend fun messages(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int = 20,
    ): Response<ChatPage<ChatMessage>>

    @POST("api/conversations/{id}/messages")
    suspend fun send(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body body: ChatSendMessage,
    ): Response<com.google.gson.JsonObject>

    @PATCH("api/conversations/{id}/read")
    suspend fun markRead(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
    ): Response<com.google.gson.JsonObject>

    @GET("api/conversations/unread-count")
    suspend fun unreadCount(@Header("Authorization") token: String): Response<ChatUnreadCount>

    @Multipart
    @POST("api/conversations/{id}/attachments")
    suspend fun uploadImage(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Part file: MultipartBody.Part,
    ): Response<com.google.gson.JsonObject>

    @Streaming
    @GET("api/conversations/{id}/attachments/{attachmentId}")
    suspend fun downloadImage(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Path("attachmentId") attachmentId: Int,
    ): Response<ResponseBody>
}
