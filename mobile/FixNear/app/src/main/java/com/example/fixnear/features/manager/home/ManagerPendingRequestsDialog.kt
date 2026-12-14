package com.example.fixnear.features.manager.home

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.fixnear.R
import com.example.fixnear.data.payload.manager.*
import com.google.gson.JsonObject

internal class ManagerPendingRequestsDialog(
    private val activity: AppCompatActivity,
    private val requests: () -> List<JsonObject>,
    private val shopId: () -> Int,
    private val openRepairDetail: (Int) -> Unit,
    private val openRepairRequests: (String) -> Unit,
) {
    private val repairRequests
        get() = requests()

    private val loadedShopId
        get() = shopId()

    private val resources
        get() = activity.resources

    private val ACTIVE = Color.parseColor("#D8975B")
    private val DARK = Color.parseColor("#251A14")
    private val BROWN = Color.parseColor("#66442F")
    private val CREAM = Color.parseColor("#FFF8F1")

    fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    fun show() {

        val pendingItems =
            repairRequests
                .filter { it.intValue("status", "repairStatus") == 1 }
                .sortedWith(
                    compareByDescending<JsonObject> { it.textValue("createdAt", "requestedAt") }
                        .thenByDescending { it.intValue("repairRequestId", "id") }
                )

        val container =
            LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(22), dp(20), dp(18))

                background =
                    GradientDrawable().apply {
                        setColor(CREAM)
                        cornerRadius = dp(20).toFloat()
                    }
            }

        container.addView(
            TextView(activity).apply {
                text = "Thông báo yêu cầu mới"
                textSize = 20f
                setTextColor(DARK)
                setTypeface(null, Typeface.BOLD)
            }
        )

        container.addView(
            TextView(activity).apply {
                text = "Shop #$loadedShopId • " + "${pendingItems.size} yêu cầu chờ tiếp nhận"

                textSize = 13f
                setTextColor(BROWN)
            },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) },
        )

        val dialog =
            com.example.fixnear.core.ui.CreamDialogs.builder(activity)
                .setView(container)
                .setNegativeButton("Đóng", null)
                .setNeutralButton("Xem tất cả", null)
                .create()

        if (pendingItems.isEmpty()) {
            container.addView(
                TextView(activity).apply {
                    text = "Không có yêu cầu mới cần tiếp nhận."
                    textSize = 14f
                    setTextColor(BROWN)
                },
                LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(24)
                    bottomMargin = dp(12)
                },
            )
        } else {
            // Hiển thị tối đa 5 yêu cầu gần nhất.
            pendingItems.take(5).forEach { item ->
                val id = item.intValue("repairRequestId", "id")

                val description = item.textValue("description", "issueDescription")

                val card =
                    LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(14), dp(12), dp(14), dp(12))

                        background =
                            GradientDrawable().apply {
                                setColor(Color.WHITE)
                                cornerRadius = dp(12).toFloat()
                            }

                        isClickable = id > 0
                        isFocusable = id > 0
                    }

                card.addView(
                    TextView(activity).apply {
                        text = "Yêu cầu #$id"
                        textSize = 15f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(DARK)
                    }
                )

                card.addView(
                    TextView(activity).apply {
                        text = description.ifBlank { "Yêu cầu đang chờ tiếp nhận" }.take(130)

                        textSize = 13f
                        setTextColor(BROWN)
                    },
                    LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) },
                )

                card.setOnClickListener {
                    dialog.dismiss()
                    openRepairDetail(id)
                }

                container.addView(
                    card,
                    LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) },
                )
            }
        }

        dialog.setOnShowListener {
            dialog.window?.apply {
                setBackgroundDrawableResource(android.R.color.transparent)

                setLayout(
                    (resources.displayMetrics.widthPixels * 0.9f).toInt(),
                    WindowManager.LayoutParams.WRAP_CONTENT,
                )
            }

            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(BROWN)

            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).apply {
                setTextColor(ACTIVE)

                setOnClickListener {
                    dialog.dismiss()
                    openRepairRequests("pending")
                }
            }
        }

        dialog.show()
    }

    // ============================================
    // TOKEN
    // ============================================

}
