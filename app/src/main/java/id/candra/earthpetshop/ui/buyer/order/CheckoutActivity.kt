package id.candra.earthpetshop.ui.buyer.order
import id.candra.earthpetshop.util.*

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.databinding.ActivityCheckoutBinding
import id.candra.earthpetshop.data.model.CheckoutRequest
import id.candra.earthpetshop.ui.buyer.payment.MidtransWebViewActivity
import kotlinx.coroutines.launch

class CheckoutActivity : AppCompatActivity() {

    companion object {
        const val REQUEST_CODE_PAYMENT = 200
    }

    private lateinit var binding: ActivityCheckoutBinding
    private var cartGrandTotal: Double = 0.0
    private var branchCount: Int = 1
    private var totalQty: Int = 0
    private var isBuyNow = false
    private var buyNowProductId = 0
    private var buyNowCartItemId = 0

    private val shippingOptions = listOf(
        "J&T Express (Rp 10.000)" to 10000.0,
        "JNE Reguler (Rp 12.000)" to 12000.0,
        "SiCepat Reguler (Rp 9.000)" to 9000.0,
        "POS Indonesia (Rp 11.000)" to 11000.0,
        "GoSend Instant (Rp 22.000)" to 22000.0
    )
    private var selectedShippingName: String = ""
    private var selectedShippingCost: Double = 0.0

    private val paymentOptions = listOf(
        "Transfer BCA" to "bca_va",
        "Transfer BNI" to "bni_va",
        "Transfer BRI" to "bri_va",
        "Transfer Mandiri" to "mandiri_va",
        "GoPay" to "gopay",
        "Kartu Kredit" to "credit_card"
    )
    private var selectedPaymentMethodId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCheckoutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        RetrofitClient.init(TokenManager(this))

        isBuyNow = intent.getBooleanExtra("EXTRA_BUY_NOW", false)
        buyNowProductId = intent.getIntExtra("EXTRA_PRODUCT_ID", 0)

        // Handle Back Press to cleanup buy now item from cart if cancelled
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isBuyNow && buyNowCartItemId > 0) {
                    cleanupAndExit()
                } else {
                    finish()
                }
            }
        })

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Checkout"

        val user = TokenManager(this).getUser()
        binding.etAddress.setText(user?.alamat ?: "")

        setupShippingSpinner()
        setupPaymentSpinner()
        loadCart()
        binding.btnOrder.setOnClickListener { doCheckout() }
    }

    private fun setupShippingSpinner() {
        val adapter = android.widget.ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            shippingOptions.map { it.first }
        )
        binding.actvShipping.setAdapter(adapter)
        binding.actvShipping.setText(shippingOptions[0].first, false)
        selectedShippingName = shippingOptions[0].first.split(" (")[0]
        selectedShippingCost = shippingOptions[0].second
        updateTotalDisplay()

        binding.actvShipping.setOnItemClickListener { _, _, position, _ ->
            val selected = shippingOptions[position]
            selectedShippingName = selected.first.split(" (")[0]
            selectedShippingCost = selected.second
            updateTotalDisplay()
        }
    }

    private fun setupPaymentSpinner() {
        val adapter = android.widget.ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            paymentOptions.map { it.first }
        )
        binding.actvPayment.setAdapter(adapter)
        binding.actvPayment.setText(paymentOptions[0].first, false)
        selectedPaymentMethodId = paymentOptions[0].second

        binding.actvPayment.setOnItemClickListener { _, _, position, _ ->
            selectedPaymentMethodId = paymentOptions[position].second
        }
    }

    private fun loadCart() {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().getCart()
                if (response.isSuccessful) {
                    val data = response.body()?.data!!
                    cartGrandTotal = data.grandTotal
                    branchCount = data.branches.size
                    totalQty = data.itemCount  // sekarang sudah total qty

                    if (isBuyNow) {
                        data.branches.forEach { branchGroup ->
                            branchGroup.items.forEach { item ->
                                if (item.productId == buyNowProductId) {
                                    buyNowCartItemId = item.cartItemId
                                }
                            }
                        }
                    }

                    // Tampilkan rincian item per produk
                    val itemDetails = StringBuilder()
                    data.branches.forEach { branchGroup ->
                        branchGroup.items.forEach { item ->
                            val productName = item.product?.namaProduct ?: "Produk"
                            val harga = item.product?.harga?.toRupiah() ?: ""
                            itemDetails.append("• $productName  x${item.qty}  =  ${item.subtotal.toRupiah()}\n")
                        }
                    }

                    binding.tvItemCount.text = "Total Harga ($totalQty item)"
                    binding.tvItemTotal.text = cartGrandTotal.toRupiah()

                    updateTotalDisplay()
                }
            } catch (e: Exception) {
                Toast.makeText(this@CheckoutActivity, "Gagal memuat keranjang", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateTotalDisplay() {
        val totalOngkir = branchCount * selectedShippingCost
        binding.tvOngkir.text = totalOngkir.toRupiah()
        val totalPembayaran = cartGrandTotal + totalOngkir
        binding.tvTotal.text = totalPembayaran.toRupiah()
    }

    private fun doCheckout() {
        val address = binding.etAddress.text?.toString()?.trim() ?: ""
        val notes   = binding.etNotes.text?.toString()?.trim()

        if (address.isEmpty()) {
            Toast.makeText(this, "Alamat pengiriman wajib diisi", Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedShippingName.isEmpty()) {
            Toast.makeText(this, "Silakan pilih jasa pengiriman", Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedPaymentMethodId.isEmpty()) {
            Toast.makeText(this, "Silakan pilih metode pembayaran", Toast.LENGTH_SHORT).show()
            return
        }

        setLoading(true)

        lifecycleScope.launch {
            try {
                // 1. Buat pesanan
                val response = RetrofitClient.getApiService().checkout(
                    CheckoutRequest(
                        alamatPengiriman = address,
                        catatan = notes,
                        jasaPengiriman = selectedShippingName
                    )
                )

                if (response.isSuccessful && response.body()?.success == true) {
                    val orders = response.body()!!.data!!

                    if (orders.isNotEmpty()) {
                        val firstOrder = orders.first()

                        // 2. Inisiasi pembayaran dengan metode yang dipilih
                        val paymentResponse = RetrofitClient.getApiService().createPayment(
                            mapOf(
                                "order_id" to firstOrder.orderId as Any,
                                "payment_method" to selectedPaymentMethodId as Any
                            )
                        )

                        if (paymentResponse.isSuccessful && paymentResponse.body()?.success == true) {
                            val paymentData = paymentResponse.body()!!.data!!
                            val paymentUrl = paymentData.paymentUrl

                            if (!paymentUrl.isNullOrEmpty()) {
                                // Buka halaman pembayaran Midtrans di dalam app (WebView)
                                val webIntent = Intent(this@CheckoutActivity, MidtransWebViewActivity::class.java).apply {
                                    putExtra(MidtransWebViewActivity.EXTRA_PAYMENT_URL, paymentUrl)
                                    putExtra(MidtransWebViewActivity.EXTRA_ORDER_ID, firstOrder.orderId)
                                }
                                startActivityForResult(webIntent, REQUEST_CODE_PAYMENT)
                            } else {
                                Toast.makeText(this@CheckoutActivity, "Pesanan dibuat, gagal mendapatkan link pembayaran.", Toast.LENGTH_LONG).show()
                                navigateToOrderDetail(firstOrder.orderId)
                            }
                        } else {
                            Toast.makeText(this@CheckoutActivity, "Pesanan dibuat, gagal inisiasi pembayaran.", Toast.LENGTH_LONG).show()
                            navigateToOrderDetail(firstOrder.orderId)
                        }
                    } else {
                        Toast.makeText(this@CheckoutActivity, "Checkout berhasil", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                } else {
                    Toast.makeText(this@CheckoutActivity, response.body()?.message ?: "Checkout gagal", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@CheckoutActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                setLoading(false)
            }
        }
    }

    private fun navigateToOrderDetail(orderId: Int) {
        val intent = Intent(this, OrderDetailActivity::class.java)
        intent.putExtra("order_id", orderId)
        startActivity(intent)
        finish()
    }

    private fun setLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnOrder.isEnabled = !loading
    }

    private fun cleanupAndExit() {
        setLoading(true)
        lifecycleScope.launch {
            try {
                RetrofitClient.getApiService().removeFromCart(buyNowCartItemId)
            } catch (e: Exception) {
                // Ignore error during cleanup
            } finally {
                setLoading(false)
                finish()
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CODE_PAYMENT) {
            val orderId = data?.getIntExtra(MidtransWebViewActivity.EXTRA_ORDER_ID, 0) ?: 0
            when (resultCode) {
                MidtransWebViewActivity.RESULT_PAYMENT_SUCCESS -> {
                    Toast.makeText(this, "✅ Pembayaran Berhasil!", Toast.LENGTH_LONG).show()
                    navigateToOrderDetail(orderId)
                }
                MidtransWebViewActivity.RESULT_PAYMENT_PENDING -> {
                    Toast.makeText(this, "⏳ Pembayaran sedang diproses", Toast.LENGTH_LONG).show()
                    navigateToOrderDetail(orderId)
                }
                MidtransWebViewActivity.RESULT_PAYMENT_FAILED -> {
                    Toast.makeText(this, "❌ Pembayaran Gagal", Toast.LENGTH_LONG).show()
                    navigateToOrderDetail(orderId)
                }
                else -> {
                    if (orderId > 0) navigateToOrderDetail(orderId)
                }
            }
        }
    }
}
