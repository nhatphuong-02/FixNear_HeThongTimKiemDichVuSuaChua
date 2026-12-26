package com.example.fixnear.features.technician.repair

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.R
import com.example.fixnear.core.constants.repair.AssignStatus
import com.example.fixnear.core.constants.repair.RepairStatus
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.data.dto.repair.CompleteRequest
import com.example.fixnear.data.dto.repair.PartUsageRequest
import com.example.fixnear.data.dto.repair.TechnicianApprovedPart
import com.example.fixnear.data.dto.repair.TechnicianPartUsage
import com.example.fixnear.databinding.ActivityTechnicianRepairProgressBinding
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class RepairProgressActivity : AppCompatActivity() {

    // Binding thuộc vòng đời Activity; không giữ view trong singleton.
    private lateinit var binding: ActivityTechnicianRepairProgressBinding
    private val partUsageAdapter = TechnicianPartUsageAdapter()

    private var isStartingRepair = false
    private var statusLoadVersion = 0
    private var partsLoadVersion = 0
    private var isRecordingPart = false
    private var isCompletingRepair = false
    private var canCompleteRepair = false
    private var canRecordPart = false
    private var repairParts: List<TechnicianApprovedPart> = emptyList()

    private var isPartHistoryLoading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityTechnicianRepairProgressBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.repairPartHistory.layoutPartHistoryItems.apply {
            layoutManager =
                androidx.recyclerview.widget.LinearLayoutManager(this@RepairProgressActivity)
            adapter = partUsageAdapter
        }
        setPartInputsEnabled(false)
        setCompletionFieldsEnabled(false)

        // Nút quay lại
        binding.btnBackRepair.setOnClickListener { finish() }

        // Nhận mã yêu cầu sửa chữa
        val repairRequestId = intent.getIntExtra("repairRequestId", -1)

        val tvRequestId = binding.tvRepairRequestId

        val tvStatus = binding.tvRepairStatus

        val tvMessage = binding.tvRepairMessage

        // Chưa bật nút khi chưa kiểm tra Backend
        binding.btnStartRepair.isEnabled = false
        binding.btnRetryRepairStatus.setOnClickListener {
            if (repairRequestId > 0) {
                loadRepairStatus(repairRequestId)
            }
        }
        binding.btnStartRepair.setOnClickListener {
            if (repairRequestId > 0) {
                startRepair(repairRequestId)
            }
        }
        binding.repairParts.btnRecordRepairPart.setOnClickListener {
            if (repairRequestId > 0) {
                recordRepairPart(repairRequestId)
            }
        }
        binding.repairCompletion.btnCompleteRepair.setOnClickListener {
            if (
                repairRequestId > 0 &&
                    canCompleteRepair &&
                    !isCompletingRepair &&
                    !isRecordingPart &&
                    !isStartingRepair
            ) {
                com.example.fixnear.core.ui.CreamDialogs.builder(this)
                    .setTitle("Xác nhận hoàn tất")
                    .setMessage(
                        "Bạn đã sửa chữa xong và muốn " + "xác nhận hoàn tất công việc này?"
                    )
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Hoàn tất") { _, _ -> completeRepair(repairRequestId) }
                    .show()
            }
        }
        binding.repairPartHistory.btnRefreshPartHistory.setOnClickListener {
            if (
                repairRequestId > 0 &&
                    !isStartingRepair &&
                    !isRecordingPart &&
                    !isCompletingRepair &&
                    !isPartHistoryLoading
            ) {
                loadRepairStatus(repairRequestId)
            }
        }
        binding.repairParts.spinnerRepairPart.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {

                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long,
                ) {
                    showSelectedPartInfo()
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {
                    showSelectedPartInfo()
                }
            }
        if (repairRequestId <= 0) {
            tvRequestId.text = "Mã yêu cầu: --"
            tvStatus.text = "Trạng thái: Không xác định"
            tvMessage.text = "Không có mã yêu cầu hợp lệ"
        } else {
            tvRequestId.text = "Mã yêu cầu: #$repairRequestId"
            tvStatus.text = "Trạng thái: Chưa tải"
            tvMessage.text = "Đang kiểm tra trạng thái công việc..."
            loadRepairStatus(repairRequestId)
        }
    }

    private fun startRepair(repairRequestId: Int) {

        val btnStart = binding.btnStartRepair
        val tvStatus = binding.tvRepairStatus
        val tvMessage = binding.tvRepairMessage
        val progress = binding.progressRepair

        if (isStartingRepair || repairRequestId <= 0 || !btnStart.isEnabled) return

        isStartingRepair = true
        statusLoadVersion++
        btnStart.isEnabled = false
        canRecordPart = false
        binding.repairParts.btnRecordRepairPart.isEnabled = false
        progress.visibility = View.VISIBLE
        tvMessage.text = "Đang bắt đầu sửa chữa..."

        lifecycleScope.launch {
            var shouldRefresh = false

            try {
                val response = RetrofitClient.technicianApi.startRepair(repairRequestId)

                if (response.isSuccessful) {
                    tvStatus.text = "Trạng thái: Đang sửa chữa"
                    tvMessage.text = "Bắt đầu sửa chữa thành công"
                    shouldRefresh = true
                } else {
                    tvMessage.text =
                        when (response.code()) {
                            400 -> "Yêu cầu không hợp lệ"
                            401 -> "Phiên đăng nhập đã hết hạn"
                            403 -> "Bạn không có quyền sửa chữa công việc này"
                            404 -> "Không tìm thấy yêu cầu sửa chữa"
                            409 -> "Chưa đủ điều kiện bắt đầu sửa chữa"
                            else -> "Không thể bắt đầu sửa chữa (${response.code()})"
                        }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {

                tvMessage.text =
                    "Không xác nhận được kết quả. " + "Hãy kiểm tra trạng thái trước khi thử lại."
            } finally {
                isStartingRepair = false
                progress.visibility = View.GONE

                if (shouldRefresh && !isFinishing && !isDestroyed) {
                    loadRepairStatus(repairRequestId)
                }
            }
        }
    }

    private fun recordRepairPart(repairRequestId: Int) {

        if (
            repairRequestId <= 0 ||
                isRecordingPart ||
                isStartingRepair ||
                isCompletingRepair ||
                !canRecordPart
        )
            return

        val spinner = binding.repairParts.spinnerRepairPart

        val edtQuantity = binding.repairParts.edtRepairPartQuantity

        val edtNote = binding.repairParts.edtRepairPartNote

        val btnRecord = binding.repairParts.btnRecordRepairPart

        val message = binding.tvRepairMessage

        val progress = binding.progressRepair

        val part = repairParts.getOrNull(spinner.selectedItemPosition)

        if (part == null || part.repairPartId <= 0) {
            message.text = "Vui lòng chọn linh kiện hợp lệ"
            return
        }

        val quantity = edtQuantity.text.toString().trim().replace(',', '.').toBigDecimalOrNull()

        if (
            quantity == null ||
                quantity < BigDecimal("0.01") ||
                quantity > BigDecimal("999999") ||
                quantity.stripTrailingZeros().scale() > 2
        ) {
            edtQuantity.error = "Nhập số lượng từ 0.01 đến 999999, tối đa 2 số thập phân"
            edtQuantity.requestFocus()
            return
        }
        if (isPartHistoryLoading) return

        val remainingQuantity = BigDecimal.valueOf(part.remainingQuantity)

        if (quantity > remainingQuantity) {

            edtQuantity.error =
                "Chỉ còn được sử dụng " +
                    formatPartNumber(part.remainingQuantity) +
                    " ${part.unit.orEmpty()}"

            edtQuantity.requestFocus()

            return
        }
        val note = edtNote.text.toString().trim()

        if (note.length > 500) {
            edtNote.error = "Ghi chú tối đa 500 ký tự"
            return
        }

        val request =
            PartUsageRequest(
                repairRequestId = repairRequestId,
                repairPartId = part.repairPartId,
                quantity = quantity.toDouble(),
                note = note.ifEmpty { null },
            )

        isRecordingPart = true
        statusLoadVersion++
        setPartInputsEnabled(false)
        binding.repairCompletion.btnCompleteRepair.isEnabled = false
        btnRecord.isEnabled = false
        spinner.isEnabled = false
        progress.visibility = View.VISIBLE
        message.text = "Đang ghi nhận linh kiện..."

        lifecycleScope.launch {
            var resultUncertain = false
            var shouldReloadParts = false

            try {
                val response = RetrofitClient.technicianApi.recordPart(repairRequestId, request)

                if (response.isSuccessful) {

                    val usageId = response.body()?.repairPartUsageId

                    message.text =
                        if (usageId != null && usageId > 0) {
                            "Đã ghi nhận linh kiện thành công (#$usageId)"
                        } else {
                            "Đã ghi nhận linh kiện thành công"
                        }

                    edtQuantity.text.clear()
                    edtNote.text.clear()
                    shouldReloadParts = true
                } else {
                    shouldReloadParts = true
                    message.text =
                        when (response.code()) {
                            400 -> "Số lượng hoặc ghi chú không hợp lệ"
                            401 -> "Phiên đăng nhập đã hết hạn"
                            403 -> "Bạn không có quyền ghi nhận linh kiện"
                            404 -> "Không tìm thấy công việc hoặc linh kiện"
                            409 ->
                                "Linh kiện chưa được duyệt, vượt số lượng được duyệt hoặc công việc chưa ở trạng thái sửa chữa"
                            else -> "Ghi nhận thất bại (${response.code()})"
                        }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {

                resultUncertain = true

                message.text =
                    "Không xác nhận được kết quả lưu. " + "Hãy kiểm tra trước khi thử ghi nhận lại."
            } finally {

                isRecordingPart = false

                progress.visibility = View.GONE

                if (!isFinishing && !isDestroyed) {

                    if (shouldReloadParts || resultUncertain) {

                        // Khong dung so luong cu de ghi nhan tiep
                        loadRepairStatus(repairRequestId)
                    } else {

                        val enabled =
                            canRecordPart &&
                                repairParts.isNotEmpty() &&
                                !isPartHistoryLoading &&
                                !isCompletingRepair &&
                                !isStartingRepair

                        setPartInputsEnabled(enabled)

                        spinner.isEnabled = enabled

                        btnRecord.isEnabled = enabled
                        binding.repairCompletion.btnCompleteRepair.isEnabled =
                            canCompleteRepair && !isCompletingRepair && !isStartingRepair
                    }
                }
            }
        }
    }

    private fun completeRepair(repairRequestId: Int) {

        if (
            repairRequestId <= 0 ||
                !canCompleteRepair ||
                isCompletingRepair ||
                isRecordingPart ||
                isStartingRepair
        )
            return

        val edtResult = binding.repairCompletion.edtRepairResult

        val edtWork = binding.repairCompletion.edtRepairWorkDescription

        val edtRecommendation = binding.repairCompletion.edtRepairRecommendation

        val btnComplete = binding.repairCompletion.btnCompleteRepair

        val btnRecord = binding.repairParts.btnRecordRepairPart

        val spinner = binding.repairParts.spinnerRepairPart

        val progress = binding.progressRepair

        val message = binding.repairCompletion.tvCompleteRepairMessage

        val result = edtResult.text.toString().trim()
        val work = edtWork.text.toString().trim()
        val recommendation = edtRecommendation.text.toString().trim()

        if (result.isBlank() || result.length > 1000) {
            edtResult.error = "Kết quả sửa chữa bắt buộc, tối đa 1000 ký tự"
            edtResult.requestFocus()
            return
        }

        if (work.length > 2000) {
            edtWork.error = "Tối đa 2000 ký tự"
            edtWork.requestFocus()
            return
        }

        if (recommendation.length > 1000) {
            edtRecommendation.error = "Tối đa 1000 ký tự"
            edtRecommendation.requestFocus()
            return
        }

        val request =
            CompleteRequest(
                result = result,
                workDescription = work.ifEmpty { null },
                recommendation = recommendation.ifEmpty { null },
            )

        isCompletingRepair = true
        statusLoadVersion++
        setPartInputsEnabled(false)
        setCompletionFieldsEnabled(false)
        btnComplete.isEnabled = false
        btnRecord.isEnabled = false
        spinner.isEnabled = false
        progress.visibility = View.VISIBLE
        message.text = "Đang xác nhận hoàn tất..."

        lifecycleScope.launch {
            var allowRetry = false
            var completedSuccessfully = false
            try {
                val response = RetrofitClient.technicianApi.complete(repairRequestId, request)

                if (response.isSuccessful) {

                    canCompleteRepair = false
                    canRecordPart = false
                    binding.tvRepairStatus.text = "Trạng thái: Hoàn thành"
                    binding.btnStartRepair.isEnabled = false

                    message.text = "Hoàn tất sửa chữa thành công"
                    binding.tvRepairMessage.text = "Công việc đã hoàn thành"

                    // Chỉ cập nhật trạng thái sau khi API thành công
                    setResult(RESULT_OK)
                    completedSuccessfully = true
                } else {

                    message.text =
                        when (response.code()) {
                            400 -> "Thông tin hoàn tất không hợp lệ"
                            401 -> "Phiên đăng nhập đã hết hạn"
                            403 -> "Bạn không có quyền hoàn tất"
                            404 -> "Không tìm thấy công việc"
                            409 ->
                                "Công việc chưa đủ điều kiện hoàn tất. " +
                                    "Hãy kiểm tra báo giá và trạng thái."
                            else -> "Hoàn tất thất bại (${response.code()})"
                        }

                    // Chỉ cho thử lại trực tiếp nếu Backend báo lỗi dữ liệu
                    allowRetry = response.code() == 400
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {

                message.text =
                    "Chưa xác nhận được kết quả. " +
                        "Hãy mở lại công việc để kiểm tra " +
                        "trước khi thử lần nữa."
            } finally {

                isCompletingRepair = false
                progress.visibility = View.GONE

                if (!isFinishing && !isDestroyed) {
                    setPartInputsEnabled(
                        canRecordPart &&
                            repairParts.isNotEmpty() &&
                            allowRetry &&
                            !isRecordingPart &&
                            !isStartingRepair
                    )
                    setCompletionFieldsEnabled(canCompleteRepair && allowRetry)
                    btnComplete.isEnabled = canCompleteRepair && allowRetry

                    btnRecord.isEnabled = canRecordPart && allowRetry && repairParts.isNotEmpty()

                    spinner.isEnabled = canRecordPart && allowRetry && repairParts.isNotEmpty()
                    if (completedSuccessfully) {
                        loadRepairStatus(repairRequestId)
                    }
                }
            }
        }
    }

    private fun setPartInputsEnabled(enabled: Boolean) {
        binding.repairParts.edtRepairPartQuantity.isEnabled = enabled
        binding.repairParts.edtRepairPartNote.isEnabled = enabled
    }

    private fun loadPartUsage(repairRequestId: Int) {

        val requestVersion = ++partsLoadVersion

        val spinner = binding.repairParts.spinnerRepairPart

        val btnRecord = binding.repairParts.btnRecordRepairPart

        val btnRefresh = binding.repairPartHistory.btnRefreshPartHistory

        val progress = binding.repairPartHistory.progressPartHistory

        val tvState = binding.repairPartHistory.tvPartHistoryState

        val tvInfo = binding.repairParts.tvApprovedPartInfo

        val tvTotal = binding.repairPartHistory.tvPartHistoryTotal

        val container = binding.repairPartHistory.layoutPartHistoryItems

        isPartHistoryLoading = true

        repairParts = emptyList()

        spinner.adapter = null
        spinner.isEnabled = false

        btnRecord.isEnabled = false
        btnRefresh.isEnabled = false

        setPartInputsEnabled(false)

        partUsageAdapter.submitList(emptyList())

        tvTotal.text = "Tổng giá trị linh kiện: --"

        tvInfo.text = "Đang tải linh kiện được duyệt..."

        tvState.visibility = View.VISIBLE

        tvState.text = "Đang tải lịch sử linh kiện..."

        progress.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {

                val response = RetrofitClient.technicianApi.getPartUsages(repairRequestId)

                if (requestVersion != partsLoadVersion) {
                    return@launch
                }

                if (!response.isSuccessful) {

                    tvState.text = "Không tải được linh kiện " + "(HTTP ${response.code()})."

                    tvInfo.text = "Chưa xác minh được linh kiện."

                    return@launch
                }

                val result = response.body()

                if (result == null) {

                    tvState.text = "Dữ liệu linh kiện không hợp lệ."

                    tvInfo.text = "Không xác định được linh kiện."

                    return@launch
                }

                // HIEN THI LICH SU

                renderPartHistory(result.data)

                tvTotal.text =
                    "Tổng giá trị linh kiện: " + "${formatPartNumber(result.totalUsedAmount)} đ"

                tvState.visibility =
                    if (result.data.isEmpty()) {
                        View.VISIBLE
                    } else {
                        View.GONE
                    }

                tvState.text = "Chưa ghi nhận linh kiện nào."

                // CHI LAY LINH KIEN DU DIEU KIEN

                repairParts =
                    result.approvedParts
                        .filter {
                            it.canRecord &&
                                it.isActive &&
                                !it.hasPriceConflict &&
                                it.remainingQuantity > 0
                        }
                        .distinctBy { it.repairPartId }

                if (!canRecordPart) {

                    tvInfo.text = "Chỉ được ghi nhận khi đang sửa chữa."

                    return@launch
                }

                if (repairParts.isEmpty()) {

                    tvInfo.text = "Không còn linh kiện đủ điều kiện ghi nhận."

                    return@launch
                }

                val names =
                    repairParts.map {
                        "${it.partName} • Còn " +
                            formatPartNumber(it.remainingQuantity) +
                            " ${it.unit.orEmpty()}"
                    }

                val adapter =
                    ArrayAdapter(
                            this@RepairProgressActivity,
                            R.layout.item_technician_part_choice,
                            names,
                        )
                        .apply { setDropDownViewResource(R.layout.item_technician_part_choice) }

                spinner.adapter = adapter

                isPartHistoryLoading = false

                showSelectedPartInfo()
            } catch (e: CancellationException) {

                throw e
            } catch (_: Exception) {

                if (requestVersion == partsLoadVersion) {

                    tvState.text = "Không thể tải lịch sử. Vui lòng thử lại."

                    tvInfo.text = "Chưa xác minh được linh kiện."
                }
            } finally {

                if (requestVersion == partsLoadVersion) {

                    isPartHistoryLoading = false

                    progress.visibility = View.GONE

                    btnRefresh.isEnabled = true

                    val enabled =
                        canRecordPart &&
                            repairParts.isNotEmpty() &&
                            !isRecordingPart &&
                            !isCompletingRepair &&
                            !isStartingRepair

                    spinner.isEnabled = enabled

                    btnRecord.isEnabled = enabled

                    setPartInputsEnabled(enabled)
                }
            }
        }
    }

    private fun showSelectedPartInfo() {

        val spinner = binding.repairParts.spinnerRepairPart

        val tvInfo = binding.repairParts.tvApprovedPartInfo

        if (isPartHistoryLoading || !canRecordPart) return

        val part = repairParts.getOrNull(spinner.selectedItemPosition) ?: return

        val unit = part.unit.orEmpty()

        val price = part.unitPrice?.let { "${formatPartNumber(it)} đ" } ?: "Không xác định"

        tvInfo.text = buildString {
            append("Được duyệt: ")
            append(formatPartNumber(part.approvedQuantity))
            append(" $unit\n")

            append("Đã sử dụng: ")
            append(formatPartNumber(part.usedQuantity))
            append(" $unit\n")

            append("Còn lại: ")
            append(formatPartNumber(part.remainingQuantity))
            append(" $unit\n")

            append("Đơn giá: $price")
        }
    }

    private fun renderPartHistory(usages: List<TechnicianPartUsage>) {
        val items = usages.distinctBy { it.repairPartUsageId }
        partUsageAdapter.submitList(items)
        // Giới hạn vùng lịch sử để RecyclerView có thể tái sử dụng hàng, không inflate toàn bộ.
        binding.repairPartHistory.layoutPartHistoryItems.apply {
            visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
            layoutParams =
                layoutParams.apply {
                    height =
                        (minOf(items.size * 210, 420) * resources.displayMetrics.density).toInt()
                }
        }
    }

    private fun formatPartNumber(value: Double): String {

        return NumberFormat.getNumberInstance(Locale("vi", "VN"))
            .apply { maximumFractionDigits = 2 }
            .format(value)
    }

    private fun setCompletionFieldsEnabled(enabled: Boolean) {
        binding.repairCompletion.edtRepairResult.isEnabled = enabled
        binding.repairCompletion.edtRepairWorkDescription.isEnabled = enabled
        binding.repairCompletion.edtRepairRecommendation.isEnabled = enabled
    }

    override fun onRestart() {
        super.onRestart()

        val repairRequestId = intent.getIntExtra("repairRequestId", -1)

        if (
            repairRequestId > 0 &&
                !isFinishing &&
                !isStartingRepair &&
                !isRecordingPart &&
                !isCompletingRepair
        ) {
            loadRepairStatus(repairRequestId)
        }
    }

    private fun loadRepairStatus(repairRequestId: Int) {
        if (isStartingRepair || isRecordingPart || isCompletingRepair) return

        val requestVersion = ++statusLoadVersion
        partsLoadVersion++
        isPartHistoryLoading = false
        binding.repairPartHistory.progressPartHistory.visibility = View.GONE
        binding.repairPartHistory.btnRefreshPartHistory.isEnabled = true
        partUsageAdapter.submitList(emptyList())
        binding.repairPartHistory.tvPartHistoryTotal.text = "Tổng giá trị linh kiện: --"
        binding.repairPartHistory.tvPartHistoryState.apply {
            visibility = View.VISIBLE

            text = "Chưa xác minh được trạng thái công việc."
        }

        canRecordPart = false
        canCompleteRepair = false

        repairParts = emptyList()
        binding.repairParts.tvApprovedPartInfo.text = "Đang xác minh thông tin linh kiện..."
        binding.repairParts.spinnerRepairPart.adapter = null
        binding.repairParts.btnRecordRepairPart.isEnabled = false
        binding.repairParts.spinnerRepairPart.isEnabled = false
        val tvStatus = binding.tvRepairStatus
        val tvMessage = binding.tvRepairMessage
        val btnStart = binding.btnStartRepair
        val progress = binding.progressRepair
        val btnRetry = binding.btnRetryRepairStatus
        btnStart.isEnabled = false
        setPartInputsEnabled(false)
        setCompletionFieldsEnabled(false)
        canCompleteRepair = false
        binding.repairCompletion.btnCompleteRepair.isEnabled = false
        progress.visibility = View.VISIBLE
        btnRetry.visibility = View.GONE
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.technicianApi.getAssignments()
                if (requestVersion != statusLoadVersion) {
                    return@launch
                }

                if (!response.isSuccessful) {
                    tvStatus.text = "Trạng thái: Chưa tải được"
                    tvMessage.text = "Không tải được công việc (${response.code()})"
                    btnRetry.visibility = View.VISIBLE
                    return@launch
                }

                val assignment =
                    response.body()?.data?.firstOrNull {
                        it.repairRequestId == repairRequestId &&
                            it.assignmentStatus == AssignStatus.ACCEPTED
                    }

                if (assignment == null) {
                    tvStatus.text = "Trạng thái: Không xác định"
                    tvMessage.text = "Không tìm thấy công việc đã nhận tương ứng"
                    btnRetry.visibility = View.VISIBLE
                    return@launch
                }

                val status = assignment.repairStatus
                setCompletionFieldsEnabled(status == RepairStatus.REPAIRING && !isCompletingRepair)
                canCompleteRepair = status == RepairStatus.REPAIRING
                binding.repairCompletion.btnCompleteRepair.isEnabled =
                    canCompleteRepair && !isCompletingRepair
                binding.repairCompletion.tvCompleteRepairMessage.text =
                    when (status) {
                        RepairStatus.REPAIRING -> "Nhập kết quả sửa chữa để hoàn tất"

                        RepairStatus.COMPLETED -> "Công việc đã hoàn thành"

                        else -> "Chỉ có thể hoàn tất khi đang sửa chữa"
                    }
                canRecordPart = status == RepairStatus.REPAIRING

                // Doc lich su o moi trang thai cong viec
                loadPartUsage(repairRequestId)

                val statusText =
                    when (status) {
                        4 -> "Đã phân công"
                        5 -> "Đang khảo sát"
                        6 -> "Đã báo giá"
                        7 -> "Đã duyệt báo giá"
                        8 -> "Đang sửa chữa"
                        9 -> "Hoàn thành"
                        10 -> "Đã thanh toán"
                        else -> "Trạng thái #$status"
                    }

                val stage = when (status) {
                    2, 4 -> "Mới tiếp nhận"
                    5, 6, 7, 8 -> "Đang xử lý"
                    9, 10 -> "Hoàn thành"
                    else -> "Trạng thái khác"
                }

                tvStatus.text = "Trạng thái: $stage - $statusText"

                btnRetry.text = "Cập nhật trạng thái"
                btnRetry.visibility = View.VISIBLE

                btnStart.isEnabled = status == RepairStatus.QUOTE_APPROVED

                tvMessage.text =
                    when (status) {
                        RepairStatus.QUOTE_APPROVED ->
                            "Có thể bắt đầu sửa chữa nếu Backend xác nhận đủ điều kiện"

                        RepairStatus.REPAIRING -> "Công việc đang trong quá trình sửa chữa"

                        RepairStatus.COMPLETED,
                        10 -> "Công việc đã hoàn thành"

                        else -> "Chưa đủ điều kiện bắt đầu sửa chữa"
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (requestVersion != statusLoadVersion) {
                    return@launch
                }
                tvStatus.text = "Trạng thái: Lỗi kết nối"
                tvMessage.text = "Không thể kết nối Backend. Vui lòng thử lại."
                btnRetry.visibility = View.VISIBLE
            } finally {
                if (
                    requestVersion == statusLoadVersion &&
                        !isStartingRepair &&
                        !isRecordingPart &&
                        !isCompletingRepair
                ) {
                    progress.visibility = View.GONE
                }
            }
        }
    }
}
