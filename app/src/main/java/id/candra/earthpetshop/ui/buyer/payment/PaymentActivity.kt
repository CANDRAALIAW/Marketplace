package id.candra.earthpetshop.ui.buyer.payment
import id.candra.earthpetshop.R
import id.candra.earthpetshop.util.*

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.databinding.ActivityPaymentBinding
import kotlinx.coroutines.launch

class PaymentActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPaymentBinding
    private var orderId: Int = 0
    private var paymentId: Int = 0
    private var pollingJob: kotlinx.coroutines.Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPaymentBinding.inflate(layoutInflater)
        setContentView(binding.root)

        RetrofitClient.init(TokenManager(this))

        orderId = intent.getIntExtra("order_id", 0)

        loadPaymentData()

        binding.btnPay.setOnClickListener { confirmPayment() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                showExitConfirmationDialog()
            }
        })
    }

    private fun loadPaymentData() {
        lifecycleScope.launch {
            try {
                binding.progressBar.visibility = View.VISIBLE
                binding.contentLayout.visibility = View.GONE
                binding.btnPay.isEnabled = false

                val orderResponse = RetrofitClient.getApiService().getOrder(orderId)

                if (orderResponse.isSuccessful && orderResponse.body()?.success == true) {
                    val order = orderResponse.body()!!.data!!

                    // Validasi: order harus masih 'pending'
                    if (order.status != "pending") {
                        Toast.makeText(this@PaymentActivity, "Pesanan ini sudah ${order.status.toStatusLabel()}", Toast.LENGTH_SHORT).show()
                        finish()
                        return@launch
                    }

                    binding.tvOrderCode.text   = "Pesanan #${order.orderCode}"
                    binding.tvTotalAmount.text = (order.totalHarga + order.ongkir).toRupiah()
                    binding.tvPaymentStatus.text = "Status: MENUNGGU PEMBAYARAN"

                    // Auto-create payment record dengan metode 'barcode'
                    val paymentResponse = RetrofitClient.getApiService().createPayment(
                        mapOf("order_id" to orderId as Any, "payment_method" to "barcode" as Any)
                    )
                    if (paymentResponse.isSuccessful && paymentResponse.body()?.success == true) {
                        val paymentInit = paymentResponse.body()!!.data!!
                        paymentId = paymentInit.paymentId
                        val qrisUrl = paymentInit.paymentUrl
                        if (!qrisUrl.isNullOrEmpty()) {
                            com.bumptech.glide.Glide.with(this@PaymentActivity)
                                .load(qrisUrl)
                                .placeholder(R.drawable.ic_placeholder)
                                .error(R.drawable.ic_placeholder)
                                .fitCenter()
                                .into(binding.imgQrisBarcode)
                        } else {
                            binding.imgQrisBarcode.setImageResource(R.drawable.ic_placeholder)
                        }
                    } else {
                        binding.imgQrisBarcode.setImageResource(R.drawable.ic_placeholder)
                    }

                    binding.progressBar.visibility = View.GONE
                    binding.contentLayout.visibility = View.VISIBLE
                    binding.btnPay.isEnabled = true

                    startPaymentStatusPolling()

                } else {
                    Toast.makeText(this@PaymentActivity, "Gagal memuat data pesanan", Toast.LENGTH_SHORT).show()
                    finish()
                }
            } catch (e: Exception) {
                Toast.makeText(this@PaymentActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun startPaymentStatusPolling() {
        pollingJob?.cancel()
        pollingJob = lifecycleScope.launch {
            while (true) {
                kotlinx.coroutines.delay(4000)
                try {
                    val response = RetrofitClient.getApiService().getPaymentStatus(orderId)
                    if (response.isSuccessful && response.body()?.success == true) {
                        val data = response.body()!!.data!!
                        val orderStatus = data["order_status"] as? String ?: "pending"
                        val paymentStatus = data["payment_status"] as? String ?: "pending"

                        if (orderStatus == "dibayar" || paymentStatus == "berhasil") {
                            Toast.makeText(this@PaymentActivity, "✅ Pembayaran Berhasil! Pesanan Anda sedang diproses.", Toast.LENGTH_LONG).show()
                            val resultIntent = Intent().apply {
                                putExtra("order_id", orderId)
                            }
                            setResult(RESULT_OK, resultIntent)
                            finish()
                            break
                        }
                    }
                } catch (e: Exception) {
                    // Ignore exceptions during background polling
                }
            }
        }
    }

    private fun confirmPayment() {
        lifecycleScope.launch {
            try {
                binding.btnPay.isEnabled = false
                binding.btnPay.text = "Memverifikasi..."

                val response = RetrofitClient.getApiService().getPaymentStatus(orderId)

                if (response.isSuccessful && response.body()?.success == true) {
                    val data = response.body()!!.data!!
                    val orderStatus = data["order_status"] as? String ?: "pending"
                    val paymentStatus = data["payment_status"] as? String ?: "pending"

                    if (orderStatus == "dibayar" || paymentStatus == "berhasil") {
                        Toast.makeText(this@PaymentActivity, "✅ Pembayaran Berhasil! Pesanan Anda sedang diproses.", Toast.LENGTH_LONG).show()
                        val resultIntent = Intent().apply {
                            putExtra("order_id", orderId)
                        }
                        setResult(RESULT_OK, resultIntent)
                        finish()
                    } else {
                        Toast.makeText(this@PaymentActivity, "Pembayaran belum terdeteksi. Silakan scan QRIS dan lakukan pembayaran terlebih dahulu, lalu tunggu beberapa saat.", Toast.LENGTH_LONG).show()
                        binding.btnPay.isEnabled = true
                        binding.btnPay.text = "✅ Saya Sudah Bayar"
                    }
                } else {
                    val msg = response.body()?.message ?: "Gagal memverifikasi status pembayaran"
                    Toast.makeText(this@PaymentActivity, msg, Toast.LENGTH_SHORT).show()
                    binding.btnPay.isEnabled = true
                    binding.btnPay.text = "✅ Saya Sudah Bayar"
                }
            } catch (e: Exception) {
                Toast.makeText(this@PaymentActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                binding.btnPay.isEnabled = true
                binding.btnPay.text = "✅ Saya Sudah Bayar"
            }
        }
    }

    private fun showExitConfirmationDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Keluar dari Pembayaran?")
            .setMessage("Pesanan Anda masih menunggu pembayaran. Anda bisa kembali membayar melalui menu detail pesanan.")
            .setPositiveButton("Ya, Keluar") { _, _ ->
                val resultIntent = Intent().apply {
                    putExtra("order_id", orderId)
                }
                setResult(RESULT_CANCELED, resultIntent)
                finish()
            }
            .setNegativeButton("Tidak", null)
            .show()
    }

    override fun onDestroy() {
        pollingJob?.cancel()
        super.onDestroy()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
