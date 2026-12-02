package com.example.fixnear.ui.home

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.data.local.SessionManager
import com.example.fixnear.data.model.customer.ChatMessage
import com.example.fixnear.data.model.customer.ChatSendMessage
import com.example.fixnear.data.remote.RetrofitClient
import com.example.fixnear.databinding.ActivityCustomerChatBinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CustomerChatActivity : AppCompatActivity() {

    private lateinit var b: ActivityCustomerChatBinding

    private val messages = mutableListOf<ChatMessage>()

    private var conversationId = -1
    private var page = 0
    private var totalPages = 1

    private var busy = false
    private var sending = false
    private var version = 0
    private var screenActive = false

    private var loadJob: Job? = null
    private var pollingJob: Job? = null
    private var detailJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        b = ActivityCustomerChatBinding.inflate(layoutInflater)

        setContentView(b.root)

        conversationId = intent.getIntExtra(
            "CONVERSATION_ID",
            -1
        )

        b.btnBack.setOnClickListener {
            finish()
        }

        b.btnRefresh.setOnClickListener {
            refresh()
        }

        b.btnOlder.setOnClickListener {
            load(page + 1)
        }

        b.btnSend.setOnClickListener {
            send()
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

        pollingJob = lifecycleScope.launch {

            while (isActive) {

                delay(5000L)

                if (screenActive &&
                    !busy &&
                    !sending
                ) {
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

        detailJob = lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.customerChatApi.detail(
                        token,
                        conversationId
                    )

                if (response.isSuccessful) {

                    val info = response.body()

                    val own = SessionManager(
                        this@CustomerChatActivity
                    ).getUserId()

                    val others = info?.members.orEmpty()
                        .filter {
                            it.userId != own
                        }.mapNotNull {
                            it.fullName
                        }

                    b.tvTitle.text =
                        if (others.isEmpty()) {
                            "Hội thoại #$conversationId"
                        } else {
                            others.joinToString(", ")
                        }

                    b.tvSubtitle.text =
                        "Yêu cầu #${info?.repairRequestId ?: "—"}"

                } else if (
                    response.code() == 401 ||
                    response.code() == 403
                ) {

                    b.btnSend.isEnabled = false

                    b.tvState.text =
                        "Bạn không có quyền truy cập hội thoại."
                }

            } catch (e: CancellationException) {

                throw e

            } catch (_: Exception) {

                // Khong lam mat noi dung chat da tai
            }
        }
    }

    // =====================================
    // LAM MOI
    // =====================================

    private fun refresh() {

        if (conversationId <= 0) return

        version++

        loadJob?.cancel()

        busy = false

        page = 0
        totalPages = 1

        load(1)
    }

    // =====================================
    // TAI TIN NHAN THEO TRANG
    // =====================================

    private fun load(next: Int) {

        if (busy || next > totalPages) return

        val token = ChatUi.token(this) ?: run {

            b.tvState.text = "Hãy đăng nhập lại."

            return
        }

        busy = true

        val requestVersion = version

        b.progress.visibility = View.VISIBLE

        b.btnOlder.visibility = View.GONE

        loadJob = lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.customerChatApi.messages(
                        token,
                        conversationId,
                        next,
                        20
                    )

                if (requestVersion != version) {
                    return@launch
                }

                if (!response.isSuccessful) {

                    b.tvState.text =
                        "Không tải được tin nhắn " +
                                "(HTTP ${response.code()})."

                    return@launch
                }

                val result = response.body()
                    ?: return@launch

                page = result.page

                totalPages = result.totalPages

                if (next == 1) {
                    messages.clear()
                }

                messages.addAll(result.data)

                removeDuplicateMessages()

                render(
                    scrollToBottom = next == 1
                )

                b.tvState.text = if (result.total == 0) {
                    "Chưa có tin nhắn. Hãy gửi lời chào!"
                } else {
                    "${result.total} tin nhắn"
                }

                if (screenActive) {
                    markRead(token)
                }

            } catch (e: CancellationException) {

                throw e

            } catch (_: Exception) {

                if (requestVersion == version) {

                    b.tvState.text =
                        "Không thể tải tin nhắn. Vui lòng thử lại."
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

        if (busy ||
            sending ||
            !screenActive ||
            conversationId <= 0
        ) return

        if (page == 0) {

            refresh()

            return
        }

        val token = ChatUi.token(this) ?: return

        busy = true

        val requestVersion = version

        loadJob = lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.customerChatApi.messages(
                        token,
                        conversationId,
                        1,
                        20
                    )

                if (requestVersion != version) {
                    return@launch
                }

                if (!response.isSuccessful) {

                    if (response.code() == 401 ||
                        response.code() == 403
                    ) {

                        b.btnSend.isEnabled = false

                        b.tvState.text =
                            "Không thể truy cập hội thoại."

                        pollingJob?.cancel()
                    }

                    return@launch
                }

                val result = response.body()
                    ?: return@launch

                val existingIds = messages
                    .map { it.messageId }
                    .toHashSet()

                val hasNewMessages = result.data.any {
                    it.messageId !in existingIds
                }

                val nearBottom =
                    !b.scrollMessages.canScrollVertically(1)

                totalPages = result.totalPages

                if (hasNewMessages) {

                    messages.addAll(result.data)

                    removeDuplicateMessages()

                    render(
                        scrollToBottom = nearBottom
                    )
                }

                b.tvState.text =
                    if (result.total == 0) {
                        "Chưa có tin nhắn."
                    } else {
                        "${result.total} tin nhắn"
                    }

                if (hasNewMessages &&
                    nearBottom &&
                    screenActive
                ) {
                    markRead(token)
                }

            } catch (e: CancellationException) {

                throw e

            } catch (_: Exception) {

                // Giu nguyen noi dung khi mat ket noi tam thoi

            } finally {

                if (requestVersion == version) {

                    busy = false

                    updateOlderButton()
                }
            }
        }
    }

    private fun removeDuplicateMessages() {

        val unique = messages.distinctBy {
            it.messageId
        }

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

        try {

            RetrofitClient.customerChatApi.markRead(
                token,
                conversationId
            )

        } catch (e: CancellationException) {

            throw e

        } catch (_: Exception) {

            // Khong lam gian doan giao dien chat
        }
    }

    // =====================================
    // HIEN THI TIN NHAN
    // =====================================

    private fun render(scrollToBottom: Boolean) {

        val oldHeight = b.container.height

        val oldScrollY = b.scrollMessages.scrollY

        b.container.removeAllViews()

        val myId = SessionManager(this).getUserId()

        messages.sortedBy {
            it.messageId
        }.forEach { item ->

            val mine = item.senderUserId == myId

            val line = LinearLayout(this).apply {

                orientation = LinearLayout.VERTICAL

                gravity = if (mine) {
                    Gravity.END
                } else {
                    Gravity.START
                }
            }

            val bubble = ChatUi.row(this).apply {

                background = ChatUi.card(
                    this@CustomerChatActivity,
                    !mine
                )
            }

            bubble.addView(

                ChatUi.text(
                    this,

                    if (mine) {
                        "Bạn"
                    } else {
                        item.senderName ?: "Thành viên"
                    },

                    12f,

                    if (mine) {
                        "#66442F"
                    } else {
                        ChatUi.GOLD
                    },

                    true
                )
            )

            bubble.addView(

                ChatUi.text(
                    this,
                    item.content.orEmpty(),
                    15f,

                    if (mine) {
                        "#251A14"
                    } else {
                        "#FFF8F1"
                    }
                )
            )

            if (item.attachments.isNotEmpty()) {

                bubble.addView(

                    ChatUi.text(
                        this,
                        "${item.attachments.size} tệp đính kèm",
                        12f,

                        if (mine) {
                            "#66442F"
                        } else {
                            "#C7B9AF"
                        }
                    )
                )
            }

            bubble.addView(

                ChatUi.text(
                    this,
                    ChatUi.readableDate(item.createdAt),
                    11f,

                    if (mine) {
                        "#66442F"
                    } else {
                        "#C7B9AF"
                    }
                )
            )

            line.addView(

                bubble,

                LinearLayout.LayoutParams(-2, -2).apply {

                    width = (
                            resources.displayMetrics.widthPixels *
                                    0.76f
                            ).toInt()
                }
            )

            b.container.addView(
                line,
                ChatUi.margin(this)
            )
        }

        b.scrollMessages.post {

            if (scrollToBottom) {

                b.scrollMessages.fullScroll(
                    View.FOCUS_DOWN
                )

            } else {

                val addedHeight =
                    (b.container.height - oldHeight)
                        .coerceAtLeast(0)

                b.scrollMessages.scrollTo(
                    0,
                    oldScrollY + addedHeight
                )
            }
        }
    }

    // =====================================
    // GUI TIN NHAN
    // =====================================

    private fun send() {

        if (sending || conversationId <= 0) return

        val content = b.edtMessage.text
            ?.toString()
            ?.trim()
            .orEmpty()

        if (content.isBlank()) {

            b.edtMessage.error =
                "Nhập nội dung tin nhắn."

            return
        }

        val token = ChatUi.token(this) ?: run {

            b.tvState.text = "Hãy đăng nhập lại."

            return
        }

        sending = true

        b.btnSend.isEnabled = false

        lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.customerChatApi.send(
                        token,
                        conversationId,
                        ChatSendMessage(content)
                    )

                if (response.isSuccessful) {

                    if (
                        b.edtMessage.text.toString().trim()
                        == content
                    ) {
                        b.edtMessage.setText("")
                    }

                    if (screenActive) {
                        refresh()
                    }

                } else {

                    b.tvState.text =
                        "Gửi không thành công " +
                                "(HTTP ${response.code()})."
                }

            } catch (e: CancellationException) {

                throw e

            } catch (_: Exception) {

                b.tvState.text =
                    "Không thể xác nhận kết quả gửi tin nhắn."

            } finally {

                sending = false

                b.btnSend.isEnabled = true
            }
        }
    }

    override fun onDestroy() {

        pollingJob?.cancel()

        loadJob?.cancel()

        detailJob?.cancel()

        super.onDestroy()
    }
}