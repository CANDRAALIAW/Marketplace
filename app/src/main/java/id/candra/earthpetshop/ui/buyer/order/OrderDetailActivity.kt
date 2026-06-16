package id.candra.earthpetshop.ui.buyer.order
import id.candra.earthpetshop.util.*

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import id.candra.earthpetshop.R
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.databinding.ActivityOrderDetailBinding
import id.candra.earthpetshop.ui.buyer.payment.PaymentActivity
import id.candra.earthpetshop.ui.chat.ChatActivity
import kotlinx.coroutines.launch

class OrderDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOrderDetailBinding
    private var orderId: Int = 0
    private var currentOrder: id.candra.earthpetshop.data.model.Order? = null

    private val paymentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            Toast.makeText(this, "✅ Pembayaran Berhasil! Pesanan sedang diproses.", Toast.LENGTH_LONG).show()
        }
        loadOrderDetail()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOrderDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        RetrofitClient.init(TokenManager(this))
        orderId = intent.getIntExtra("order_id", 0)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Detail Pesanan"

        loadOrderDetail()

        binding.btnPayNow.setOnClickListener {
            initiateDirectPayment()
        }

        binding.btnCancelOrder.setOnClickListener {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Batalkan Pesanan")
                .setMessage("Apakah Anda yakin ingin membatalkan pesanan ini?")
                .setPositiveButton("Ya, Batalkan") { dialog, _ ->
                    dialog.dismiss()
                    cancelOrder()
                }
                .setNegativeButton("Tidak") { dialog, _ ->
                    dialog.dismiss()
                }
                .show()
        }

        binding.btnCompleteOrder.setOnClickListener {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Pesanan Diterima")
                .setMessage("Apakah Anda yakin telah menerima pesanan ini dan ingin menyelesaikannya?")
                .setPositiveButton("Ya, Selesai") { dialog, _ ->
                    dialog.dismiss()
                    completeOrder()
                }
                .setNegativeButton("Tidak") { dialog, _ ->
                    dialog.dismiss()
                }
                .show()
        }

        binding.btnContactSeller.setOnClickListener {
            val order = currentOrder
            val branchUserId = order?.branch?.userId
            val branchName = order?.branch?.namaBranch ?: "Penjual"
            if (order != null && branchUserId != null && branchUserId > 0) {
                val intent = Intent(this, ChatActivity::class.java).apply {
                    putExtra("USER_ID", branchUserId)
                    putExtra("USER_NAME", branchName)
                    putExtra("ORDER_CODE", order.orderCode)
                    putExtra("ORDER_SUMMARY", "${order.items?.size ?: 0} item • ${(order.totalHarga + order.ongkir).toRupiah()}")
                    putExtra("ORDER_STATUS", order.status)
                    putExtra("ORDER_PRODUCT_IMAGE", order.items?.firstOrNull()?.product?.gambar)
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "Informasi penjual tidak tersedia", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh status setiap kali halaman ditampilkan (misalnya setelah bayar)
        if (orderId > 0) loadOrderDetail()
    }

    private fun loadOrderDetail() {
        lifecycleScope.launch {
            try {
                binding.progressBar.visibility = View.VISIBLE
                binding.layoutActionButtons.visibility = View.GONE
                val response = RetrofitClient.getApiService().getOrder(orderId)

                if (response.isSuccessful && response.body()?.success == true) {
                    val order = response.body()!!.data!!
                    currentOrder = order

                    binding.tvOrderCode.text     = "#${order.orderCode}"
                    binding.tvStatus.text        = order.status.toStatusLabel()
                    binding.tvStatus.setTextColor(order.status.toStatusColor(this@OrderDetailActivity))
                    binding.tvBranchName.text    = order.branch?.namaBranch ?: ""
                    binding.tvAddress.text       = order.alamatPengiriman
                    binding.tvShippingService.text = order.jasaPengiriman ?: "-"
                    binding.tvShippingCost.text  = order.ongkir.toRupiah()
                    binding.tvTotal.text         = (order.totalHarga + order.ongkir).toRupiah()
                    binding.tvDate.text          = order.tanggalOrder

                    // Payment info
                    order.payment?.let { payment ->
                        binding.tvPaymentMethod.text = payment.metodePembayaran ?: "-"
                        binding.tvPaymentStatus.text = payment.status.uppercase()
                    }

                    // Populate purchased items
                    binding.layoutOrderItems.removeAllViews()
                    order.items?.forEach { item ->
                        val itemView = layoutInflater.inflate(R.layout.item_order_detail_product, binding.layoutOrderItems, false)
                        val imgProduct  = itemView.findViewById<android.widget.ImageView>(R.id.imgProduct)
                        val tvProductName = itemView.findViewById<android.widget.TextView>(R.id.tvProductName)
                        val tvPriceQty  = itemView.findViewById<android.widget.TextView>(R.id.tvPriceQty)
                        val tvSubtotal  = itemView.findViewById<android.widget.TextView>(R.id.tvSubtotal)
                        val btnReview   = itemView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnReview)

                        item.product?.let { product ->
                            imgProduct.loadFromServer(product.gambar)
                            tvProductName.text = product.namaProduct
                            tvPriceQty.text = "${item.hargaSatuan.toRupiah()} x ${item.qty}"
                            tvSubtotal.text = item.subtotal.toRupiah()

                            if (order.status == "selesai") {
                                btnReview.visibility = View.VISIBLE
                                btnReview.setOnClickListener {
                                    showWriteReviewDialog(product.productId, product.namaProduct)
                                }
                            } else {
                                btnReview.visibility = View.GONE
                            }
                        }
                        binding.layoutOrderItems.addView(itemView)
                    }

                    var showPay = false
                    var showCancel = false
                    var showComplete = false

                    if (order.status == "pending") {
                        showPay = true
                        showCancel = true
                    } else if (order.status == "dikirim") {
                        showComplete = true
                    }

                    if (showPay || showCancel || showComplete) {
                        binding.layoutActionButtons.visibility = View.VISIBLE
                        binding.btnPayNow.visibility = if (showPay) View.VISIBLE else View.GONE
                        binding.btnCancelOrder.visibility = if (showCancel) View.VISIBLE else View.GONE
                        binding.btnCompleteOrder.visibility = if (showComplete) View.VISIBLE else View.GONE
                        binding.btnPayNow.isEnabled = true
                        binding.btnCancelOrder.isEnabled = true
                        binding.btnCompleteOrder.isEnabled = true
                    } else {
                        binding.layoutActionButtons.visibility = View.GONE
                    }

                    binding.progressBar.visibility = View.GONE
                    binding.contentLayout.visibility = View.VISIBLE
                }
            } catch (e: Exception) {
                Toast.makeText(this@OrderDetailActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                binding.progressBar.visibility = View.GONE
            }
        }
    }


    private fun showWriteReviewDialog(productId: Int, productName: String) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_write_review, null)
        val tvProdName = dialogView.findViewById<android.widget.TextView>(R.id.tvProductName)
        val ratingBar = dialogView.findViewById<android.widget.RatingBar>(R.id.ratingBar)
        val etComment = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etComment)
        val btnCancel = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCancel)
        val btnSubmit = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnSubmit)

        tvProdName.text = productName

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnSubmit.setOnClickListener {
            val rating = ratingBar.rating.toInt()
            val comment = etComment.text?.toString()?.trim()

            if (rating < 1) {
                Toast.makeText(this, "Silakan pilih rating bintang terlebih dahulu", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            submitReview(productId, rating, comment, dialog)
        }

        dialog.show()
    }

    private fun submitReview(productId: Int, rating: Int, comment: String?, dialog: androidx.appcompat.app.AlertDialog) {
        lifecycleScope.launch {
            try {
                binding.progressBar.visibility = View.VISIBLE
                val body = mapOf(
                    "product_id" to productId,
                    "order_id" to orderId,
                    "rating" to rating,
                    "komentar" to (comment ?: "")
                )
                val response = RetrofitClient.getApiService().addReview(body)

                if (response.isSuccessful && response.body()?.success == true) {
                    Toast.makeText(this@OrderDetailActivity, "Ulasan berhasil dikirim!", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    loadOrderDetail()
                } else {
                    val errMsg = response.body()?.message ?: "Gagal mengirim ulasan"
                    Toast.makeText(this@OrderDetailActivity, errMsg, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@OrderDetailActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                binding.progressBar.visibility = View.GONE
            }
        }
    }

    private fun cancelOrder() {
        lifecycleScope.launch {
            try {
                binding.progressBar.visibility = View.VISIBLE
                val response = RetrofitClient.getApiService().cancelOrder(orderId)
                binding.progressBar.visibility = View.GONE
                
                if (response.isSuccessful && response.body()?.success == true) {
                    val msg = response.body()?.message ?: "Pesanan berhasil dibatalkan"
                    Toast.makeText(this@OrderDetailActivity, msg, Toast.LENGTH_LONG).show()
                    loadOrderDetail()
                } else {
                    val errMsg = response.body()?.message ?: "Gagal membatalkan pesanan"
                    Toast.makeText(this@OrderDetailActivity, errMsg, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this@OrderDetailActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun completeOrder() {
        lifecycleScope.launch {
            try {
                binding.progressBar.visibility = View.VISIBLE
                val response = RetrofitClient.getApiService().completeOrder(orderId)
                binding.progressBar.visibility = View.GONE
                
                if (response.isSuccessful && response.body()?.success == true) {
                    val msg = response.body()?.message ?: "Pesanan berhasil diselesaikan"
                    Toast.makeText(this@OrderDetailActivity, msg, Toast.LENGTH_LONG).show()
                    loadOrderDetail()
                } else {
                    val errMsg = response.body()?.message ?: "Gagal menyelesaikan pesanan"
                    Toast.makeText(this@OrderDetailActivity, errMsg, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this@OrderDetailActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun initiateDirectPayment() {
        // Buka PaymentActivity (barcode flow)
        val intent = Intent(this, id.candra.earthpetshop.ui.buyer.payment.PaymentActivity::class.java).apply {
            putExtra("order_id", orderId)
        }
        paymentLauncher.launch(intent)
    }

    private fun enableActionButtons() {
        binding.btnPayNow.isEnabled = true
        binding.btnCancelOrder.isEnabled = true
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
