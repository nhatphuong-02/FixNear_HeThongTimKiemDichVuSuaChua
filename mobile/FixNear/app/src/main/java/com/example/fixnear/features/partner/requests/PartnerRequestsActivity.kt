package com.example.fixnear.features.partner.requests

import android.net.Uri
import android.os.Bundle
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.network.apiRequest
import com.example.fixnear.core.session.SessionManager
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody

/** Hồ sơ sở hữu: người tạo và người nhận có công việc riêng, backend kiểm tra quyền cuối cùng. */
class PartnerRequestsActivity : AppCompatActivity() {
    private lateinit var column: LinearLayout
    private lateinit var back: ImageButton
    private var page = 1
    private var requestId = 0
    private var documentType = "other"
    private var documentId = 0
    private var busy = false
    private val picker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) upload(uri)
        }
    private val destination =
        registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/octet-stream")
        ) { uri ->
            if (uri != null) download(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        column =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(24), dp(20), dp(24))
            }
        val root =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                fitsSystemWindows = true
            }
        val header =
            LinearLayout(this).apply {
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(dp(8), 0, dp(16), 0)
            }
        header.addView(
            ImageButton(this).apply {
                back = this
                setImageResource(com.example.fixnear.R.drawable.fn_ic_back)
                background = null
                contentDescription = "Quay lại"
                setPadding(dp(12), dp(12), dp(12), dp(12))
                setOnClickListener {
                    if (requestId > 0) {
                        requestId = 0
                        load()
                    } else finish()
                }
            },
            LinearLayout.LayoutParams(dp(48), dp(48)),
        )
        header.addView(
            TextView(this).apply {
                text = "Hồ sơ & yêu cầu"
                textSize = 19f
                setTextColor(0xFFD8975B.toInt())
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                gravity = android.view.Gravity.CENTER
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        root.addView(header, LinearLayout.LayoutParams(-1, dp(56)))
        root.addView(
            ScrollView(this).apply {
                isFillViewport = true
                addView(column)
            },
            LinearLayout.LayoutParams(-1, 0, 1f),
        )
        com.example.fixnear.core.ui.ActorNavigation.attach(this, root)
        setContentView(root)
        val initialRequest = intent.getIntExtra("REQUEST_ID", -1)
        if (initialRequest > 0) detail(initialRequest) else load()
    }

    private fun load() {
        if (busy) return
        requestId = 0
        back.visibility = android.view.View.INVISIBLE
        run({ RetrofitClient.partnerApi.requests(page) }) success@{ body ->
            column.removeAllViews()

            text("Theo dõi xét duyệt, bổ sung tài liệu và xử lý chuyển nhượng.")
            val items = body.getAsJsonArray("items")
            if (items == null || items.size() == 0) text("Chưa có yêu cầu ở trang này.")
            items?.forEach {
                val row = it.asJsonObject
                val id = row.int("partnerRequestId")
                val state = row.int("state")
                val item =
                    panel(
                        kindLabel(row.int("kind")),
                        stateLabel(state) + " · " + row.string("createdAt").take(10),
                    )
                button("Xem hồ sơ", item) { detail(id) }
            }
            if (page > 1)
                button("Trang trước") {
                    page--
                    load()
                }
            if (page * 30 < body.int("total"))
                button("Trang tiếp") {
                    page++
                    load()
                }
        }
    }

    private fun detail(id: Int) {
        requestId = id
        back.visibility = android.view.View.VISIBLE
        run({ RetrofitClient.partnerApi.requestDetail(id) }) success@{ body ->
            val request = body.getAsJsonObject("request") ?: return@success
            val state = request.int("state")
            val own = request.int("submittedByUserId") == SessionManager(this).getUserId()
            val recipient = request.int("recipientUserId") == SessionManager(this).getUserId()
            column.removeAllViews()

            panel(
                kindLabel(request.int("kind")),
                stateLabel(state) +
                    "\n" +
                    if (state == 1) "Bổ sung tài liệu rồi gửi hồ sơ để xét duyệt."
                    else "Theo dõi tiến độ và phản hồi xét duyệt tại đây.",
            )
            val reason = request.string("reason")
            if (reason.isNotBlank()) panel("Lý do yêu cầu", reason)
            val review = request.string("reviewNote")
            if (review.isNotBlank()) panel("Phản hồi xét duyệt", review)
            text("Tài liệu minh chứng", 20f)
            val documents = body.getAsJsonArray("documents")
            if (documents == null || documents.size() == 0)
                panel(
                    "Chuẩn bị tài liệu",
                    "Tải ảnh hoặc PDF rõ nét để hồ sơ được xét duyệt thuận tiện.",
                )
            documents?.forEach {
                val doc = it.asJsonObject
                button("Tải ${doc.string("fileName")}") {
                    documentId = doc.int("partnerDocumentId")
                    destination.launch(doc.string("fileName").ifBlank { "tai-lieu" })
                }
            }
            if ((own || recipient) && state in listOf(1, 2, 4)) {
                button("Bổ sung tài liệu") {
                    val choices = requestDocuments(request.int("kind"))
                    val labels = choices.map { it.label }.toTypedArray()
                    com.example.fixnear.core.ui.CreamDialogs.builder(this)
                        .setTitle("Loại tài liệu")
                        .setItems(labels) { _, selected ->
                            documentType = choices[selected].type
                            picker.launch(arrayOf("application/pdf", "image/jpeg", "image/png"))
                        }
                        .show()
                }
            }
            if (own && state in listOf(1, 4))
                button("Gửi hồ sơ xét duyệt") { action("submit", "Gửi hồ sơ để xét duyệt?") }
            if (!own && state == 2) {
                button("Chấp nhận chuyển nhượng") {
                    action("accept", "Bạn đồng ý tiếp nhận cửa hàng?")
                }
                button("Từ chối chuyển nhượng") {
                    action("decline", "Bạn muốn từ chối chuyển nhượng?")
                }
            }
            if (own && state in 1..4)
                button("Hủy yêu cầu") { action("cancel", "Bạn muốn hủy yêu cầu này?") }
        }
    }

    private fun action(action: String, message: String) {
        com.example.fixnear.core.ui.CreamDialogs.builder(this)
            .setTitle("Xác nhận")
            .setMessage(message)
            .setNegativeButton("Quay lại", null)
            .setPositiveButton("Xác nhận") { _, _ ->
                run({ RetrofitClient.partnerApi.requestAction(requestId, action) }) {
                    detail(requestId)
                }
            }
            .show()
    }

    private fun upload(uri: Uri) {
        if (busy) return
        busy = true
        lifecycleScope.launch {
            try {
                val bytes =
                    withContext(Dispatchers.IO) {
                        contentResolver.openInputStream(uri)!!.use { stream ->
                            val output = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            while (true) {
                                val read = stream.read(buffer)
                                if (read < 0) break
                                require(output.size() + read <= 5 * 1024 * 1024) {
                                    "Tệp không được vượt quá 5 MB."
                                }
                                output.write(buffer, 0, read)
                            }
                            require(output.size() > 0) { "Tệp không có dữ liệu." }
                            output.toByteArray()
                        }
                    }
                val mime = contentResolver.getType(uri) ?: "application/octet-stream"
                val extension =
                    when (mime) {
                        "application/pdf" -> "pdf"
                        "image/png" -> "png"
                        else -> "jpg"
                    }
                val part =
                    MultipartBody.Part.createFormData(
                        "file",
                        "minh-chung.$extension",
                        RequestBody.create(MediaType.parse(mime), bytes),
                    )
                when (
                    val result = apiRequest {
                        RetrofitClient.partnerApi.uploadDocument(
                            requestId,
                            RequestBody.create(MediaType.parse("text/plain"), documentType),
                            part,
                        )
                    }
                ) {
                    is ApiResult.Failure -> toast(result.message)
                    is ApiResult.Success -> toast("Đã bổ sung tài liệu")
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                toast(error.message ?: "Không đọc được tệp.")
            } finally {
                busy = false
                detail(requestId)
            }
        }
    }

    private fun download(uri: Uri) {
        lifecycleScope.launch {
            when (val result = apiRequest { RetrofitClient.partnerApi.document(documentId) }) {
                is ApiResult.Failure -> toast(result.message)
                is ApiResult.Success -> {
                    try {
                        withContext(Dispatchers.IO) {
                            result.data.use { body ->
                                contentResolver.openOutputStream(uri)!!.use {
                                    body.byteStream().copyTo(it)
                                }
                            }
                        }
                        toast("Đã lưu tài liệu vào vị trí bạn chọn")
                    } catch (_: java.io.IOException) {
                        toast("Không lưu được tài liệu.")
                    }
                }
            }
        }
    }

    private fun run(
        call: suspend () -> retrofit2.Response<JsonObject>,
        success: (JsonObject) -> Unit,
    ) {
        if (busy) return
        busy = true
        lifecycleScope.launch {
            var data: JsonObject? = null
            try {
                when (val result = apiRequest(call)) {
                    is ApiResult.Success -> data = result.data
                    is ApiResult.Failure -> {
                        toast(result.message)
                        if (column.childCount == 0) {

                            text(result.message)
                            button("Thử lại") { load() }
                        }
                    }
                }
            } finally {
                busy = false
            }
            data?.let(success)
        }
    }

    private fun panel(title: String, body: String): LinearLayout {
        val card =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(18), dp(20), dp(18))
                background =
                    android.graphics.drawable.GradientDrawable().apply {
                        setColor(0xFFFFF8F1.toInt())
                        cornerRadius = dp(22).toFloat()
                    }
            }
        card.addView(
            TextView(this).apply {
                text = title
                textSize = 18f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(0xFF66442F.toInt())
            }
        )
        card.addView(
            TextView(this).apply {
                text = body
                textSize = 14f
                setTextColor(0xFF513E32.toInt())
                setPadding(0, dp(10), 0, dp(8))
                setLineSpacing(dp(3).toFloat(), 1f)
            }
        )
        column.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
        return card
    }

    private fun kindLabel(kind: Int) =
        mapOf(
            1 to "Xác minh cửa hàng",
            2 to "Xác minh kỹ thuật viên",
            3 to "Chuyển nhượng cửa hàng",
            4 to "Đóng cửa hàng",
            5 to "Cập nhật chuyên môn",
        )[kind] ?: "Hồ sơ xét duyệt"

    private fun text(value: String, size: Float = 15f) {
        column.addView(
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(0xFFFFF4EA.toInt())
                setPadding(0, dp(12), 0, dp(12))
            }
        )
    }

    private fun button(value: String, parent: LinearLayout = column, action: () -> Unit) {
        parent.addView(
            com.google.android.material.button.MaterialButton(this).apply {
                text = value
                isAllCaps = false
                minHeight = dp(52)
                if (
                    !value.startsWith("Gửi") &&
                        !value.startsWith("Chấp nhận") &&
                        !value.startsWith("Bổ sung")
                ) {
                    backgroundTintList =
                        android.content.res.ColorStateList.valueOf(0xFF251A14.toInt())
                    setTextColor(0xFFD8975B.toInt())
                    strokeColor = android.content.res.ColorStateList.valueOf(0xFF66442F.toInt())
                    strokeWidth = dp(1)
                }
                setOnClickListener { action() }
            }
        )
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun JsonObject.int(key: String) = get(key)?.takeUnless { it.isJsonNull }?.asInt ?: -1

    private fun JsonObject.string(key: String) =
        get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty()

    private fun stateLabel(value: Int) =
        mapOf(
            1 to "Bản nháp",
            2 to "Chờ người nhận",
            3 to "Chờ xét duyệt",
            4 to "Cần bổ sung",
            5 to "Hoàn tất",
            6 to "Từ chối",
            7 to "Đã hủy",
        )[value] ?: "Đang xử lý"
}
