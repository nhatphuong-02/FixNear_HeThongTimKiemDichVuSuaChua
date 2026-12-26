package com.example.fixnear.core.network

import android.content.Context
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.data.api.auth.*
import com.example.fixnear.data.api.customer.*
import com.example.fixnear.data.api.manager.*
import com.example.fixnear.data.api.shared.*
import com.example.fixnear.data.api.technician.*
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitClient {
    val shopTechnicianApi: ShopTechnicianApi by lazy { authed(ShopTechnicianApi::class.java) }
    val pushApi: PushApi by lazy { authed(PushApi::class.java) }
    val quoteReadApi: QuoteReadApi by lazy { authed(QuoteReadApi::class.java) }
    val shopCatalogApi: ShopCatalogApi by lazy { authed(ShopCatalogApi::class.java) }
    val billingApi: BillingApi by lazy { authed(BillingApi::class.java) }
    val operationsApi: OperationsApi by lazy { authed(OperationsApi::class.java) }
    val profileApi: ProfileApi by lazy { authed(ProfileApi::class.java) }
    val assistantApi: AssistantApi by lazy { authed(AssistantApi::class.java) }
    val warrantyApi: WarrantyApi by lazy { authed(WarrantyApi::class.java) }
    val partnerApi: com.example.fixnear.data.api.partner.PartnerApi by lazy {
        authed(com.example.fixnear.data.api.partner.PartnerApi::class.java)
    }

    private lateinit var session: SessionManager

    // ==================================================
    // KHỞI TẠO
    // ==================================================

    // Khởi tạo SessionManager từ Application
    fun init(context: Context) {
        session = SessionManager(context.applicationContext)
    }

    // ==================================================
    // HTTP CLIENT
    // ==================================================

    // Client dành cho API không yêu cầu xác thực
    private val publicClient: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(ApiConfig.BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    // HTTP Client tự động gắn JWT Token
    private val authHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .authenticator(SessionAuthenticator { if (::session.isInitialized) session else null })
            .addInterceptor(
                AuthInterceptor {
                    if (::session.isInitialized) {
                        session.getToken()
                    } else {
                        null
                    }
                }
            )
            .build()
    }

    // Client dành cho API yêu cầu xác thực
    private val authenticatedClient: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(ApiConfig.BASE_URL)
            .client(authHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    // Khởi tạo API công khai
    private fun <T> publicApi(clazz: Class<T>): T {
        return publicClient.create(clazz)
    }

    // Khởi tạo API yêu cầu xác thực
    private fun <T> authed(clazz: Class<T>): T {
        return authenticatedClient.create(clazz)
    }

    // ==================================================
    // AUTHENTICATION
    // ==================================================

    val authApi: AuthApi by lazy { publicApi(AuthApi::class.java) }

    // ==================================================
    // LOCATION
    // ==================================================

    val locationApi: LocationApi by lazy { publicApi(LocationApi::class.java) }

    // ==================================================
    // CUSTOMER
    // ==================================================

    val customerApi: CustomerApi by lazy { authed(CustomerApi::class.java) }

    val customerCatalogApi: CustomerCatalogApi by lazy { publicApi(CustomerCatalogApi::class.java) }

    val customerDiscoveryApi: CustomerDiscoveryApi by lazy {
        publicApi(CustomerDiscoveryApi::class.java)
    }

    val customerAddressApi: CustomerAddressApi by lazy { authed(CustomerAddressApi::class.java) }

    val customerRepairQueryApi: CustomerRepairQueryApi by lazy {
        authed(CustomerRepairQueryApi::class.java)
    }

    val customerRepairApi: CustomerRepairApi by lazy { authed(CustomerRepairApi::class.java) }

    val customerQuotesApi: CustomerQuotesApi by lazy { authed(CustomerQuotesApi::class.java) }

    val customerNotificationsApi: CustomerNotificationsApi by lazy {
        authed(CustomerNotificationsApi::class.java)
    }

    val customerChatApi: CustomerChatApi by lazy { authed(CustomerChatApi::class.java) }

    val customerBillingReviewApi: CustomerBillingReviewApi by lazy {
        authed(CustomerBillingReviewApi::class.java)
    }

    // ==================================================
    // SHOP
    // ==================================================

    val shopApi: ShopApi by lazy { authed(ShopApi::class.java) }

    val shopPublicApi: ShopPublicApi by lazy { publicApi(ShopPublicApi::class.java) }

    // ==================================================
    // MANAGER
    // ==================================================

    val managerServiceApi: ManagerServiceApi by lazy { authed(ManagerServiceApi::class.java) }

    val managerRepairApi: ManagerRepairApi by lazy { authed(ManagerRepairApi::class.java) }

    // ==================================================
    // TECHNICIAN
    // ==================================================

    val technicianApi: TechnicianApi by lazy { authed(TechnicianApi::class.java) }

    // ==================================================
    // ACCOUNT SECURITY
    // ==================================================

    val accountSecurityApi: AccountSecurityApi by lazy { authed(AccountSecurityApi::class.java) }
}
