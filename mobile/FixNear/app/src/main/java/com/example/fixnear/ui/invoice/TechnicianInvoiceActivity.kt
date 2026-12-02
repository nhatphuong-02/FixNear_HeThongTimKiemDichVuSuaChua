package com.example.fixnear.ui.invoice

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.R
import com.example.fixnear.data.remote.RetrofitClient
import com.example.fixnear.ui.assignment.TechnicianInvoice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import java.io.IOException

class TechnicianInvoiceActivity : AppCompatActivity() {

    private var repairRequestId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_technician_invoice)

        repairRequestId = intent.getIntExtra(
            "repairRequestId", -1
        )

        setupBackButton()
        setupInvoiceScreen()
    }

    private fun setupBackButton() {
        findViewById<TextView>(
            R.id.btnBackInvoice
        ).setOnClickListener {
            finish()
        }
    }

    private fun setupInvoiceScreen() {

        setText(R.id.tvInvoiceNumber, "Mã hóa đơn: --")
        setText(R.id.tvInvoiceDate, "Ngày lập: --")
        setText(R.id.tvInvoiceStatus, "Trạng thái: --")
        setText(R.id.tvInvoiceServices, "Chi phí dịch vụ: --")
        setText(R.id.tvInvoiceParts, "Chi phí linh kiện: --")
        setText(R.id.tvInvoiceTotal, "--")

        findViewById<View>(
            R.id.layoutInvoiceDetails
        ).visibility = View.GONE

        findViewById<View>(
            R.id.tvInvoiceDetailEmpty
        ).visibility = View.GONE

        findViewById<View>(
            R.id.progressInvoice
        ).visibility = View.GONE

        if (repairRequestId <= 0) {

            setText(
                R.id.tvInvoiceRepairId,
                "Mã yêu cầu sửa chữa: --"
            )

            showMessage("Mã yêu cầu sửa chữa không hợp lệ.")
            return
        }

        setText(
            R.id.tvInvoiceRepairId,
            "Mã yêu cầu sửa chữa: #$repairRequestId"
        )

        loadInvoice()
    }

    // =====================================
    // GOI API HOA DON
    // =====================================

    private fun loadInvoice() {

        val progress = findViewById<View>(
            R.id.progressInvoice
        )

        progress.visibility = View.VISIBLE

        showMessage("Đang tải thông tin hóa đơn...")

        lifecycleScope.launch {

            try {

                val response = RetrofitClient.technicianApi
                    .getInvoice(repairRequestId)

                if (response.isSuccessful) {

                    val invoice = response.body()?.data

                    if (invoice != null) {
                        bindInvoice(invoice)
                    } else {
                        showMessage("Không tìm thấy dữ liệu hóa đơn.")
                    }

                } else {

                    val message = when (response.code()) {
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

        setText(
            R.id.tvInvoiceNumber,
            "Mã hóa đơn: ${invoice.invoiceNumber}"
        )

        setText(
            R.id.tvInvoiceDate,
            "Ngày lập: ${formatDate(invoice.issuedAt)}"
        )

        val statusText = when {
            !invoice.paidAt.isNullOrBlank() -> "Đã thanh toán"
            invoice.status == 1 -> "Đã phát hành"
            else -> "Mã trạng thái: ${invoice.status}"
        }

        setText(
            R.id.tvInvoiceStatus,
            "Trạng thái: $statusText"
        )

        setText(
            R.id.tvInvoiceTotal,
            formatMoney(invoice.totalAmount)
        )

        // API chưa phân loại dịch vụ và linh kiện.
        // Không tự tính hoặc hiển thị số tiền giả.

        setText(
            R.id.tvInvoiceServices,
            "Chi phí dịch vụ: Chưa phân loại"
        )

        setText(
            R.id.tvInvoiceParts,
            "Chi phí linh kiện: Chưa phân loại"
        )

        val detailText = invoice.details
            .mapIndexed { index, detail ->

                "${index + 1}. ${detail.description ?: "Hạng mục"}\n" +
                        "Số lượng: ${detail.quantity}\n" +
                        "Đơn giá: ${formatMoney(detail.unitPrice)}\n" +
                        "Thành tiền: ${formatMoney(detail.amount)}"
            }
            .joinToString("\n\n")

        val detailView = findViewById<TextView>(
            R.id.tvInvoiceDetailEmpty
        )

        detailView.visibility = View.VISIBLE

        detailView.text = detailText.ifBlank {
            "Hóa đơn chưa có chi tiết."
        }

        findViewById<View>(
            R.id.layoutInvoiceDetails
        ).visibility = View.GONE

        showMessage("Thông tin hóa đơn chính thức.")
    }

    // =====================================
    // HAM HO TRO
    // =====================================

    private fun setText(id: Int, value: String) {
        findViewById<TextView>(id).text = value
    }

    private fun showMessage(message: String) {
        setText(R.id.tvInvoiceMessage, message)
    }

    private fun formatMoney(amount: Double): String {
        return NumberFormat
            .getNumberInstance(Locale("vi", "VN"))
            .format(amount) + " đ"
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