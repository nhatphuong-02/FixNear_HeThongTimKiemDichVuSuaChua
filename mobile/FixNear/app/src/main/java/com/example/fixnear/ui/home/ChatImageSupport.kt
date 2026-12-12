package com.example.fixnear.ui.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.fixnear.data.remote.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MultipartBody
import okhttp3.MediaType
import okhttp3.RequestBody
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

internal object ChatImageSupport {

    private const val MAX_BYTES = 5 * 1024 * 1024

    // DOC ANH VA KIEM TRA DUNG LUONG

    private fun readLimited(
        input: InputStream
    ): ByteArray {

        val output = ByteArrayOutputStream()

        val buffer = ByteArray(8192)

        var total = 0

        while (true) {

            val count = input.read(buffer)

            if (count == -1) break

            total += count

            require(total <= MAX_BYTES) {
                "Ảnh không được vượt quá 5 MB."
            }

            output.write(buffer, 0, count)
        }

        require(total > 0) {
            "Ảnh không có dữ liệu."
        }

        return output.toByteArray()
    }

    // KIEM TRA DINH DANG THAT CUA ANH

    private fun detectMime(
        bytes: ByteArray
    ): String {

        val jpeg = bytes.size >= 3 &&
                bytes[0].toInt() and 0xFF == 0xFF &&
                bytes[1].toInt() and 0xFF == 0xD8 &&
                bytes[2].toInt() and 0xFF == 0xFF

        val pngSignature = byteArrayOf(
            0x89.toByte(),
            0x50,
            0x4E,
            0x47,
            0x0D,
            0x0A,
            0x1A,
            0x0A
        )

        val png = bytes.size >= 8 &&
                bytes.copyOfRange(0, 8)
                    .contentEquals(pngSignature)

        return when {

            jpeg -> "image/jpeg"

            png -> "image/png"

            else -> throw IllegalArgumentException(
                "Chỉ hỗ trợ ảnh JPEG hoặc PNG."
            )
        }
    }

    // CHUAN BI ANH GUI LEN BACKEND

    suspend fun prepareUpload(
        context: Context,
        uri: Uri
    ): MultipartBody.Part =
        withContext(Dispatchers.IO) {

            val bytes = context.contentResolver
                .openInputStream(uri)
                ?.use { readLimited(it) }
                ?: throw IOException(
                    "Không thể đọc ảnh đã chọn."
                )

            val mime = detectMime(bytes)

            val fileName =
                if (mime == "image/png") {
                    "image.png"
                } else {
                    "image.jpg"
                }

            val body = RequestBody.create(
                MediaType.parse(mime),
                bytes
            )
            MultipartBody.Part.createFormData(
                "file",
                fileName,
                body
            )
        }

    // TAI ANH QUA API CO XAC THUC

    suspend fun download(
        token: String,
        conversationId: Int,
        attachmentId: Int,
        maxSize: Int = 512
    ): Bitmap =
        withContext(Dispatchers.IO) {

            val response =
                RetrofitClient.customerChatApi
                    .downloadImage(
                        token,
                        conversationId,
                        attachmentId
                    )

            if (!response.isSuccessful) {

                response.errorBody()?.close()

                throw IOException(
                    "Không tải được ảnh " +
                            "(HTTP ${response.code()})."
                )
            }

            val bytes = response.body()
                ?.use { body ->

                    body.byteStream().use {
                        readLimited(it)
                    }
                }
                ?: throw IOException(
                    "Ảnh không có dữ liệu."
                )

            detectMime(bytes)

            val bounds =
                BitmapFactory.Options().apply {

                    inJustDecodeBounds = true
                }

            BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                bounds
            )

            require(
                bounds.outWidth > 0 &&
                        bounds.outHeight > 0
            ) {
                "Ảnh không hợp lệ."
            }

            var sampleSize = 1

            while (
                bounds.outWidth / sampleSize > maxSize ||
                bounds.outHeight / sampleSize > maxSize
            ) {
                sampleSize *= 2
            }

            val options =
                BitmapFactory.Options().apply {

                    inSampleSize = sampleSize
                }

            BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                options
            ) ?: throw IOException(
                "Không thể hiển thị ảnh."
            )
        }
}