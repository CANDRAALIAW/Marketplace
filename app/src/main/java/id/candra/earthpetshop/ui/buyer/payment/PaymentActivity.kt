package id.candra.earthpetshop.ui.buyer.payment
import id.candra.earthpetshop.util.*

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.data.model.PaymentInitData
import id.candra.earthpetshop.data.model.PaymentMethod
import id.candra.earthpetshop.databinding.ActivityPaymentBinding
import kotlinx.coroutines.launch

class PaymentActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPaymentBinding
    private var orderId: Int = 0
    private var selectedMethod: String? = null
    private var paymentId: Int = 0
    private var paymentData: PaymentInitData? = null
    private lateinit var methodAdapter: PaymentMethodAdapter

    private val webViewLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        when (result.resultCode) {
            MidtransWebViewActivity.RESULT_PAYMENT_SUCCESS -> {
                Toast.makeText(this, "✅ Pembayaran Berhasil!", Toast.LENGTH_LONG).show()
                setResult(RESULT_OK)
                finish()
            }
            MidtransWebViewActivity.RESULT_PAYMENT_PENDING -> {
                Toast.makeText(this, "⏳ Pembayaran Pending", Toast.LENGTH_LONG).show()
                setResult(RESULT_OK)
                finish()
            }
            MidtransWebViewActivity.RESULT_PAYMENT_FAILED -> {
                Toast.makeText(this, "❌ Pembayaran Gagal", Toast.LENGTH_LONG).show()
            }
            else -> { /* user tutup WebView */ }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPaymentBinding.inflate(layoutInflater)
        setContentView(binding.root)

        RetrofitClient.init(TokenManager(this))

        orderId = intent.getIntExtra("order_id", 0)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Pembayaran"

        setupRecyclerView()
        loadPaymentData()

        binding.btnPay.setOnClickListener { confirmPayment() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                showCancelConfirmationDialog()
            }
        })
    }

    private fun setupRecyclerView() {
        methodAdapter = PaymentMethodAdapter { method ->
            selectedMethod = method.id
            binding.tvSelectedMethod.text = method.name
            binding.btnPay.isEnabled = true
        }
        binding.rvPaymentMethods.apply {
            layoutManager = LinearLayoutManager(this@PaymentActivity)
            adapter = methodAdapter
        }
    }

    private fun loadPaymentData() {
        lifecycleScope.launch {
            try {
                binding.progressBar.visibility = View.VISIBLE
                binding.contentLayout.visibility = View.GONE

                // Gunakan getOrder() - TIDAK membuat snap token baru
                val orderResponse = RetrofitClient.getApiService().getOrder(orderId)

                if (orderResponse.isSuccessful && orderResponse.body()?.success == true) {
                    val order = orderResponse.body()!!.data!!

                    // Validasi: order harus masih 'pending'
                    if (order.status != "pending") {
                        Toast.makeText(this@PaymentActivity, "Pesanan ini sudah ${order.status.toStatusLabel()}", Toast.LENGTH_SHORT).show()
                        finish()
                        return@launch
                    }

                    binding.tvOrderCode.text     = "Pesanan #${order.orderCode}"
                    binding.tvTotalAmount.text   = (order.totalHarga + order.ongkir).toRupiah()
                    binding.tvPaymentStatus.text = "Status: MENUNGGU PEMBAYARAN"

                    // Daftar metode pembayaran statis
                    val methods = listOf(
                        id.candra.earthpetshop.data.model.PaymentMethod("bca_va",      "Transfer BCA"),
                        id.candra.earthpetshop.data.model.PaymentMethod("bni_va",      "Transfer BNI"),
                        id.candra.earthpetshop.data.model.PaymentMethod("bri_va",      "Transfer BRI"),
                        id.candra.earthpetshop.data.model.PaymentMethod("mandiri_va",  "Transfer Mandiri"),
                        id.candra.earthpetshop.data.model.PaymentMethod("gopay",       "GoPay"),
                        id.candra.earthpetshop.data.model.PaymentMethod("credit_card", "Kartu Kredit")
                    )
                    methodAdapter.submitList(methods) {
                        order.payment?.let { payment ->
                            val savedMethod = payment.metodePembayaran
                            if (!savedMethod.isNullOrEmpty() && savedMethod != "midtrans") {
                                selectedMethod = savedMethod

                                val methodName = when (savedMethod) {
                                    "bca_va" -> "Transfer BCA"
                                    "bni_va" -> "Transfer BNI"
                                    "bri_va" -> "Transfer BRI"
                                    "mandiri_va" -> "Transfer Mandiri"
                                    "gopay" -> "GoPay"
                                    "credit_card" -> "Kartu Kredit"
                                    else -> savedMethod
                                }
                                binding.tvSelectedMethod.text = "Metode: $methodName"
                                binding.btnPay.isEnabled = true
                                methodAdapter.setSelectedMethod(savedMethod)
                            }
                        }
                    }

                    binding.progressBar.visibility = View.GONE
                    binding.contentLayout.visibility = View.VISIBLE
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

    private fun confirmPayment() {
        val method = selectedMethod ?: run {
            Toast.makeText(this, "Pilih metode pembayaran terlebih dahulu", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch {
            try {
                binding.btnPay.isEnabled = false
                binding.btnPay.text = "Memproses..."

                // Buat snap token baru dengan metode yang dipilih
                val response = RetrofitClient.getApiService().createPayment(
                    mapOf("order_id" to orderId as Any, "payment_method" to method as Any)
                )

                if (response.isSuccessful && response.body()?.success == true) {
                    val data = response.body()!!.data!!
                    val paymentUrl = data.paymentUrl

                    if (!paymentUrl.isNullOrEmpty()) {
                        // Buka WebView di dalam app (bukan Chrome)
                        val webIntent = Intent(this@PaymentActivity, MidtransWebViewActivity::class.java).apply {
                            putExtra(MidtransWebViewActivity.EXTRA_PAYMENT_URL, paymentUrl)
                            putExtra(MidtransWebViewActivity.EXTRA_ORDER_ID, orderId)
                        }
                        webViewLauncher.launch(webIntent)
                    } else {
                        Toast.makeText(this@PaymentActivity, "Gagal mendapatkan URL pembayaran", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(this@PaymentActivity, response.body()?.message ?: "Pembayaran gagal", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@PaymentActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                binding.btnPay.isEnabled = true
                binding.btnPay.text = "Bayar Sekarang"
            }
        }
    }

    private fun showCancelConfirmationDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Batalkan Pembayaran?")
            .setMessage("Pesanan Anda sudah berhasil dibuat dengan status menunggu pembayaran. Anda tetap dapat membayarnya nanti melalui menu detail pesanan.")
            .setPositiveButton("Ya, Keluar") { _, _ ->
                finish()
            }
            .setNegativeButton("Tidak", null)
            .show()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
