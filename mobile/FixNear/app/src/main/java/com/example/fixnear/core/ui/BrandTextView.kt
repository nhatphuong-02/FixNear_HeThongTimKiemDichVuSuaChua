package com.example.fixnear.core.ui

import android.content.Context
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import com.example.fixnear.R

/** Logo chữ dùng chung; không phụ thuộc glyph hay màu chữ của layout cũ. */
class BrandTextView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AppCompatTextView(context, attrs) {
    companion object {
        const val HEADER_SIZE_SP = 32f
    }

    init {
        if (attrs == null) textSize = HEADER_SIZE_SP
        text =
            SpannableString("FixNear").apply {
                setSpan(
                    ForegroundColorSpan(context.getColor(R.color.text_primary_dark)),
                    0,
                    3,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
                setSpan(
                    ForegroundColorSpan(context.getColor(R.color.accent_gold)),
                    3,
                    7,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        letterSpacing = 0f
        includeFontPadding = true
    }
}
