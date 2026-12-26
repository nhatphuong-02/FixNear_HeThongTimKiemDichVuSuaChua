package com.example.fixnear.features.manager.home

import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.fixnear.data.dto.repair.ManagerRepairItem
import com.example.fixnear.data.payload.manager.*
import com.example.fixnear.databinding.LayoutManagerSearchBinding
import com.example.fixnear.features.manager.repair.ManagerRepairAdapter
import com.example.fixnear.features.technician.assignment.logic.repairStatusLabel
import com.google.gson.JsonObject

internal class ManagerHomeSearch(
    private val activity: AppCompatActivity,
    private val binding: LayoutManagerSearchBinding,
    private val requests: () -> List<JsonObject>,
    private val shopId: () -> Int,
    private val refreshSummary: (Int) -> Unit,
    private val openRepairDetail: (Int) -> Unit,
) {
    private val repairRequests
        get() = requests()

    private val loadedShopId
        get() = shopId()

    private lateinit var searchAdapter: ManagerRepairAdapter
    private lateinit var searchInput: EditText
    private lateinit var searchState: TextView

    fun bind() {
        searchInput = binding.edtManagerSearch
        searchState = binding.tvManagerSearchState
        val clearSearch = binding.btnClearManagerSearch
        val refresh = binding.btnRefreshManagerSearch
        val recyclerView = binding.rvManagerSearchResults

        searchAdapter = ManagerRepairAdapter { item -> openRepairDetail(item.repairRequestId) }
        recyclerView.layoutManager = LinearLayoutManager(activity)
        recyclerView.adapter = searchAdapter

        refresh.setOnClickListener { if (loadedShopId > 0) refreshSummary(loadedShopId) }
        clearSearch.setOnClickListener { searchInput.text?.clear() }

        searchInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int,
                ) = Unit

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    clearSearch.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
                    refresh()
                }

                override fun afterTextChanged(s: Editable?) = Unit
            }
        )
    }

    fun refresh() {

        if (!::searchAdapter.isInitialized) return

        val keyword = searchInput.text.toString().trim().lowercase()

        val results =
            repairRequests.filter { item ->
                val id = item.intValue("repairRequestId", "id")

                val description = item.textValue("description", "issueDescription")

                val customerName = item.textValue("customerName", "customerFullName")

                val customerId = item.textValue("customerId")

                val status = item.intValue("status", "repairStatus")

                val searchableText =
                    listOf(
                            id.toString(),
                            "#$id",
                            description,
                            customerName,
                            customerId,
                            repairStatusLabel(status),
                        )
                        .joinToString(" ")
                        .lowercase()

                keyword.isBlank() || searchableText.contains(keyword)
            }

        val items =
            results.mapNotNull { data ->
                val id = data.intValue("repairRequestId", "id")

                if (id <= 0) return@mapNotNull null

                val status = data.intValue("status", "repairStatus")

                val customerName =
                    data.textValue("customerName", "customerFullName").ifBlank {
                        val customerId = data.textValue("customerId")

                        if (customerId.isNotBlank()) {
                            "Khách hàng #$customerId"
                        } else {
                            "Chưa có tên khách hàng"
                        }
                    }

                ManagerRepairItem(
                    repairRequestId = id,
                    customerName = customerName,
                    description =
                        data.textValue("description", "issueDescription").ifBlank {
                            "Chưa có mô tả"
                        },
                    statusCode = status.toString(),
                    statusLabel = repairStatusLabel(status),
                    createdAt =
                        data
                            .textValue("createdAt", "requestedAt")
                            .replace("T", " ")
                            .substringBefore(".")
                            .take(19),
                )
            }

        searchAdapter.submitItems(items)

        searchState.text =
            when {
                repairRequests.isEmpty() -> "Cửa hàng chưa có yêu cầu sửa chữa."

                items.isEmpty() -> "Không tìm thấy yêu cầu phù hợp."

                else -> "Tìm thấy ${items.size} yêu cầu"
            }
    }
}
