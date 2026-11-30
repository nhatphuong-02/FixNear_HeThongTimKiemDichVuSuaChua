package com.example.fixnear.ui.account

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.R
import com.example.fixnear.data.local.SessionManager
import com.example.fixnear.data.remote.RetrofitClient
import com.example.fixnear.ui.assignment.TechnicianShopSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

class TechnicianMyShopsActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager

    private lateinit var adapter: TechnicianMyShopsAdapter

    // =====================================
    // CAC THANH PHAN GIAO DIEN
    // =====================================

    private lateinit var btnBack: View

    private lateinit var btnRefresh: View

    private lateinit var btnRetry: View

    private lateinit var layoutContent: View

    private lateinit var layoutLoading: View

    private lateinit var layoutEmpty: View

    private lateinit var layoutError: View

    private lateinit var tvTotalShops: TextView

    private lateinit var tvTotalPrimaryShops: TextView

    private lateinit var tvError: TextView

    private lateinit var rvMyShops: RecyclerView

    // =====================================
    // DU LIEU
    // =====================================

    private var isLoading = false

    private var currentShops:
            List<TechnicianShopSummary> = emptyList()

    // =====================================
    // ON CREATE
    // =====================================

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContentView(
            R.layout.activity_technician_my_shops
        )

        sessionManager = SessionManager(this)

        if (!sessionManager.isLoggedIn() ||
            sessionManager.getRoleType() != 3
        ) {

            finish()

            return
        }

        setupViews()

        setupRecyclerView()

        setupEvents()

        loadMyShops()
    }

    // =====================================
    // ANH XA GIAO DIEN
    // =====================================

    private fun setupViews() {

        btnBack = findViewById(
            R.id.btnBackMyShops
        )

        btnRefresh = findViewById(
            R.id.btnRefreshMyShops
        )

        btnRetry = findViewById(
            R.id.btnRetryMyShops
        )

        layoutContent = findViewById(
            R.id.layoutMyShopsContent
        )

        layoutLoading = findViewById(
            R.id.layoutMyShopsLoading
        )

        layoutEmpty = findViewById(
            R.id.layoutMyShopsEmpty
        )

        layoutError = findViewById(
            R.id.layoutMyShopsError
        )

        tvTotalShops = findViewById(
            R.id.tvTotalMyShops
        )

        tvTotalPrimaryShops = findViewById(
            R.id.tvTotalPrimaryShops
        )

        tvError = findViewById(
            R.id.tvMyShopsError
        )

        rvMyShops = findViewById(
            R.id.rvMyShops
        )
    }

    // =====================================
    // KHOI TAO RECYCLERVIEW
    // =====================================

    private fun setupRecyclerView() {

        adapter = TechnicianMyShopsAdapter(

            onContactClick = { shop ->

                contactShop(shop)
            }
        )

        rvMyShops.layoutManager =
            LinearLayoutManager(this)

        rvMyShops.adapter = adapter
    }

    // =====================================
    // SU KIEN GIAO DIEN
    // =====================================

    private fun setupEvents() {

        btnBack.setOnClickListener {

            finish()
        }

        btnRefresh.setOnClickListener {

            loadMyShops()
        }

        btnRetry.setOnClickListener {

            loadMyShops()
        }
    }

    // =====================================
    // TAI DANH SACH CUA HANG
    // =====================================

    private fun loadMyShops() {

        // Ngan goi API lien tuc
        if (isLoading) return

        isLoading = true

        showLoading()

        lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.technicianApi
                        .getMyShops()

                val shops =
                    response.body()?.data

                if (response.isSuccessful &&
                    shops != null
                ) {

                    // Uu tien cua hang chinh
                    currentShops = shops.sortedWith(

                        compareByDescending<
                                TechnicianShopSummary> {
                            it.isPrimary
                        }.thenBy {
                            it.shopName
                        }
                    )

                    bindMyShops(currentShops)

                    showContent(
                        currentShops.isEmpty()
                    )

                } else {

                    currentShops = emptyList()

                    adapter.submitList(emptyList())

                    showError(
                        getErrorMessage(

                            response.errorBody()?.string(),

                            "Không thể tải danh sách cửa hàng."
                        )
                    )
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                currentShops = emptyList()

                adapter.submitList(emptyList())

                showError(
                    "Không thể kết nối đến máy chủ. " +
                            "Vui lòng thử lại."
                )

            } finally {

                isLoading = false

                btnRefresh.isEnabled = true

                btnRetry.isEnabled = true
            }
        }
    }

    // =====================================
    // HIEN THI DANH SACH VA THONG KE
    // =====================================

    private fun bindMyShops(
        shops: List<TechnicianShopSummary>
    ) {

        val totalShops = shops.size

        val totalPrimaryShops =
            shops.count {
                it.isPrimary
            }

        tvTotalShops.text =
            totalShops.toString()

        tvTotalPrimaryShops.text =
            totalPrimaryShops.toString()

        adapter.submitList(shops)
    }

    // =====================================
    // LIEN HE CUA HANG
    // =====================================

    private fun contactShop(
        shop: TechnicianShopSummary
    ) {

        val phone =
            shop.phone?.trim().orEmpty()

        if (phone.isBlank()) {

            showMessage(
                "Cửa hàng chưa cập nhật số điện thoại."
            )

            return
        }

        try {

            val intent = Intent(

                Intent.ACTION_DIAL,

                Uri.fromParts(
                    "tel",
                    phone,
                    null
                )
            )

            startActivity(intent)

        } catch (e: ActivityNotFoundException) {

            showMessage(
                "Thiết bị không hỗ trợ ứng dụng gọi điện."
            )

        } catch (e: Exception) {

            showMessage(
                "Không thể mở trình quay số."
            )
        }
    }

    // =====================================
    // TRANG THAI DANG TAI
    // =====================================

    private fun showLoading() {

        layoutLoading.visibility =
            View.VISIBLE

        layoutContent.visibility =
            View.GONE

        layoutEmpty.visibility =
            View.GONE

        layoutError.visibility =
            View.GONE

        btnRefresh.isEnabled =
            false

        btnRetry.isEnabled =
            false
    }

    // =====================================
    // TRANG THAI TAI THANH CONG
    // =====================================

    private fun showContent(
        isEmpty: Boolean
    ) {

        layoutLoading.visibility =
            View.GONE

        layoutError.visibility =
            View.GONE

        layoutContent.visibility =
            View.VISIBLE

        layoutEmpty.visibility =
            if (isEmpty) {

                View.VISIBLE

            } else {

                View.GONE
            }

        rvMyShops.visibility =
            if (isEmpty) {

                View.GONE

            } else {

                View.VISIBLE
            }
    }

    // =====================================
    // TRANG THAI LOI
    // =====================================

    private fun showError(
        message: String
    ) {

        layoutLoading.visibility =
            View.GONE

        layoutContent.visibility =
            View.GONE

        layoutEmpty.visibility =
            View.GONE

        layoutError.visibility =
            View.VISIBLE

        tvError.text = message
    }

    // =====================================
    // DOC THONG BAO LOI BACKEND
    // =====================================

    private fun getErrorMessage(

        errorBody: String?,

        defaultMessage: String

    ): String {

        if (errorBody.isNullOrBlank()) {

            return defaultMessage
        }

        return try {

            val json = JSONObject(errorBody)

            json.optString(

                "message",

                defaultMessage

            ).ifBlank {

                defaultMessage
            }

        } catch (_: Exception) {

            defaultMessage
        }
    }

    // =====================================
    // HIEN THI THONG BAO
    // =====================================

    private fun showMessage(
        message: String
    ) {

        Toast.makeText(

            this,

            message,

            Toast.LENGTH_SHORT

        ).show()
    }
}