package com.example.fixnear.features.shared.chat

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.example.fixnear.data.dto.chat.ChatMessage
import com.example.fixnear.databinding.ActivityCustomerChatBinding

internal class ChatMessageRenderer(
    private val binding: ActivityCustomerChatBinding,
    private val onImage: (LinearLayout, Int, Boolean) -> Unit,
) {
    fun render(
        messages: List<ChatMessage>,
        myId: Int,
        scrollToBottom: Boolean,
        preserveOlderPosition: Boolean,
    ) {
        val context = binding.root.context
        val oldHeight = binding.container.height
        val oldScrollY = binding.scrollMessages.scrollY
        binding.container.removeAllViews()
        messages
            .sortedBy { it.messageId }
            .forEach { item ->
                val mine = item.senderUserId == myId
                val line =
                    LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = if (mine) Gravity.END else Gravity.START
                    }
                val bubble = ChatUi.row(context).apply { background = ChatUi.card(context, !mine) }
                bubble.addView(
                    ChatUi.text(
                        context,
                        if (mine) "Bạn" else item.senderName ?: "Thành viên",
                        12f,
                        if (mine) "#66442F" else ChatUi.GOLD,
                        true,
                    )
                )
                if (!item.content.isNullOrBlank()) {
                    bubble.addView(
                        ChatUi.text(context, item.content, 15f, if (mine) "#251A14" else "#FFF8F1")
                    )
                }
                item.attachments
                    .orEmpty()
                    .distinctBy { it.messageAttachmentId }
                    .forEach { attachment ->
                        if (attachment.fileType?.startsWith("image/", ignoreCase = true) == true) {
                            onImage(bubble, attachment.messageAttachmentId, mine)
                        } else {
                            bubble.addView(
                                ChatUi.text(
                                    context,
                                    "Tệp đính kèm không được hỗ trợ",
                                    12f,
                                    if (mine) "#66442F" else "#C7B9AF",
                                )
                            )
                        }
                    }
                line.addView(
                    bubble,
                    LinearLayout.LayoutParams(
                        (context.resources.displayMetrics.widthPixels * 0.76f).toInt(),
                        -2,
                    ),
                )
                binding.container.addView(line, ChatUi.margin(context))
            }
        binding.scrollMessages.post {
            when {
                scrollToBottom -> binding.scrollMessages.fullScroll(View.FOCUS_DOWN)
                preserveOlderPosition ->
                    binding.scrollMessages.scrollTo(
                        0,
                        oldScrollY + (binding.container.height - oldHeight).coerceAtLeast(0),
                    )
                else -> binding.scrollMessages.scrollTo(0, oldScrollY)
            }
        }
    }
}
