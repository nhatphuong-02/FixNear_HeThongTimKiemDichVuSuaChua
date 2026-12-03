package com.example.fixnear.data.remote.technican

import com.example.fixnear.data.model.ApiResponse
import com.example.fixnear.data.model.technician.ActionResponse
import com.example.fixnear.data.model.technician.CompleteRequest
import com.example.fixnear.data.model.technician.CreateQuoteRequest
import com.example.fixnear.data.model.technician.PagedResponse
import com.example.fixnear.data.model.technician.PartUsageRequest
import com.example.fixnear.data.model.technician.QuoteResponse
import com.example.fixnear.data.model.technician.RejectRequest
import com.example.fixnear.data.model.technician.ShopRepairItem
import com.example.fixnear.data.model.technician.ShopRepairPart
import com.example.fixnear.data.model.technician.ShopServiceItem
import com.example.fixnear.data.model.technician.SurveyRequest
import com.example.fixnear.data.model.technician.TechnicianAssignment
import com.example.fixnear.data.model.technician.TechnicianReviewPage
import com.example.fixnear.data.model.technician.TechnicianReviewProfile
import com.example.fixnear.data.model.technician.TechnicianSchedule
import com.example.fixnear.ui.assignment.TechnicianInvitationActionResponse
import com.example.fixnear.ui.assignment.TechnicianInvitationResponse
import com.example.fixnear.ui.assignment.TechnicianInvoiceResponse
import com.example.fixnear.ui.assignment.TechnicianMarkAllReadResponse
import com.example.fixnear.ui.assignment.TechnicianMarkReadResponse
import com.example.fixnear.ui.assignment.TechnicianNotificationResponse
import com.example.fixnear.ui.assignment.TechnicianPaymentResponse
import com.example.fixnear.ui.assignment.TechnicianServiceCatalogResponse
import com.example.fixnear.ui.assignment.TechnicianShopSummary
import com.example.fixnear.ui.assignment.TechnicianUnreadCountResponse
import com.example.fixnear.ui.assignment.UpdateTechnicianPersonalInfoRequest
import com.example.fixnear.ui.assignment.UpdateTechnicianPersonalInfoResponse
import com.example.fixnear.ui.assignment.UpdateTechnicianProfileRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface TechnicianApi {
    // Cap nhat thong tin ca nhan
    @PUT("api/technician/me/personal-info")
    suspend fun updatePersonalInfo(
        @Body request: UpdateTechnicianPersonalInfoRequest
    ): Response<UpdateTechnicianPersonalInfoResponse>
    // Cap nhat ho so chuyen mon
    @PUT("api/technician/me/profile")
    suspend fun updateProfessionalProfile(
        @Body request: UpdateTechnicianProfileRequest
    ): Response<UpdateTechnicianPersonalInfoResponse>
    // UI08 - Lay ho so de xac dinh technicianId
    @GET("api/technician/me/profile")
    suspend fun getMyReviewProfile():
            Response<ApiResponse<TechnicianReviewProfile>>
    // Lay danh muc dich vu de chon chuyen mon
    @GET("api/services/search")
    suspend fun getProfessionalServices(

        @Query("keyword")
        keyword: String? = null,

        @Query("categoryId")
        categoryId: Int? = null,

        @Query("page")
        page: Int = 1,

        @Query("pageSize")
        pageSize: Int = 50

    ): Response<TechnicianServiceCatalogResponse>
    // Lay danh sach loi moi hop tac
    @GET("api/technician/me/invitations")
    suspend fun getMyInvitations(

        @Query("page")
        page: Int = 1,

        @Query("pageSize")
        pageSize: Int = 20

    ): Response<TechnicianInvitationResponse>


    // Chap nhan loi moi hop tac
    @POST("api/technician/me/invitations/{invitationId}/accept")
    suspend fun acceptInvitation(

        @Path("invitationId")
        invitationId: Int

    ): Response<TechnicianInvitationActionResponse>


    // Tu choi loi moi hop tac
    @POST("api/technician/me/invitations/{invitationId}/reject")
    suspend fun rejectInvitation(

        @Path("invitationId")
        invitationId: Int

    ): Response<TechnicianInvitationActionResponse>
    // UI08 - Lay danh gia cua Technician
    @GET("api/technicians/{technicianId}/reviews")
    suspend fun getTechnicianReviews(
        @Path("technicianId") technicianId: Int,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 10
    ): Response<ApiResponse<TechnicianReviewPage>>
    // Lay danh sach cua hang cua ky thuat vien
    @GET("api/technician/me/shops")
    suspend fun getMyShops():
            Response<ApiResponse<List<TechnicianShopSummary>>>
    @GET("api/technician/repairs/{repairRequestId}/invoice")
    suspend fun getInvoice(
        @Path("repairRequestId") repairRequestId: Int
    ): Response<TechnicianInvoiceResponse>
    // UI07 - Xem thong tin thanh toan
    @GET("api/technician/repairs/{repairRequestId}/payment")
    suspend fun getPayment(
        @Path("repairRequestId") repairRequestId: Int
    ): Response<TechnicianPaymentResponse>
    @GET("api/technician/assignments")
    suspend fun getAssignments(): Response<ApiResponse<List<TechnicianAssignment>>>
// =====================================
// THONG BAO - NOTIFICATIONS
// =====================================

    // Lay danh sach thong bao
    @GET("api/notifications/me")
    suspend fun getNotifications(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
        @Query("isRead") isRead: Boolean? = null
    ): Response<TechnicianNotificationResponse>

    // Dem thong bao chua doc
    @GET("api/notifications/me/unread-count")
    suspend fun getUnreadCount():
            Response<TechnicianUnreadCountResponse>

    // Danh dau mot thong bao da doc
    @PATCH("api/notifications/me/{id}/read")
    suspend fun markNotificationAsRead(
        @Path("id") userNotificationId: Int
    ): Response<TechnicianMarkReadResponse>

    // Danh dau tat ca thong bao da doc
    @PATCH("api/notifications/me/read-all")
    suspend fun markAllNotificationsAsRead():
            Response<TechnicianMarkAllReadResponse>
    @GET("api/technician/assignments/{id}")
    suspend fun getAssignment(
        @Path("id") id: Int
    ): Response<ApiResponse<TechnicianAssignment>>

    @PATCH("api/technician/assignments/{id}/accept")
    suspend fun accept(
        @Path("id") id: Int
    ): Response<ActionResponse>

    @PATCH("api/technician/assignments/{id}/reject")
    suspend fun reject(
        @Path("id") id: Int,
        @Body body: RejectRequest
    ): Response<ActionResponse>

    @POST("api/technician/repairs/{rid}/start-survey")
    suspend fun startSurvey(
        @Path("rid") rid: Int
    ): Response<ActionResponse>

    @POST("api/technician/repairs/{rid}/survey")
    suspend fun submitSurvey(
        @Path("rid") rid: Int,
        @Body body: SurveyRequest
    ): Response<ActionResponse>

    @POST("api/technician/repairs/{rid}/start-repair")
    suspend fun startRepair(
        @Path("rid") rid: Int
    ): Response<ActionResponse>

    @POST("api/technician/repairs/{rid}/parts")
    suspend fun recordPart(
        @Path("rid") rid: Int,
        @Body body: PartUsageRequest
    ): Response<ActionResponse>

    @POST("api/technician/repairs/{rid}/complete")
    suspend fun complete(
        @Path("rid") rid: Int,
        @Body body: CompleteRequest
    ): Response<ActionResponse>

    @GET("api/technician/me/schedules")
    suspend fun getSchedules(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): Response<ApiResponse<List<TechnicianSchedule>>>

    @GET("api/shops/{shopId}/repair-items")
    suspend fun getRepairItems(
        @Path("shopId") shopId: Int,
        @Query("keyword") keyword: String? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): Response<PagedResponse<ShopRepairItem>>

    @GET("api/shops/{shopId}/repair-parts")
    suspend fun getRepairParts(
        @Path("shopId") shopId: Int,
        @Query("keyword") keyword: String? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): Response<PagedResponse<ShopRepairPart>>

    @GET("api/shops/{shopId}/public-services")
    suspend fun getShopServices(
        @Path("shopId") shopId: Int,
        @Query("keyword") keyword: String? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): Response<PagedResponse<ShopServiceItem>>

    @POST("api/quotes")
    suspend fun createQuote(
        @Body body: CreateQuoteRequest
    ): Response<ActionResponse>

    @GET("api/quotes/{id}")
    suspend fun getQuote(
        @Path("id") id: Int
    ): Response<ApiResponse<QuoteResponse>>
}