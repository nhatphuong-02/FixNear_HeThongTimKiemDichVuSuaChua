package com.example.fixnear.features.shared.chat

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.widget.LinearLayout
import android.widget.TextView
import com.example.fixnear.core.session.SessionManager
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
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal object ChatUi {
    const val GOLD = "#D8975B"

    private fun dp(context: Context, n: Int) =
        (n * context.resources.displayMetrics.density).toInt()

    fun token(context: Context): String? =
        SessionManager(context)
            .getToken()
            ?.takeIf { it.isNotBlank() }
            ?.let { if (it.startsWith("Bearer ", true)) it else "Bearer $it" }

    fun card(context: Context, dark: Boolean = true): GradientDrawable =
        GradientDrawable().apply {
            setColor(Color.parseColor(if (dark) "#29221E" else "#FFF4EA"))
            cornerRadius = dp(context, 16).toFloat()
            setStroke(dp(context, 1), Color.parseColor(if (dark) "#46372C" else "#D4B899"))
        }

    fun text(
        context: Context,
        value: String,
        size: Float = 14f,
        color: String = "#FFF8F1",
        bold: Boolean = false,
    ): TextView =
        TextView(context).apply {
            text = value
            textSize = size
            setTextColor(Color.parseColor(color))
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(dp(context, 3), dp(context, 4), dp(context, 3), dp(context, 4))
        }

    fun row(context: Context) =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
            background = card(context)
        }

    fun margin(context: Context): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 10) }

    fun readableDate(value: String?): String {

        if (value.isNullOrBlank()) return ""

        return try {

            val match =
                Regex("""^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.\d+)?(Z|[+-]\d{2}:\d{2})?$""")
                    .matchEntire(value.trim()) ?: return value.replace("T", " ").take(16)

            val datePart = match.groupValues[1]

            val offset = match.groupValues[2]

            val pattern =
                if (offset.isNotEmpty()) {
                    "yyyy-MM-dd'T'HH:mm:ssXXX"
                } else {
                    "yyyy-MM-dd'T'HH:mm:ss"
                }

            val input =
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")

                    isLenient = false
                }

            val output =
                SimpleDateFormat("HH:mm - dd/MM/yyyy", Locale("vi", "VN")).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
                }

            val date = input.parse(datePart + offset)

            if (date != null) {
                output.format(date)
            } else {
                value
            }
        } catch (_: Exception) {

            value.replace("T", " ").take(16)
        }
    }
}
