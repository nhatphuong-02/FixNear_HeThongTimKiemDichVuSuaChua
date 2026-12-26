package com.example.fixnear.features.technician.invoice

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.extensions.toVnd
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.data.dto.billing.invoice.TechnicianInvoice
import com.example.fixnear.databinding.ActivityTechnicianInvoiceBinding
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class TechnicianInvoiceActivity : AppCompatActivity() {

    // Binding thuộc vòng đời Activity; không giữ view trong singleton.
    private lateinit var binding: ActivityTechnicianInvoiceBinding

    private var repairRequestId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityTechnicianInvoiceBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repairRequestId = intent.getIntExtra("repairRequestId", -1)

        setupBackButton()
        setupInvoiceScreen()
    }

    private fun setupBackButton() {
        binding.btnBackInvoice.setOnClickListener { finish() }
    }

    private fun setupInvoiceScreen() {

        setText(binding.tvInvoiceNumber, "Mã hóa đơn: --")
        setText(binding.tvInvoiceDate, "Ngày lập: --")
        setText(binding.tvInvoiceStatus, "Trạng thái: --")
        setText(binding.tvInvoiceServices, "Chi phí dịch vụ: --")
        setText(binding.tvInvoiceParts, "Chi phí linh kiện: --")
        setText(binding.tvInvoiceTotal, "--")
        binding.layoutInvoiceDetails.visibility = View.GONE
        binding.tvInvoiceDetailEmpty.visibility = View.GONE
        binding.progressInvoice.visibility = View.GONE

        if (repairRequestId <= 0) {

            setText(binding.tvInvoiceRepairId, "Mã yêu cầu sửa chữa: --")

            showMessage("Mã yêu cầu sửa chữa không hợp lệ.")
            return
        }

        setText(binding.tvInvoiceRepairId, "Mã yêu cầu sửa chữa: #$repairRequestId")

        loadInvoice()
    }

    // =====================================
    // GOI API HOA DON
    // =====================================

    private fun loadInvoice() {

        val progress = binding.progressInvoice

        progress.visibility = View.VISIBLE

        showMessage("Đang tải thông tin hóa đơn...")

        lifecycleScope.launch {
            try {

                val response = RetrofitClient.technicianApi.getInvoice(repairRequestId)

                if (response.isSuccessful) {

                    val invoice = response.body()?.data

                    if (invoice != null) {
                        bindInvoice(invoice)
                    } else {
                        showMessage("Không tìm thấy dữ liệu hóa đơn.")
                    }
                } else {

                    val message =
                        when (response.code()) {
                            401 -> "Phiên đăng nhập không hợp lệ."
                            403 -> "Bạn không có quyền xem hóa đơn."
                            404 -> "Chưa có hóa đơn hoặc không có quyền xem."
                            else -> "Không thể tải hóa đơn (${response.code()})."
                        }

                    showMessage(message)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                showMessage("Không thể kết nối Backend.")
            } catch (e: Exception) {
                showMessage("Không thể đọc dữ liệu hóa đơn.")
            } finally {
                progress.visibility = View.GONE
            }
        }
    }

    // =====================================
    // HIEN THI DU LIEU HOA DON
    // =====================================

    private fun bindInvoice(invoice: TechnicianInvoice) {

        setText(binding.tvInvoiceNumber, "Mã hóa đơn: ${invoice.invoiceNumber}")

        setText(binding.tvInvoiceDate, "Ngày lập: ${formatDate(invoice.issuedAt)}")

        val statusText =
            when {
                !invoice.paidAt.isNullOrBlank() -> "Đã thanh toán"
                invoice.status == 1 -> "Đã phát hành"
                else -> "Mã trạng thái: ${invoice.status}"
            }

        setText(binding.tvInvoiceStatus, "Trạng thái: $statusText")

        setText(binding.tvInvoiceTotal, formatMoney(invoice.totalAmount))

        // API chưa phân loại dịch vụ và linh kiện.
        // Không tự tính hoặc hiển thị số tiền giả.

        setText(binding.tvInvoiceServices, "Chi phí dịch vụ: Chưa phân loại")

        setText(binding.tvInvoiceParts, "Chi phí linh kiện: Chưa phân loại")

        val detailText =
            invoice.details
                .mapIndexed { index, detail ->
                    "${index + 1}. ${detail.description ?: "Hạng mục"}\n" +
                        "Số lượng: ${detail.quantity}\n" +
                        "Đơn giá: ${formatMoney(detail.unitPrice)}\n" +
                        "Thành tiền: ${formatMoney(detail.amount)}"
                }
                .joinToString("\n\n")

        val detailView = binding.tvInvoiceDetailEmpty

        detailView.visibility = View.VISIBLE

        detailView.text = detailText.ifBlank { "Hóa đơn chưa có chi tiết." }
        binding.layoutInvoiceDetails.visibility = View.GONE

        showMessage("Thông tin hóa đơn chính thức.")
    }

    // =====================================
    // HAM HO TRO
    // =====================================

    private fun setText(view: TextView, value: String) {
        view.text = value
    }

    private fun showMessage(message: String) {
        setText(binding.tvInvoiceMessage, message)
    }

    private fun formatMoney(amount: Double): String {
        return amount.toVnd()
    }

    private fun formatDate(value: String?): String {

        if (value.isNullOrBlank()) return "--"

        val parts = value.take(10).split("-")

        return if (parts.size == 3) {
            "${parts[2]}/${parts[1]}/${parts[0]}"
        } else {
            value
        }
    }
}
