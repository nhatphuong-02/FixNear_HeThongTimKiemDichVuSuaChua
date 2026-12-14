package com.example.fixnear.features.shared.chat

import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal class ChatImageController(
    private val activity: AppCompatActivity,
    private val conversationId: () -> Int,
    private val canView: () -> Boolean,
) {
    private val resources
        get() = activity.resources

    private val lifecycleScope
        get() = activity.lifecycleScope

    private val imagePreviewJobs = mutableListOf<Job>()
    private val imageDownloadSlots = Semaphore(3)
    private var imageDialog: AlertDialog? = null

    fun dismissViewer() {
        imageDialog?.dismiss()
    }

    private fun imageDp(value: Int): Int {

        return (value * resources.displayMetrics.density).toInt()
    }

    fun cancelPreviews() {

        imagePreviewJobs.forEach { it.cancel() }

        imagePreviewJobs.clear()
    }

    fun addImage(bubble: LinearLayout, attachmentId: Int, mine: Boolean) {

        if (attachmentId <= 0) return

        val image =
            ImageView(activity).apply {
                layoutParams =
                    LinearLayout.LayoutParams(-1, imageDp(160)).apply { topMargin = imageDp(8) }

                scaleType = ImageView.ScaleType.FIT_CENTER

                setBackgroundColor(android.graphics.Color.parseColor("#29221E"))

                contentDescription = "Ảnh đính kèm. Nhấn để xem lớn."
            }

        val status =
            ChatUi.text(activity, "Đang tải ảnh...", 12f, if (mine) "#66442F" else "#C7B9AF")

        bubble.addView(image)

        bubble.addView(status)

        val openImage = View.OnClickListener { showImageViewer(attachmentId) }

        image.setOnClickListener(openImage)

        status.setOnClickListener(openImage)

        if (!canView()) {

            status.text = "Chưa xác minh quyền xem ảnh."

            return
        }

        val token =
            ChatUi.token(activity)
                ?: run {
                    status.text = "Vui lòng đăng nhập lại."

                    return
                }

        val job =
            lifecycleScope.launch {
                try {

                    val bitmap =
                        imageDownloadSlots.withPermit {
                            ChatImageSupport.download(
                                token = token,
                                conversationId = conversationId(),
                                attachmentId = attachmentId,
                                maxSize = 512,
                            )
                        }

                    if (canView()) {

                        image.setImageBitmap(bitmap)

                        status.text = "Nhấn để xem ảnh lớn"
                    }
                } catch (e: CancellationException) {

                    throw e
                } catch (_: Exception) {

                    status.text = "Không tải được ảnh. Nhấn để thử lại."
                }
            }

        imagePreviewJobs.add(job)
    }

    private fun showImageViewer(attachmentId: Int) {

        if (!canView() || attachmentId <= 0) return

        val token = ChatUi.token(activity) ?: return

        imageDialog?.dismiss()

        val container =
            LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL

                setPadding(imageDp(12), imageDp(12), imageDp(12), imageDp(12))

                setBackgroundColor(android.graphics.Color.parseColor("#151210"))
            }

        val image =
            ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(-1, imageDp(380))

                scaleType = ImageView.ScaleType.FIT_CENTER
            }

        val status = ChatUi.text(activity, "Đang tải ảnh...", 14f)

        container.addView(image)

        container.addView(status)

        val dialog =
            com.example.fixnear.core.ui.CreamDialogs.builder(activity)
                .setTitle("Ảnh đính kèm")
                .setView(container)
                .setPositiveButton("Đóng", null)
                .create()

        imageDialog = dialog

        dialog.show()

        val job =
            lifecycleScope.launch {
                try {

                    val bitmap =
                        ChatImageSupport.download(
                            token = token,
                            conversationId = conversationId(),
                            attachmentId = attachmentId,
                            maxSize = 1600,
                        )

                    if (dialog.isShowing && canView()) {

                        image.setImageBitmap(bitmap)

                        status.visibility = View.GONE
                    }
                } catch (e: CancellationException) {

                    throw e
                } catch (_: Exception) {

                    status.text = "Không thể tải ảnh. " + "Hãy đóng và mở lại để thử."
                }
            }

        dialog.setOnDismissListener {
            job.cancel()

            image.setImageDrawable(null)

            if (imageDialog === dialog) {

                imageDialog = null
            }
        }
    }
}
