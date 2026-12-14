package com.example.fixnear.features.shared.operations

import android.view.View
import android.widget.LinearLayout
import com.example.fixnear.R
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.billing.BillingRecord
import com.example.fixnear.data.dto.quote.QuoteReadRecord
import com.example.fixnear.databinding.ItemDocumentLineBinding
import com.example.fixnear.databinding.LayoutDocumentGroupBinding
import com.example.fixnear.databinding.LayoutDocumentSummaryBinding
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

/** Chỉ trình bày snapshot chứng từ; không tính lại hoặc thay đổi giá trị thanh toán. */
internal class DocumentDetailsRenderer(private val screen: FeatureScreen) {
    private val quantities =
        NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).apply {
            maximumFractionDigits = 2
        }

    fun invoice(bill: BillingRecord, parent: LinearLayout) {
        summary(
            parent,
            screen.getString(R.string.document_invoice_title),
            when (bill.status) {
                1 -> "Chờ thanh toán"
                2 -> "Đã thanh toán"
                else -> "Đang cập nhật"
            },
            bill.totalAmount,
            listOf(
                "Phí di chuyển: " + (bill.travelFee?.let { money(it) } ?: "Chưa có thông tin"),
                "Phí nền tảng: " + (bill.platformFee?.let { money(it) } ?: "Chưa có thông tin"),
                bill.issuedAt
                    ?.let {
                        "Ngày phát hành: " +
                            com.example.fixnear.features.customer.repair.RepairUi.date(it)
                    }
                    .orEmpty(),
                bill.paidAt
                    ?.let {
                        "Ngày thanh toán: " +
                            com.example.fixnear.features.customer.repair.RepairUi.date(it)
                    }
                    .orEmpty(),
            ),
        )
        val rows =
            group(
                parent,
                screen.getString(R.string.document_line_items),
                bill.details.orEmpty().size,
            )
        bill.details.orEmpty().forEach { line ->
            addLine(rows, line.description, line.quantity, line.unitPrice, line.amount)
        }
    }

    fun quote(quote: QuoteReadRecord, parent: LinearLayout) {
        summary(
            parent,
            screen.getString(R.string.document_quote_title),
            when (quote.status) {
                1 -> "Bản nháp"
                2 -> "Đã gửi · Chờ phản hồi"
                3 -> "Đã được chấp nhận"
                4 -> "Đã bị từ chối"
                else -> "Đang cập nhật"
            },
            quote.totalAmount + quote.travelFee + quote.platformFee,
            listOf(
                "Loại: " + if (quote.isSupplemental) "Phát sinh" else "Ban đầu",
                "Tiền sửa chữa: " + money(quote.totalAmount),
                "Phí di chuyển: " + money(quote.travelFee),
                "Phí nền tảng: " + money(quote.platformFee),
                "Hạn phản hồi: " +
                    (quote.validUntil?.let {
                        com.example.fixnear.features.customer.repair.RepairUi.date(it)
                    } ?: "Không đặt thời hạn"),
            ),
        )
        val rows = group(parent, screen.getString(R.string.document_line_items), quote.details.size)
        quote.details.forEach { line ->
            val warranty =
                if (line.warrantyDays > 0)
                    "Bảo hành: " + line.warrantyDays + " ngày\n" + line.warrantyTerms.orEmpty()
                else "Không áp dụng bảo hành"
            addLine(
                rows,
                line.itemName ?: line.description.orEmpty(),
                line.quantity,
                line.unitPrice,
                line.amount,
                warranty,
            )
        }
    }

    private fun summary(
        parent: LinearLayout,
        title: String,
        status: String,
        total: BigDecimal,
        metadata: List<String>,
    ) {
        val panel = LayoutDocumentSummaryBinding.inflate(screen.layoutInflater, parent, false)
        panel.documentTitle.text = title
        panel.documentStatus.text = status
        panel.documentTotal.text = money(total)
        panel.documentMetadata.text = metadata.filter { it.isNotBlank() }.joinToString("\n")
        parent.addView(panel.root)
    }

    private fun group(parent: LinearLayout, title: String, count: Int): LinearLayout {
        val panel = LayoutDocumentGroupBinding.inflate(screen.layoutInflater, parent, false)
        panel.documentGroupTitle.text = title + " (" + count + ")"
        val lines = panel.documentGroupLines
        if (count == 0)
            lines.addView(
                screen.label(screen.getString(R.string.document_empty_lines), light = false),
                screen.spaced(),
            )
        parent.addView(panel.root)
        return lines
    }

    private fun addLine(
        parent: LinearLayout,
        title: String,
        quantity: BigDecimal,
        unitPrice: BigDecimal,
        amount: BigDecimal,
        warranty: String = "",
    ) {
        val row = ItemDocumentLineBinding.inflate(screen.layoutInflater, parent, false)
        row.documentLineTitle.text = documentLineTitle(title)
        row.documentLineQuantity.text =
            "Số lượng " + quantities.format(quantity) + " × " + money(unitPrice)
        row.documentLineAmount.text = money(amount)
        row.documentLineWarranty.apply {
            text = warranty
            visibility = if (warranty.isBlank()) View.GONE else View.VISIBLE
        }
        parent.addView(row.root)
    }
}

/** Bỏ tiền tố sinh tự động và placeholder identity; không đổi mô tả nghiệp vụ có ý nghĩa. */
internal fun documentLineTitle(raw: String): String {
    val clean = raw.replace(Regex("^BG-[A-Za-z0-9-]+\\s*[-–:]\\s*"), "").trim()
    return if (
        clean.isBlank() || Regex("^Hạng mục\\s+#?\\d+$", RegexOption.IGNORE_CASE).matches(clean)
    )
        "Hạng mục sửa chữa"
    else clean
}
