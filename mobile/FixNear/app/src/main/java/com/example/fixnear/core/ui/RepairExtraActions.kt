package com.example.fixnear.core.ui

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.example.fixnear.R
import com.google.android.material.button.MaterialButton

/** Đưa nghiệp vụ mới vào ngay hồ sơ sửa chữa, truyền ID hiện tại thay vì yêu cầu nhập mã. */
object RepairExtraActions {
    fun attach(activity: Activity, root: View, repair: Int, shop: Int? = null) {
        if (repair <= 0) return
        fun find(view: View): LinearLayout? {
            if (view is ScrollView) return view.getChildAt(0) as? LinearLayout
            if (view is ViewGroup)
                for (i in 0 until view.childCount) find(view.getChildAt(i))?.let {
                    return it
                }
            return null
        }
        val parent = find(root) ?: return
        fun link(title: String, destination: Class<*>, claim: Boolean = false) {
            parent.addView(
                MaterialButton(activity).apply {
                    text = title
                    isAllCaps = false
                    minHeight = (52 * resources.displayMetrics.density).toInt()
                    backgroundTintList =
                        ColorStateList.valueOf(activity.getColor(R.color.accent_gold))
                    setTextColor(activity.getColor(R.color.text_primary_card))
                    setOnClickListener {
                        activity.startActivity(
                            Intent(activity, destination)
                                .putExtra("REPAIR_REQUEST_ID", if (claim) repair else repair)
                                .putExtra("SHOP_ID", shop ?: 0)
                        )
                    }
                },
                LinearLayout.LayoutParams(-1, -2),
            )
        }
        if (shop != null)
            link(
                "Nghiệm thu, hóa đơn & xác nhận thanh toán",
                com.example.fixnear.features.shared.operations.BillingActivity::class.java,
            )
        else
            link(
                "Phản ánh / khiếu nại đơn này",
                com.example.fixnear.features.shared.operations.ComplaintsActivity::class.java,
                true,
            )
    }
}
