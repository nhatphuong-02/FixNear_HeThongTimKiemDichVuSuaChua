package com.example.fixnear.core.network

import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(private val tokenProvider: () -> String?) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {

        // Lấy JWT Token của phiên đăng nhập hiện tại
        val token =
            tokenProvider()?.trim()?.removePrefixIgnoreCase("Bearer ")?.trim()?.takeUnless {
                it.equals("Bearer", ignoreCase = true)
            }

        val requestBuilder = chain.request().newBuilder()

        // Tự động gắn JWT vào Header nếu đã đăng nhập
        if (!token.isNullOrBlank() && chain.request().header("Authorization").isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }

        return chain.proceed(requestBuilder.build())
    }
}

private fun String.removePrefixIgnoreCase(prefix: String): String =
    if (startsWith(prefix, ignoreCase = true)) substring(prefix.length) else this
