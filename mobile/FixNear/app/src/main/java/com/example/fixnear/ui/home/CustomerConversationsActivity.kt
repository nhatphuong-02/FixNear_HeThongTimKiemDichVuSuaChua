package com.example.fixnear.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.data.model.customer.ChatConversation
import com.example.fixnear.data.remote.RetrofitClient
import com.example.fixnear.databinding.ActivityCustomerConversationsBinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CustomerConversationsActivity : AppCompatActivity() {

    private lateinit var b: ActivityCustomerConversationsBinding

    private val items = mutableListOf<ChatConversation>()

    private var page = 0
    private var pages = 1

    private var busy = false
    private var version = 0
    private var screenActive = false

    private var loadJob: Job? = null
    private var pollingJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        b = ActivityCustomerConversationsBinding.inflate(
            layoutInflater
        )

        setContentView(b.root)

        b.btnBack.setOnClickListener {
            finish()
        }

        b.btnRefresh.setOnClickListener {
            refresh()
        }

        b.btnLoadMore.setOnClickListener {
            load(page + 1)
        }
    }

    override fun onResume() {

        super.onResume()

        screenActive = true

        refresh()

        startPolling()
    }

    override fun onPause() {

        screenActive = false

        pollingJob?.cancel()

        version++

        loadJob?.cancel()

        busy = false

        b.progress.visibility = View.GONE

        super.onPause()
    }

    // =====================================
    // TU DONG CAP NHAT DANH SACH
    // =====================================

    private fun startPolling() {

        pollingJob?.cancel()

        pollingJob = lifecycleScope.launch {

            while (isActive) {

                delay(10000L)

                if (screenActive &&
                    !busy &&
                    page <= 1
                ) {

                    load(
                        next = 1,
                        silent = true
                    )
                }
            }
        }
    }

    private fun refresh() {

        version++

        loadJob?.cancel()

        busy = false

        page = 0

        pages = 1

        load(1)
    }

    // =====================================
    // TAI HOI THOAI
    // =====================================

    private fun load(
        next: Int,
        silent: Boolean = false
    ) {

        if (busy || next > pages) return

        val token = ChatUi.token(this) ?: run {

            b.tvState.text =
                "Vui lòng đăng nhập lại."

            return
        }

        val requestVersion = version

        busy = true

        if (!silent) {

            b.progress.visibility = View.VISIBLE

            b.btnLoadMore.visibility = View.GONE
        }

        loadJob = lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.customerChatApi.list(
                        token,
                        next,
                        10
                    )

                if (requestVersion != version) {
                    return@launch
                }

                if (!response.isSuccessful) {

                    if (!silent) {

                        b.tvState.text =
                            "Không tải được hội thoại " +
                                    "(HTTP ${response.code()})."
                    }

                    return@launch
                }

                val data = response.body()
                    ?: return@launch

                val oldItems = items.toList()

                if (next == 1) {
                    items.clear()
                }

                items.addAll(data.data)

                val uniqueItems = items.distinctBy {
                    it.conversationId
                }

                items.clear()

                items.addAll(uniqueItems)

                page = data.page

                pages = data.totalPages

                if (!silent ||
                    oldItems != items
                ) {
                    render()
                }

                b.tvState.text = if (data.total == 0) {

                    "Chưa có hội thoại. " +
                            "Mở một yêu cầu sửa chữa để bắt đầu chat."

                } else {

                    "${data.total} hội thoại"
                }

            } catch (e: CancellationException) {

                throw e

            } catch (_: Exception) {

                if (requestVersion == version &&
                    !silent
                ) {

                    b.tvState.text =
                        "Không thể tải danh sách hội thoại."
                }

            } finally {

                if (requestVersion == version) {

                    busy = false

                    b.progress.visibility = View.GONE

                    b.btnLoadMore.visibility =
                        if (page > 0 && page < pages) {
                            View.VISIBLE
                        } else {
                            View.GONE
                        }
                }
            }
        }
    }

    // =====================================
    // HIEN THI DANH SACH
    // =====================================

    private fun render() {

        b.container.removeAllViews()

        items.forEach { item ->

            val card = ChatUi.row(this)

            card.addView(

                ChatUi.text(
                    this,
                    "Yêu cầu #${item.repairRequestId ?: "—"}",
                    17f,
                    ChatUi.GOLD,
                    true
                )
            )

            card.addView(

                ChatUi.text(
                    this,

                    item.lastMessage?.content
                        ?.take(140)
                        ?: "Chưa có tin nhắn",

                    14f
                )
            )

            card.addView(

                ChatUi.text(
                    this,

                    ChatUi.readableDate(
                        item.lastMessage?.createdAt
                            ?: item.createdAt
                    ),

                    12f,

                    "#C7B9AF"
                )
            )

            card.setOnClickListener {

                val intent = Intent(
                    this,
                    CustomerChatActivity::class.java
                ).apply {

                    putExtra(
                        "CONVERSATION_ID",
                        item.conversationId
                    )
                }

                startActivity(intent)
            }

            b.container.addView(
                card,
                ChatUi.margin(this)
            )
        }
    }

    override fun onDestroy() {

        pollingJob?.cancel()

        loadJob?.cancel()

        super.onDestroy()
    }
}