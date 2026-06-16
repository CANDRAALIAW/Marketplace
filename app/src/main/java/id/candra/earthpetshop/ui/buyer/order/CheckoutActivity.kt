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
import android.widget.ArrayAdapter
import id.candra.earthpetshop.data.model.CheckoutRequest
import id.candra.earthpetshop.data.model.ShippingCostRequest
import id.candra.earthpetshop.data.model.ShippingCostOption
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

    private var selectedShippingName: String = ""
    private var selectedShippingCost: Double = 0.0
    private var selectedPaymentMethodId: String = "barcode"
    private var selectedCourier: String = ""
    private var selectedCourierCode: String = ""
    // Display name → Komerce API courier code (sesuai dokumentasi resmi)
    private val couriersMap = linkedMapOf(
        "JNE"         to "jne",
        "SiCepat"     to "sicepat",
        "J&T Express" to "jnt",
        "POS Indonesia" to "pos"
    )
    private val courierDisplayNames get() = couriersMap.keys.toList()
    private var combinedServicesList: List<Triple<String, Double, String>> = emptyList()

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

        setupCourierSpinner()

        binding.actvShipping.setOnItemClickListener { _, _, position, _ ->
            if (position in combinedServicesList.indices) {
                val selected = combinedServicesList[position]
                selectedShippingCost = selected.second
                selectedShippingName = "$selectedCourier ${selected.first}"
                updateTotalDisplay()
            }
        }

        loadCart()
        binding.btnOrder.setOnClickListener { doCheckout() }
    }

    private fun setupCourierSpinner() {
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            courierDisplayNames
        )
        binding.actvCourier.setAdapter(adapter)

        binding.actvCourier.setOnItemClickListener { _, _, position, _ ->
            val displayName = courierDisplayNames[position]
            selectedCourier     = displayName
            selectedCourierCode = couriersMap[displayName] ?: displayName.lowercase()
            calculateShippingCosts()
        }
    }

    private fun calculateShippingCosts() {
        val user = TokenManager(this).getUser()
        val userDestId = user?.destinationId ?: 0
        if (userDestId <= 0) {
            Toast.makeText(this, "Silakan lengkapi lokasi kecamatan/kota pengiriman di Edit Profil terlebih dahulu.", Toast.LENGTH_LONG).show()
            return
        }
        if (selectedCourier.isEmpty()) return

        setLoading(true)
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().getCart()
                if (response.isSuccessful && response.body()?.success == true) {
                    val data = response.body()!!.data!!
                    
                    val accumulatedCosts = mutableMapOf<String, Double>()
                    val serviceDetails = mutableMapOf<String, ShippingCostOption>()

                    for (branchGroup in data.branches) {
                        val originDestId = branchGroup.branch.destinationId ?: 0
                        var totalWeight = 0
                        branchGroup.items.forEach { item ->
                            totalWeight += (item.product?.berat ?: 100) * item.qty
                        }
                        
                        // Gunakan kode kurir resmi Komerce API
                        val courierCode = selectedCourierCode.ifEmpty {
                            couriersMap[selectedCourier] ?: selectedCourier.lowercase()
                        }

                        val costsList = if (originDestId > 0) {
                            val costResponse = RetrofitClient.getApiService().calculateShippingCost(
                                ShippingCostRequest(
                                    origin = originDestId,
                                    destination = userDestId,
                                    weight = totalWeight,
                                    courier = courierCode
                                )
                            )
                            if (costResponse.isSuccessful && costResponse.body()?.success == true) {
                                costResponse.body()!!.data ?: emptyList()
                            } else {
                                emptyList()
                            }
                        } else {
                            emptyList()
                        }

                        if (costsList.isNotEmpty()) {
                            costsList.forEach { option ->
                                val code = option.service.uppercase()
                                accumulatedCosts[code] = (accumulatedCosts[code] ?: 0.0) + option.costValue
                                serviceDetails[code] = option
                            }
                        } else {
                            val code = "REG"
                            accumulatedCosts[code] = (accumulatedCosts[code] ?: 0.0) + 10000.0
                            if (!serviceDetails.containsKey(code)) {
                                serviceDetails[code] = ShippingCostOption(service = "REG", description = "Layanan Reguler", costValue = 10000.0, etd = "2-3")
                            }
                        }
                    }

                    val services = accumulatedCosts.map { (code, totalCost) ->
                        val detail = serviceDetails[code]!!
                        val etdStr = if (detail.etd.isNotEmpty()) " (${detail.etd} hari)" else ""
                        val label = "$selectedCourier $code - ${detail.description} (${totalCost.toRupiah()})$etdStr"
                        Triple(code, totalCost, label)
                    }

                    combinedServicesList = services

                    val labels = services.map { it.third }
                    val serviceAdapter = ArrayAdapter(this@CheckoutActivity, android.R.layout.simple_dropdown_item_1line, labels)
                    binding.actvShipping.setAdapter(serviceAdapter)

                    if (services.isNotEmpty()) {
                        val defaultService = services.first()
                        binding.actvShipping.setText(defaultService.third, false)
                        selectedShippingCost = defaultService.second
                        selectedShippingName = "$selectedCourier ${defaultService.first}"
                    } else {
                        binding.actvShipping.setText("", false)
                        selectedShippingCost = 0.0
                        selectedShippingName = ""
                    }

                    updateTotalDisplay()
                } else {
                    Toast.makeText(this@CheckoutActivity, "Gagal memuat keranjang untuk hitung ongkir", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@CheckoutActivity, "Gagal menghitung ongkos kirim: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                setLoading(false)
            }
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
        val totalOngkir = selectedShippingCost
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
                        jasaPengiriman = selectedShippingName,
                        ongkir = selectedShippingCost
                    )
                )

                if (response.isSuccessful && response.body()?.success == true) {
                    val orders = response.body()!!.data!!

                    if (orders.isNotEmpty()) {
                        val firstOrder = orders.first()
                        val paymentIntent = Intent(this@CheckoutActivity, id.candra.earthpetshop.ui.buyer.payment.PaymentActivity::class.java).apply {
                            putExtra("order_id", firstOrder.orderId)
                        }
                        startActivityForResult(paymentIntent, REQUEST_CODE_PAYMENT)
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
            val orderId = data?.getIntExtra("order_id", 0) ?: 0
            if (orderId > 0) {
                if (resultCode == RESULT_OK) {
                    Toast.makeText(this, "✅ Pembayaran Berhasil!", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, "⏳ Pembayaran ditunda", Toast.LENGTH_LONG).show()
                }
                navigateToOrderDetail(orderId)
            } else {
                finish()
            }
        }
    }
}
