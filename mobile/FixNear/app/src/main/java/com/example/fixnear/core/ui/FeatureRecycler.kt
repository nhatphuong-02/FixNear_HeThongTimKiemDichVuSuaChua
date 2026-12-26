package com.example.fixnear.core.ui

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * Danh sách là vùng cuộn chính, không đặt RecyclerView wrap_content trong ScrollView. Header/footer
 * là một form duy nhất; chỉ các hàng dữ liệu được tái sử dụng bởi adapter.
 */
internal fun FeatureScreen.showRecycler(rows: RecyclerView.Adapter<*>, footer: View): RecyclerView {
    val scroll = content.parent as ScrollView
    val root = scroll.parent as LinearLayout
    val position = root.indexOfChild(scroll)
    (footer.parent as? ViewGroup)?.removeView(footer)
    scroll.removeView(content)
    root.removeView(scroll)
    val list =
        RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@showRecycler)
            adapter = ConcatAdapter(SingleSection(content), rows, SingleSection(footer))
            clipToPadding = false
            setPadding(dp(20), 0, dp(20), dp(24))
            // Header giữ padding dọc; lề ngang dùng chung với các hàng dữ liệu.
            content.setPadding(0, dp(16), 0, dp(12))
            itemAnimator = null
        }
    root.addView(list, position, LinearLayout.LayoutParams(-1, 0, 1f))
    return list
}

private class SingleSection(private val view: View) : RecyclerView.Adapter<SingleSection.Holder>() {
    class Holder(view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        (view.parent as? ViewGroup)?.removeView(view)
        view.layoutParams = RecyclerView.LayoutParams(-1, -2)
        return Holder(view)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) = Unit

    override fun getItemCount() = 1
}
