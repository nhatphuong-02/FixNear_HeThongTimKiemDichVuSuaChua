package com.example.fixnear.features.technician.profile

import android.text.Editable
import android.text.TextWatcher
import android.widget.*
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.core.network.apiRequest
import com.example.fixnear.core.ui.CreamDialogs
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.catalog.TechnicianCatalogService
import com.example.fixnear.data.dto.catalog.TechnicianServiceCatalogResponse
import com.example.fixnear.data.repository.ServiceCatalogRepository
import kotlinx.coroutines.launch

/** Mở popup ngay, tải đủ danh mục rồi lọc cục bộ; Hủy không sửa lựa chọn hiện tại. */
internal fun showProfessionalSkillsDialog(
    screen: FeatureScreen,
    selected: Map<Int, String>,
    loadServices: suspend () -> retrofit2.Response<TechnicianServiceCatalogResponse> = {
        ServiceCatalogRepository.all()
    },
    apply: (Map<Int, String>) -> Unit,
): androidx.appcompat.app.AlertDialog {
    val builder = CreamDialogs.builder(screen)
    val context = builder.context
    val draft = selected.toMutableMap()
    val box =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(screen.dp(20), screen.dp(8), screen.dp(20), 0)
        }
    val search =
        EditText(context).apply {
            hint = "Tìm tên dịch vụ"
            isSingleLine = true
        }
    val status = TextView(context).apply { text = "Đang tải chuyên môn…" }
    val list = ListView(context).apply { choiceMode = ListView.CHOICE_MODE_MULTIPLE }
    box.addView(search)
    box.addView(status, screen.spaced())
    box.addView(list, LinearLayout.LayoutParams(-1, screen.dp(280)))
    var rows = emptyList<TechnicianCatalogService>()
    var visible = rows
    fun render() {
        val query = search.text.toString().trim()
        visible = rows.filter { it.serviceName.contains(query, ignoreCase = true) }
        list.adapter =
            ArrayAdapter(
                context,
                android.R.layout.simple_list_item_multiple_choice,
                visible.map { it.serviceName },
            )
        visible.forEachIndexed { i, row -> list.setItemChecked(i, row.serviceId in draft) }
        status.text = "${draft.size} đã chọn · ${visible.size} dịch vụ"
    }
    list.setOnItemClickListener { _, _, position, _ ->
        val item = visible[position]
        if (list.isItemChecked(position)) draft[item.serviceId] = item.serviceName
        else draft.remove(item.serviceId)
        status.text = "${draft.size} đã chọn · ${visible.size} dịch vụ"
    }
    search.addTextChangedListener(
        object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) =
                Unit

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (rows.isNotEmpty()) render()
            }

            override fun afterTextChanged(s: Editable?) = Unit
        }
    )
    val dialog =
        builder
            .setTitle("Chọn chuyên môn")
            .setView(box)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Áp dụng", null)
            .create()
    var loadJob: kotlinx.coroutines.Job? = null
    dialog.setOnShowListener {
        dialog.getButton(-1).isEnabled = false
        dialog.getButton(-1).setOnClickListener {
            if (draft.isEmpty()) {
                status.text = "Chọn ít nhất một chuyên môn."
                return@setOnClickListener
            }
            apply(draft.toMap())
            dialog.dismiss()
        }
        // Chỉ tải sau khi nút đã tồn tại và đã đặt trạng thái loading.
        // Response nhanh/cache không được bị onShow khóa lại nút Áp dụng.
        loadJob =
            screen.lifecycleScope.launch {
                when (val result = apiRequest(loadServices)) {
                    is ApiResult.Success -> {
                        rows = result.data.data
                        render()
                        dialog.getButton(-1)?.isEnabled = rows.isNotEmpty()
                        if (rows.isEmpty()) status.text = "Chưa có dịch vụ đang hoạt động."
                    }
                    is ApiResult.Failure -> status.text = result.message
                }
            }
    }
    dialog.setOnDismissListener { loadJob?.cancel() }
    dialog.show()
    return dialog
}
