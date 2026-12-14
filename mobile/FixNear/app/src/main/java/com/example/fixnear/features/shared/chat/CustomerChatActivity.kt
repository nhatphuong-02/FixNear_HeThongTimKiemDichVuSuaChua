package com.example.fixnear.features.shared.chat

import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.data.dto.chat.ChatMessage
import com.example.fixnear.data.dto.chat.ChatSendMessage
import com.example.fixnear.databinding.ActivityCustomerChatBinding
import com.example.fixnear.features.customer.billing.*
import com.example.fixnear.features.customer.catalog.*
import com.example.fixnear.features.customer.chat.*
import com.example.fixnear.features.customer.discovery.*
import com.example.fixnear.features.customer.home.*
import com.example.fixnear.features.customer.notification.*
import com.example.fixnear.features.customer.quote.*
import com.example.fixnear.features.customer.repair.*
import com.example.fixnear.features.customer.review.*
import com.example.fixnear.features.customer.schedule.*
import com.example.fixnear.features.customer.shop.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CustomerChatActivity : AppCompatActivity() {

    private val images by lazy {
        ChatImageController(this, { conversationId }, { screenActive && hasChatAccess })
    }
    private val messageRenderer by lazy { ChatMessageRenderer(b, images::addImage) }
    private lateinit var b: ActivityCustomerChatBinding

    private val messages = mutableListOf<ChatMessage>()

    private var conversationId = -1
    private var page = 0
    private var totalPages = 1

    private var busy = false
    private var sending = false
    private var version = 0
    private var screenActive = false
    private var hasChatAccess = false

    private var pendingRead = false

    private var forceScrollToBottom = false
    private var pendingImageUri: Uri? = null

    private val imagePicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {

                pendingImageUri = uri

                tryUploadPickedImage()
            }
        }

    private var loadJob: Job? = null
    private var pollingJob: Job? = null
    private var detailJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        b = ActivityCustomerChatBinding.inflate(layoutInflater)

        setContentView(b.root)

        conversationId = intent.getIntExtra("CONVERSATION_ID", -1)

        b.btnBack.setOnClickListener { finish() }

        b.btnRefresh.setOnClickListener { refresh() }

        b.btnOlder.setOnClickListener { load(page + 1) }

        b.btnSend.setOnClickListener { send() }
        b.btnAttachImage.isEnabled = false

        b.btnAttachImage.setOnClickListener {
            if (hasChatAccess && screenActive && !sending) {

                imagePicker.launch("image/*")
            }
        }
        b.btnSend.isEnabled = false

        b.scrollMessages.setOnScrollChangeListener { _, _, _, _, _ ->
            if (
                screenActive &&
                    hasChatAccess &&
                    pendingRead &&
                    !busy &&
                    !b.scrollMessages.canScrollVertically(1)
            ) {

                loadLatestMessages()
            }
        }

        if (conversationId <= 0) {

            b.tvState.text = "Hội thoại không hợp lệ."

            b.btnSend.isEnabled = false
            b.btnRefresh.isEnabled = false
            b.btnOlder.visibility = View.GONE

            return
        }
    }

    // =====================================
    // VONG DOI MAN HINH
    // =====================================

    override fun onResume() {

        super.onResume()

        screenActive = true

        hasChatAccess = false

        updateComposer()

        if (conversationId <= 0) return

        loadDetail()

        if (page == 0) {
            refresh()
        } else {
            loadLatestMessages()
        }

        startPolling()
    }

    override fun onPause() {

        screenActive = false
        updateComposer()

        images.cancelPreviews()

        images.dismissViewer()

        pollingJob?.cancel()

        detailJob?.cancel()

        version++

        loadJob?.cancel()

        busy = false

        b.progress.visibility = View.GONE

        super.onPause()
    }

    // =====================================
    // TU DONG TAI TIN NHAN
    // =====================================

    private fun startPolling() {

        pollingJob?.cancel()

        pollingJob =
            lifecycleScope.launch {
                while (isActive) {

                    delay(5000L)

                    if (screenActive && !busy && !sending) {
                        loadLatestMessages()
                    }
                }
            }
    }

    // =====================================
    // THONG TIN HOI THOAI
    // =====================================

    private fun loadDetail() {

        val token = ChatUi.token(this) ?: return

        detailJob?.cancel()

        detailJob =
            lifecycleScope.launch {
                try {

                    val response = RetrofitClient.customerChatApi.detail(token, conversationId)

                    if (response.isSuccessful && response.body() != null) {

                        hasChatAccess = true

                        updateComposer()

                        val info = response.body()

                        val own = SessionManager(this@CustomerChatActivity).getUserId()

                        val others =
                            info
                                ?.members
                                .orEmpty()
                                .filter { it.userId != own }
                                .mapNotNull { it.fullName }

                        b.tvTitle.text =
                            if (others.isEmpty()) {
                                "Hội thoại #$conversationId"
                            } else {
                                others.joinToString(", ")
                            }

                        b.tvSubtitle.text = "Yêu cầu #${info?.repairRequestId ?: "—"}"
                        if (messages.isNotEmpty()) {
                            render(scrollToBottom = false)
                        }

                        tryUploadPickedImage()
                    } else if (response.code() in listOf(401, 403, 404)) {

                        revokeChatAccess()
                    } else {

                        hasChatAccess = false

                        updateComposer()
                    }
                } catch (e: CancellationException) {

                    throw e
                } catch (_: Exception) {

                    // Khong lam mat noi dung chat da tai
                }
            }
    }

    private fun revokeChatAccess() {

        hasChatAccess = false

        pendingRead = false

        pendingImageUri = null

        forceScrollToBottom = false

        version++

        loadJob?.cancel()

        detailJob?.cancel()

        busy = false

        updateComposer()

        images.cancelPreviews()

        images.dismissViewer()

        b.progress.visibility = View.GONE

        b.btnOlder.visibility = View.GONE

        messages.clear()

        page = 0

        totalPages = 1

        b.container.removeAllViews()

        b.tvTitle.text = "Tin nhắn"

        b.tvSubtitle.text = ""

        pollingJob?.cancel()

        b.tvState.text = "Hội thoại không tồn tại hoặc " + "bạn không còn quyền truy cập."
    }

    // =====================================
    // LAM MOI
    // =====================================

    private fun refresh() {

        if (conversationId <= 0 || sending) return
        hasChatAccess = false

        updateComposer()

        version++

        loadJob?.cancel()

        busy = false

        page = 0

        totalPages = 1

        loadDetail()

        load(1)

        if (screenActive) {
            startPolling()
        }
    }

    // =====================================
    // TAI TIN NHAN THEO TRANG
    // =====================================

    private fun load(next: Int) {

        if (busy || next > totalPages) return

        val token =
            ChatUi.token(this)
                ?: run {
                    b.tvState.text = "Hãy đăng nhập lại."

                    return
                }

        busy = true

        val requestVersion = version

        b.progress.visibility = View.VISIBLE

        b.btnOlder.visibility = View.GONE

        loadJob =
            lifecycleScope.launch {
                try {

                    val response =
                        RetrofitClient.customerChatApi.messages(token, conversationId, next, 20)

                    if (requestVersion != version) {
                        return@launch
                    }

                    if (!response.isSuccessful) {
                        if (response.code() in listOf(401, 403, 404)) {

                            revokeChatAccess()

                            return@launch
                        }

                        b.tvState.text = "Không tải được tin nhắn " + "(HTTP ${response.code()})."

                        return@launch
                    }

                    val result = response.body() ?: return@launch

                    page = result.page

                    totalPages = result.totalPages

                    if (next == 1) {
                        messages.clear()
                    }

                    messages.addAll(result.data)

                    removeDuplicateMessages()

                    render(scrollToBottom = next == 1, preserveOlderPosition = next > 1)

                    b.tvState.text =
                        if (result.total == 0) {
                            "Chưa có tin nhắn. Hãy gửi lời chào!"
                        } else {
                            "${result.total} tin nhắn"
                        }

                    if (next == 1 && screenActive) {

                        pendingRead = true

                        markRead(token)
                    }
                } catch (e: CancellationException) {

                    throw e
                } catch (_: Exception) {

                    if (requestVersion == version) {

                        b.tvState.text = "Không thể tải tin nhắn. Vui lòng thử lại."
                    }
                } finally {

                    if (requestVersion == version) {

                        busy = false

                        b.progress.visibility = View.GONE

                        updateOlderButton()
                    }
                }
            }
    }

    // =====================================
    // TAI TIN NHAN MOI NHAT
    // =====================================

    private fun loadLatestMessages() {

        if (busy || sending || !screenActive || conversationId <= 0) return

        if (page == 0) {

            refresh()

            return
        }

        val token = ChatUi.token(this) ?: return

        busy = true

        val requestVersion = version

        loadJob =
            lifecycleScope.launch {
                try {

                    val existingIds = messages.map { it.messageId }.toHashSet()

                    val collected = mutableListOf<ChatMessage>()

                    var nextPage = 1

                    var serverTotal = 0

                    var foundOverlap = false

                    var fetchedAll = false

                    do {

                        val response =
                            RetrofitClient.customerChatApi.messages(
                                token,
                                conversationId,
                                nextPage,
                                20,
                            )

                        if (requestVersion != version) {
                            return@launch
                        }

                        if (!response.isSuccessful) {

                            if (response.code() in listOf(401, 403, 404)) {

                                revokeChatAccess()
                            } else {

                                b.tvState.text = "Không thể đồng bộ tin nhắn."
                            }

                            return@launch
                        }

                        val result = response.body() ?: return@launch

                        serverTotal = result.total

                        totalPages = result.totalPages

                        collected.addAll(result.data)

                        foundOverlap = result.data.any { it.messageId in existingIds }

                        fetchedAll = result.data.isEmpty() || nextPage >= result.totalPages

                        nextPage++
                    } while (!foundOverlap && !fetchedAll && existingIds.isNotEmpty())

                    if (requestVersion != version) {
                        return@launch
                    }

                    val oldMessages = messages.sortedBy { it.messageId }

                    val nearBottom = !b.scrollMessages.canScrollVertically(1)

                    if (fetchedAll) {
                        messages.clear()
                    }

                    messages.addAll(collected)

                    removeDuplicateMessages()

                    val newMessages = messages.sortedBy { it.messageId }

                    val hasNewMessages = newMessages.any { it.messageId !in existingIds }

                    val shouldScroll = nearBottom || forceScrollToBottom

                    forceScrollToBottom = false

                    if (oldMessages != newMessages) {

                        render(scrollToBottom = shouldScroll, preserveOlderPosition = false)
                    }

                    if (hasNewMessages) {
                        pendingRead = true
                    }

                    if (pendingRead && shouldScroll && screenActive) {

                        markRead(token)
                    }
                    if (requestVersion != version) {
                        return@launch
                    }
                    b.tvState.text =
                        if (serverTotal == 0) {

                            "Chưa có tin nhắn."
                        } else {

                            "$serverTotal tin nhắn"
                        }

                    // Tinh lai trang dua tren so tin da tai

                    page =
                        if (messages.isEmpty()) {

                            1
                        } else {

                            (messages.size / 20).coerceAtLeast(1)
                        }
                } catch (e: CancellationException) {

                    throw e
                } catch (_: Exception) {

                    if (requestVersion == version) {

                        b.tvState.text = "Mất kết nối. Đang chờ đồng bộ lại."
                    }
                } finally {

                    if (requestVersion == version) {

                        busy = false

                        updateOlderButton()
                    }
                }
            }
    }

    private fun removeDuplicateMessages() {

        val unique = messages.associateBy { it.messageId }.values.sortedBy { it.messageId }

        messages.clear()

        messages.addAll(unique)
    }

    private fun updateOlderButton() {

        b.btnOlder.visibility =
            if (page > 0 && page < totalPages) {
                View.VISIBLE
            } else {
                View.GONE
            }
    }

    // =====================================
    // DANH DAU DA DOC
    // =====================================

    private suspend fun markRead(token: String) {

        if (!screenActive || !pendingRead) return

        try {

            val response = RetrofitClient.customerChatApi.markRead(token, conversationId)

            if (response.isSuccessful) {

                pendingRead = false
            } else if (response.code() in listOf(401, 403, 404)) {

                revokeChatAccess()
            }
        } catch (e: CancellationException) {

            throw e
        } catch (_: Exception) {

            // Giu pendingRead de thu lai sau
        }
    }

    // =====================================
    // HIEN THI TIN NHAN
    // =====================================
    private fun render(scrollToBottom: Boolean, preserveOlderPosition: Boolean = false) {
        images.cancelPreviews()
        messageRenderer.render(
            messages,
            SessionManager(this).getUserId(),
            scrollToBottom,
            preserveOlderPosition,
        )
    }

    private fun updateComposer() {

        val enabled = screenActive && hasChatAccess && !sending && conversationId > 0

        b.btnSend.isEnabled = enabled

        b.btnAttachImage.isEnabled = enabled

        b.btnAttachImage.alpha = if (enabled) 1f else 0.5f
    }

    // =====================================
    // GUI TIN NHAN
    // =====================================
    private fun tryUploadPickedImage() {

        if (!screenActive || !hasChatAccess || sending) return

        val uri = pendingImageUri ?: return

        pendingImageUri = null

        uploadSelectedImage(uri)
    }

    private fun uploadSelectedImage(uri: Uri) {

        if (sending || !hasChatAccess || conversationId <= 0) return

        val token =
            ChatUi.token(this)
                ?: run {
                    b.tvState.text = "Vui lòng đăng nhập lại."

                    return
                }

        sending = true

        updateComposer()

        b.tvState.text = "Đang chuẩn bị ảnh..."

        lifecycleScope.launch {
            var uploadStarted = false

            var shouldRefresh = false

            try {

                // DOC VA KIEM TRA ANH

                val file = ChatImageSupport.prepareUpload(this@CustomerChatActivity, uri)

                if (!screenActive || !hasChatAccess) {

                    b.tvState.text = "Chưa gửi ảnh. Vui lòng chọn lại."

                    return@launch
                }

                // GUI ANH LEN BACKEND

                b.tvState.text = "Đang gửi ảnh..."

                uploadStarted = true

                val response =
                    RetrofitClient.customerChatApi.uploadImage(token, conversationId, file)

                if (response.isSuccessful) {

                    b.tvState.text = "Đã gửi ảnh thành công."

                    forceScrollToBottom = true

                    pendingRead = true

                    shouldRefresh = true
                } else if (response.code() in listOf(401, 403, 404)) {

                    revokeChatAccess()
                } else {

                    b.tvState.text =
                        when (response.code()) {
                            400 -> "Ảnh không hợp lệ."

                            413 -> "Ảnh vượt dung lượng cho phép."

                            415 -> "Định dạng ảnh không được hỗ trợ."

                            else -> "Gửi ảnh thất bại " + "(HTTP ${response.code()})."
                        }
                }
            } catch (e: CancellationException) {

                throw e
            } catch (e: IllegalArgumentException) {

                b.tvState.text = e.message ?: "Ảnh không hợp lệ."
            } catch (_: Exception) {

                b.tvState.text =
                    if (uploadStarted) {

                        shouldRefresh = true

                        "Chưa xác nhận được kết quả gửi. " +
                            "Hãy kiểm tra hội thoại trước khi gửi lại."
                    } else {

                        "Không thể đọc ảnh đã chọn."
                    }
            } finally {

                sending = false

                updateComposer()

                if (
                    shouldRefresh && screenActive && hasChatAccess && !isFinishing && !isDestroyed
                ) {

                    loadLatestMessages()
                }
            }
        }
    }

    private fun send() {

        if (sending || !hasChatAccess || conversationId <= 0) return

        val content = b.edtMessage.text?.toString()?.trim().orEmpty()

        if (content.isBlank()) {

            b.edtMessage.error = "Nhập nội dung tin nhắn."

            return
        }

        val token =
            ChatUi.token(this)
                ?: run {
                    b.tvState.text = "Hãy đăng nhập lại."

                    return
                }

        sending = true

        updateComposer()

        lifecycleScope.launch {
            try {

                val response =
                    RetrofitClient.customerChatApi.send(
                        token,
                        conversationId,
                        ChatSendMessage(content),
                    )

                if (response.isSuccessful) {

                    if (b.edtMessage.text.toString().trim() == content) {
                        b.edtMessage.setText("")
                    }

                    forceScrollToBottom = true

                    pendingRead = true
                } else {

                    if (response.code() in listOf(401, 403, 404)) {

                        revokeChatAccess()
                    } else {

                        b.tvState.text = "Gửi không thành công " + "(HTTP ${response.code()})."
                    }
                }
            } catch (e: CancellationException) {

                throw e
            } catch (_: Exception) {

                b.tvState.text = "Không thể xác nhận kết quả gửi tin nhắn."
            } finally {

                sending = false

                updateComposer()

                if (screenActive && hasChatAccess && !isFinishing && !isDestroyed) {

                    loadLatestMessages()
                }
            }
        }
    }

    override fun onDestroy() {

        pollingJob?.cancel()

        loadJob?.cancel()

        detailJob?.cancel()
        images.cancelPreviews()

        images.dismissViewer()

        pendingImageUri = null
        super.onDestroy()
    }
}
