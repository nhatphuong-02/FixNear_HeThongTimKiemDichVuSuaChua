package com.example.fixnear.core.ui

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.view.View
import android.widget.LinearLayout
import com.example.fixnear.R
import com.google.android.material.button.MaterialButton

object QuoteHistoryLink {
    fun attach(activity: Activity, root: View, id: Int) {
        if (id <= 0) return
        val outer = root as? LinearLayout ?: return
        val parent =
            if (outer.childCount == 1) outer.getChildAt(0) as? LinearLayout ?: outer else outer
        parent.addView(
            MaterialButton(activity).apply {
                text = "Xem lịch sử phiên bản báo giá"
                isAllCaps = false
                minHeight = (48 * resources.displayMetrics.density).toInt()
                backgroundTintList =
                    ColorStateList.valueOf(activity.getColor(R.color.card_cream_variant))
                setTextColor(activity.getColor(R.color.text_primary_card))
                setOnClickListener {
                    activity.startActivity(
                        Intent(
                                activity,
                                com.example.fixnear.features.shared.operations
                                        .QuoteReadActivity::class
                                    .java,
                            )
                            .putExtra("QUOTE_ID", id)
                            .putExtra("versions", true)
                    )
                }
            },
            1,
            LinearLayout.LayoutParams(-1, -2),
        )
    }
}
