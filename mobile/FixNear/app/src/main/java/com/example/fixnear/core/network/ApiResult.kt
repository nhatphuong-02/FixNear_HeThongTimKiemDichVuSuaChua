package com.example.fixnear.core.network

import java.io.IOException
import kotlinx.coroutines.CancellationException
import retrofit2.Response

/** Transport errors stay out of Activities. Cancellation always belongs to the caller. */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>

    data class Failure(val message: String, val statusCode: Int? = null) : ApiResult<Nothing>
}

suspend fun <T : Any> apiRequest(request: suspend () -> Response<T>): ApiResult<T> =
    try {
        val response = request()
        val body = response.body()
        when {
            !response.isSuccessful ->
                ApiResult.Failure(
                    when (response.code()) {
                        401 -> "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."
                        405 ->
                            "Máy chủ chưa hỗ trợ chức năng này. Cần chạy backend phiên bản mới. (405)"
                        403 -> "Bạn không có quyền thực hiện thao tác này."
                        in 500..599 -> "Hệ thống đang bận. Bạn thử lại sau nhé."
                        400,
                        409,
                        422 ->
                            validationMessage(response.errorBody()?.string())
                                ?: "Thông tin chưa hợp lệ hoặc đã thay đổi. Vui lòng kiểm tra và thử lại."
                        else -> "Chưa thể tải dữ liệu. Vui lòng thử lại."
                    },
                    response.code(),
                )
            body == null ->
                ApiResult.Failure("Hệ thống trả về dữ liệu không hợp lệ. Vui lòng thử lại.")
            else -> ApiResult.Success(body)
        }
    } catch (error: CancellationException) {
        throw error
    } catch (_: IOException) {
        ApiResult.Failure("Không thể kết nối. Kiểm tra mạng rồi thử lại nhé.")
    } catch (_: Exception) {
        ApiResult.Failure("Chưa thể đọc dữ liệu. Vui lòng thử lại.")
    }

/** Chỉ hiển thị thông báo nghiệp vụ ở 4xx; không đưa chi tiết lỗi máy chủ hoặc HTML vào UI. */
private fun validationMessage(body: String?): String? =
    try {
        val json = com.google.gson.JsonParser.parseString(body ?: "{}").asJsonObject
        val message =
            json
                .get("message")
                ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                ?.asString
        val fields =
            json
                .get("errors")
                ?.takeIf { it.isJsonObject }
                ?.asJsonObject
                ?.entrySet()
                ?.flatMap { entry ->
                    entry.value
                        .takeIf { it.isJsonArray }
                        ?.asJsonArray
                        ?.mapNotNull {
                            it.takeIf { value ->
                                    value.isJsonPrimitive && value.asJsonPrimitive.isString
                                }
                                ?.asString
                        }
                        .orEmpty()
                }
                ?.take(2)
                ?.joinToString("\n")
        (message ?: fields)?.trim()?.takeIf {
            it.isNotEmpty() && it.length <= 500 && !it.contains('<')
        }
    } catch (_: Exception) {
        null
    }
