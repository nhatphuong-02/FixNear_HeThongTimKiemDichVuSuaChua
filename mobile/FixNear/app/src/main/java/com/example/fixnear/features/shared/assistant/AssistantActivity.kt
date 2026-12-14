package com.example.fixnear.features.shared.assistant

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.LinearLayout
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.assistant.*

/** Hội thoại lưu ở backend, hỗ trợ đọc trang cũ và tra cứu theo quyền thực tế. */
class AssistantActivity : FeatureScreen() {
    private val api
        get() = RetrofitClient.assistantApi

    private var page = 1
    private val history = mutableListOf<AssistantMessage>()
    private lateinit var timeline: LinearLayout
    private var shops = emptyList<AssistantShop>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra("id", 0)
        heading(
            if (id == 0) "Trợ lý FixNear" else intent.getStringExtra("title") ?: "Cuộc trò chuyện",
            "Tư vấn dịch vụ và tra cứu hồ sơ theo quyền tài khoản của bạn.",
        )
        if (id == 0) conversations() else conversation(id)
    }

    private fun open(c: Conversation) {
        startActivity(
            Intent(this, AssistantActivity::class.java)
                .putExtra("id", c.aiConversationId)
                .putExtra("title", c.title)
        )
    }

    private fun conversations() {
        action("Bắt đầu trò chuyện mới", primary = true) {
            request({ api.create(ConversationInput("Cuộc trò chuyện mới")) }) { open(it) }
        }
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(rows)
        fun load(next: Int = page) {
            request({ api.conversations(next) }) { list ->
                if (next == 1) rows.removeAllViews()
                page = next
                if (list.isEmpty())
                    state.text =
                        if (next == 1) "Chưa có hội thoại. Bắt đầu bằng một câu hỏi."
                        else "Đã tải hết hội thoại."
                list.forEach { c ->
                    val panel = card(rows)
                    cardText(panel, c.title, "Cập nhật: ${c.updatedAt.take(16).replace('T',' ')}")
                    action("Mở hội thoại", panel, true) { open(c) }
                    action("Đổi tên", panel) {
                        val name = android.widget.EditText(this).apply { setText(c.title) }
                        val dialog =
                            com.example.fixnear.core.ui.CreamDialogs.builder(this)
                                .setTitle("Tên hội thoại")
                                .setView(name)
                                .setNegativeButton("Hủy", null)
                                .setPositiveButton("Lưu", null)
                                .create()
                        dialog.setOnShowListener {
                            dialog.getButton(-1).setOnClickListener {
                                val title = name.text.toString().trim()
                                if (title.length !in 1..100) name.error = "Nhập tên từ 1–100 ký tự"
                                else
                                    command({
                                        api.rename(c.aiConversationId, ConversationInput(title))
                                    }) {
                                        dialog.dismiss()
                                        page = 1
                                        load()
                                    }
                            }
                        }
                        dialog.show()
                    }
                    action("Xóa hội thoại", panel) {
                        com.example.fixnear.core.ui.CreamDialogs.builder(this)
                            .setTitle("Xóa cuộc trò chuyện?")
                            .setMessage("Toàn bộ lịch sử hội thoại này sẽ bị xóa.")
                            .setNegativeButton("Giữ lại", null)
                            .setPositiveButton("Xóa") { _, _ ->
                                command({ api.delete(c.aiConversationId) }) {
                                    page = 1
                                    load()
                                }
                            }
                            .show()
                    }
                }
            }
        }
        action("Tải lại") {
            page = 1
            load()
        }
        action("Hội thoại trước đó") { load(page + 1) }
        refreshOnReturn = {
            page = 1
            load()
        }
        load()
    }

    private fun conversation(id: Int) {
        val tools = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        content.addView(tools)
        action("Lịch sử", tools) { startActivity(Intent(this, AssistantActivity::class.java)) }
        action("Tin cũ", tools) {
            request({ api.messages(id, history.minOfOrNull { it.aiMessageId }) }) { old ->
                val seen = history.map { it.aiMessageId }.toSet()
                history.addAll(0, old.filter { it.aiMessageId !in seen })
                render()
                if (old.isEmpty()) state.text = "Đã tải hết tin nhắn cũ."
            }
        }
        timeline = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(timeline)
        val advancedStart = content.childCount
        val advanced =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                visibility = android.view.View.GONE
            }
        val composer =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(8), dp(16), dp(12))
                setBackgroundColor(color(com.example.fixnear.R.color.input_background))
            }
        val options =
            assistantOptions(com.example.fixnear.core.session.SessionManager(this).getRoleType())
        val kinds = options.map { it.first }
        val kind = selector("Loại tra cứu", options.map { it.second })
        val useRange = check("Giới hạn thời gian cho doanh thu / KTV trống lịch")
        val from =
            com.example.fixnear.core.ui.DateTimeField(
                this,
                "Từ",
                java.time.OffsetDateTime.now().minusDays(7),
            )
        val to =
            com.example.fixnear.core.ui.DateTimeField(this, "Đến", java.time.OffsetDateTime.now())
        val shop = selector("Phạm vi cửa hàng", listOf("Tất cả cửa hàng được phép"))
        loadOptions({ api.context() }) { ctx ->
            shops = ctx.shops
            shop.adapter =
                android.widget.ArrayAdapter(
                    this,
                    com.example.fixnear.R.layout.item_role_location,
                    listOf("Tất cả cửa hàng được phép") + shops.map { it.shopName },
                )
            if (ctx.hasMore)
                message(
                    "Chỉ hiển thị một phần cửa hàng. Có thể tra cứu theo toàn bộ phạm vi được phép."
                )
        }
        val lookupId = android.widget.EditText(this).apply { isSaveEnabled = false }
        // Bộ lọc thu gọn, không đẩy ô soạn tin xuống cuối một form dài.
        while (content.childCount > advancedStart) {
            val child = content.getChildAt(advancedStart)
            content.removeViewAt(advancedStart)
            advanced.addView(child)
        }
        action("Tùy chọn", tools) {
            advanced.visibility =
                if (advanced.visibility == android.view.View.VISIBLE) android.view.View.GONE
                else android.view.View.VISIBLE
        }
        content.addView(advanced)
        val text =
            field(
                "Tin nhắn",
                parent = composer,
                input = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE,
                multiline = true,
            )
        val useAi = check("Cho phép AI hỗ trợ tư vấn", parent = composer)
        val send =
            action("Gửi", parent = composer, primary = true) {
                val value = text.text.toString().trim()
                if (value.length !in 2..1000) {
                    text.error = "Nhập từ 2–1.000 ký tự"
                    return@action
                }
                if (
                    useRange.isChecked &&
                        (kinds[kind.selectedItemPosition] !in
                            listOf("revenue", "availableTechnicians") || to.value <= from.value)
                ) {
                    message(
                        "Khoảng thời gian chỉ dùng cho doanh thu / KTV trống lịch và phải có kết thúc sau bắt đầu."
                    )
                    return@action
                }
                val input =
                    AssistantInput(
                        value,
                        kinds[kind.selectedItemPosition],
                        lookupId.text.toString().toIntOrNull(),
                        shops.getOrNull(shop.selectedItemPosition - 1)?.shopId,
                        from = if (useRange.isChecked) from.value.toString() else null,
                        to = if (useRange.isChecked) to.value.toString() else null,
                        useAi = useAi.isChecked,
                    )
                request({ api.send(id, input) }) { turn ->
                    history.add(turn.userMessage)
                    history.add(turn.assistantMessage)
                    text.text.clear()
                    render()
                }
            }
        composer.removeAllViews()
        useAi.minHeight = dp(40)
        composer.addView(useAi, LinearLayout.LayoutParams(-1, dp(40)))
        val inputRow = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
        inputRow.addView(text, LinearLayout.LayoutParams(0, -2, 1f))
        inputRow.addView(
            send,
            LinearLayout.LayoutParams(dp(72), dp(52)).apply { marginStart = dp(8) },
        )
        composer.addView(inputRow, LinearLayout.LayoutParams(-1, -2))
        text.hint = "Bạn cần hỗ trợ điều gì?"
        text.minHeight = dp(52)
        text.maxLines = 4
        text.isVerticalScrollBarEnabled = true
        // Composer ở đáy, nằm trên bàn phím; lịch sử tin nhắn cuộn riêng.
        val scroll = content.parent as android.widget.ScrollView
        val root = scroll.parent as LinearLayout
        root.addView(composer, LinearLayout.LayoutParams(-1, -2))
        action("Tải lại", tools) {
            request({ api.messages(id) }) {
                history.clear()
                history.addAll(it)
                render()
                scrollToLatest()
            }
        }
        for (i in 0 until tools.childCount) {
            (tools.getChildAt(i) as android.widget.Button).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginEnd = dp(6) }
                minHeight = dp(44)
                textSize = 13f
                setPadding(dp(4), 0, dp(4), 0)
                backgroundTintList =
                    android.content.res.ColorStateList.valueOf(
                        color(com.example.fixnear.R.color.background_dark_secondary)
                    )
                setTextColor(color(com.example.fixnear.R.color.accent_gold))
            }
        }
        render()
        request({ api.messages(id) }) {
            history.addAll(it)
            render()
            scrollToLatest()
        }
    }

    private fun scrollToLatest() {
        timeline.post {
            (content.parent as android.widget.ScrollView).fullScroll(android.view.View.FOCUS_DOWN)
        }
    }

    private fun render() {
        timeline.removeAllViews()
        if (history.isEmpty()) {
            timeline.addView(
                label("Xin chào! Hãy mô tả vấn đề hoặc đặt câu hỏi về dịch vụ của bạn.", 15f),
                spaced(),
            )
        }
        history
            .sortedBy { it.aiMessageId }
            .forEach { m ->
                val panel = card(timeline)
                panel.setPadding(dp(16), dp(12), dp(16), dp(12))
                panel.background =
                    android.graphics.drawable.GradientDrawable().apply {
                        setColor(
                            color(
                                if (m.role == 1) com.example.fixnear.R.color.accent_gold
                                else com.example.fixnear.R.color.card_cream
                            )
                        )
                        cornerRadius = dp(18).toFloat()
                    }
                (panel.layoutParams as LinearLayout.LayoutParams).apply {
                    width = (resources.displayMetrics.widthPixels * .80f).toInt()
                    gravity =
                        if (m.role == 1) android.view.Gravity.END else android.view.Gravity.START
                }
                cardText(panel, if (m.role == 1) "Bạn" else "Trợ lý FixNear", m.content)
                m.result?.lookupAsOfUtc?.let {
                    panel.addView(
                        label(
                            "Dữ liệu tại ${it.take(16).replace('T',' ')}. Tải hồ sơ để xem trạng thái mới nhất.",
                            12f,
                            light = false,
                        ),
                        spaced(),
                    )
                }
                m.result?.records.orEmpty().forEach { record ->
                    panel.addView(
                        label(
                            "${record.title}\n${record.shopName.orEmpty()} · ${record.statusLabel.orEmpty()}",
                            14f,
                            light = false,
                        ),
                        spaced(),
                    )
                    action("Mở hồ sơ", panel) { openAssistantRecord(record) }
                }
                m.result?.suggestions.orEmpty().forEach { s ->
                    action(s.serviceName, panel) {
                        startActivity(
                            Intent(
                                    this,
                                    com.example.fixnear.features.customer.catalog
                                            .CustomerCatalogActivity::class
                                        .java,
                                )
                                .putExtra("SEARCH_QUERY", s.serviceName)
                        )
                    }
                }
            }
    }
}
