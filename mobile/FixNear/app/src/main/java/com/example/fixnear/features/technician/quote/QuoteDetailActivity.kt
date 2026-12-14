package com.example.fixnear.features.technician.quote

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.databinding.ActivityQuoteDetailBinding
import com.example.fixnear.features.technician.quote.logic.QuoteDraftItem
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.launch

class QuoteDetailActivity : AppCompatActivity() {

    // Binding thuộc vòng đời Activity; không giữ view trong singleton.
    private lateinit var binding: ActivityQuoteDetailBinding

    private lateinit var quoteAdapter: QuoteDetailAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityQuoteDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        quoteAdapter = QuoteDetailAdapter(readOnly = true, onRemove = {})
        binding.rvQuoteDetailItems.apply {
            layoutManager = LinearLayoutManager(this@QuoteDetailActivity)
            adapter = quoteAdapter
        }
        binding.btnBackQuoteDetail.setOnClickListener { finish() }

        val quoteId = intent.getIntExtra("quoteId", -1)
        com.example.fixnear.core.ui.QuoteHistoryLink.attach(this, binding.root, quoteId)
        binding.btnRetryQuoteDetail.setOnClickListener { if (quoteId > 0) loadQuote(quoteId) }

        if (quoteId > 0) {
            loadQuote(quoteId)
        } else {
            binding.tvQuoteDetailMessage.apply {
                visibility = View.VISIBLE
                text = "Không có mã báo giá hợp lệ"
            }
        }
    }

    private fun loadQuote(quoteId: Int) {

        val progress = binding.progressQuoteDetail
        val retry = binding.btnRetryQuoteDetail
        val message = binding.tvQuoteDetailMessage

        progress.visibility = View.VISIBLE
        quoteAdapter.submitList(emptyList())
        retry.visibility = View.GONE
        message.visibility = View.GONE

        lifecycleScope.launch {
            try {
                val response = RetrofitClient.technicianApi.getQuote(quoteId)

                val quote = response.body()?.data

                if (response.isSuccessful && quote != null) {
                    binding.tvQuoteDetailId.text = "Mã báo giá: ${quote.quoteNumber}"

                    val statusName =
                        when (quote.status) {
                            1 -> "Bản nháp"
                            2 -> "Đã gửi"
                            3 -> "Đã chấp nhận"
                            4 -> "Đã từ chối"
                            else -> "Không xác định"
                        }
                    binding.tvQuoteDetailStatus.text = "Trạng thái: $statusName"
                    binding.tvQuoteDetailValidUntil.text =
                        "Hiệu lực đến: " + (quote.validUntil?.take(10) ?: "Không đặt thời hạn")

                    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
                    formatter.maximumFractionDigits = 2
                    binding.tvQuoteDetailTotal.text =
                        "${formatter.format(quote.totalAmount + (if (quote.isSupplemental) 0.0 else quote.travelFee + quote.platformFee))} đ"

                    binding.tvQuoteFeeBreakdown.text =
                        "Tiền sửa chữa: ${formatter.format(quote.totalAmount)} đ\nPhí di chuyển: ${formatter.format(if (quote.isSupplemental) 0.0 else quote.travelFee)} đ\nPhí nền tảng: ${formatter.format(if (quote.isSupplemental) 0.0 else quote.platformFee)} đ"
                    val items =
                        quote.details.map { detail ->
                            val referenceId =
                                when (detail.itemType) {
                                    1 -> detail.serviceRefId
                                    2 -> detail.repairItemRefId
                                    3 -> detail.repairPartRefId
                                    else -> null
                                }

                            val fallbackName =
                                when (detail.itemType) {
                                    1 -> "Dịch vụ"
                                    2 -> "Hạng mục sửa chữa"
                                    3 -> "Linh kiện"
                                    else -> "Hạng mục sửa chữa"
                                }

                            val itemName =
                                (detail.itemName ?: detail.description)?.trim()?.takeIf {
                                    it.isNotEmpty()
                                } ?: fallbackName

                            QuoteDraftItem(
                                itemType = detail.itemType,
                                referenceId = referenceId ?: 0,
                                name = itemName,
                                quantity = detail.quantity,
                                unitPrice = detail.unitPrice,
                                description = detail.description,
                                serverAmount = detail.amount,
                            )
                        }

                    quoteAdapter.submitList(items)

                    message.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE

                    message.text = "Báo giá chưa có hạng mục"
                } else {
                    message.visibility = View.VISIBLE
                    message.text =
                        when (response.code()) {
                            401 -> "Phiên đăng nhập đã hết hạn"
                            403 -> "Không có quyền xem báo giá"
                            404 -> "Không tìm thấy báo giá hoặc không có quyền xem"
                            else -> "Không tải được báo giá (${response.code()})"
                        }
                    retry.visibility = View.VISIBLE
                }
            } catch (e: Exception) {
                message.visibility = View.VISIBLE
                message.text = "Lỗi kết nối. Vui lòng thử lại."
                retry.visibility = View.VISIBLE
            } finally {
                progress.visibility = View.GONE
            }
        }
    }
}
