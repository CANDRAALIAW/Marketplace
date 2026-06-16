package id.candra.earthpetshop.ui.buyer.product
import id.candra.earthpetshop.util.*

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.R
import id.candra.earthpetshop.databinding.ActivityProductDetailBinding
import id.candra.earthpetshop.ui.buyer.order.CheckoutActivity
import kotlinx.coroutines.launch

class ProductDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProductDetailBinding
    private var productId: Int = 0
    private var isInWishlist = false
    private var quantity = 1
    private var productMaxStock = 0
    private var productName = ""
    private var productPrice = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProductDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        RetrofitClient.init(TokenManager(this))
        productId = intent.getIntExtra("product_id", 0)

        // CollapsingToolbar setup
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = ""

        loadProduct()
        checkWishlist()

        binding.btnAddToCart.setOnClickListener { addToCart() }
        binding.btnBuyNow.setOnClickListener { addToCart(buyNow = true) }
        binding.btnWishlistCard.setOnClickListener { toggleWishlist() }

        // Qty stepper
        binding.btnQtyDecrease.setOnClickListener {
            if (quantity > 1) {
                quantity--
                binding.tvQtyDetail.text = quantity.toString()
            }
        }
        binding.btnQtyIncrease.setOnClickListener {
            if (quantity < productMaxStock) {
                quantity++
                binding.tvQtyDetail.text = quantity.toString()
            } else {
                Toast.makeText(this, "Stok tidak mencukupi", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_product_detail, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_share -> {
                shareProduct()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun shareProduct() {
        val shareText = "Cek produk ini di EarthPetshop!\n" +
                "🛍️ $productName\n" +
                "💰 $productPrice\n\n" +
                "Download aplikasinya sekarang!"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        startActivity(Intent.createChooser(intent, "Bagikan produk via"))
    }

    private fun loadProduct() {
        lifecycleScope.launch {
            try {
                binding.progressBar.visibility = View.VISIBLE
                val response = RetrofitClient.getApiService().getProduct(productId)

                if (response.isSuccessful && response.body()?.success == true) {
                    val product = response.body()!!.data!!
                    productMaxStock  = product.stok
                    productName      = product.namaProduct
                    productPrice     = product.harga.toRupiah()

                    supportActionBar?.title = product.namaProduct
                    binding.tvProductName.text  = product.namaProduct
                    binding.tvPrice.text        = productPrice
                    binding.tvDescription.text  = product.deskripsi ?: "Tidak ada deskripsi"
                    binding.tvRating.text       = String.format("%.1f ⭐ (${product.terjual} terjual)", product.ratingAvg)
                    binding.tvBranchName.text   = product.branch?.namaBranch ?: ""
                    binding.tvBranchCity.text   = product.branch?.kota ?: ""
                    binding.imgProduct.loadFromServer(product.gambar)
                    binding.tvWeight.text       = "${product.berat}g"
                    binding.tvQtyDetail.text    = "1"

                    // Colored stock badge
                    updateStockBadge(product.stok)

                    binding.btnAddToCart.isEnabled = product.stok > 0
                    binding.btnBuyNow.isEnabled    = product.stok > 0
                    binding.btnQtyDecrease.isEnabled = product.stok > 0
                    binding.btnQtyIncrease.isEnabled  = product.stok > 0

                    // Reviews
                    product.reviews?.let { reviews ->
                        binding.tvReviewCount.text = "${reviews.size} ulasan"
                        val reviewAdapter = ReviewAdapter()
                        binding.rvReviews.apply {
                            layoutManager = LinearLayoutManager(this@ProductDetailActivity)
                            adapter = reviewAdapter
                        }
                        reviewAdapter.submitList(reviews)
                    }

                    binding.progressBar.visibility   = View.GONE
                    binding.contentLayout.visibility = View.VISIBLE
                }
            } catch (e: Exception) {
                Toast.makeText(this@ProductDetailActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun updateStockBadge(stok: Int) {
        binding.tvStock.text = when {
            stok == 0    -> "Habis"
            stok <= 10   -> "Stok: $stok (Terbatas!)"
            else         -> "Stok: $stok"
        }
        // Change background tint via setBackgroundResource or setColorFilter
        when {
            stok == 0  -> binding.tvStock.setTextColor(ContextCompat.getColor(this, R.color.status_cancelled))
            stok <= 10 -> binding.tvStock.setTextColor(ContextCompat.getColor(this, R.color.status_pending))
            else       -> binding.tvStock.setTextColor(ContextCompat.getColor(this, R.color.status_done))
        }
    }

    private fun addToCart(buyNow: Boolean = false) {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().addToCart(
                    mapOf("product_id" to productId, "qty" to quantity)
                )
                if (response.isSuccessful && response.body()?.success == true) {
                    if (buyNow) {
                        val intent = Intent(this@ProductDetailActivity, CheckoutActivity::class.java).apply {
                            putExtra("EXTRA_BUY_NOW", true)
                            putExtra("EXTRA_PRODUCT_ID", productId)
                        }
                        startActivity(intent)
                    } else {
                        Toast.makeText(this@ProductDetailActivity, "$quantity item ditambahkan ke keranjang ✓", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(this@ProductDetailActivity, response.body()?.message ?: "Gagal", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@ProductDetailActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun checkWishlist() {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().checkWishlist(productId)
                if (response.isSuccessful) {
                    isInWishlist = response.body()?.data?.get("in_wishlist") ?: false
                    updateWishlistIcon()
                }
            } catch (e: Exception) { }
        }
    }

    private fun toggleWishlist() {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().toggleWishlist(mapOf("product_id" to productId))
                if (response.isSuccessful) {
                    isInWishlist = !isInWishlist
                    updateWishlistIcon()
                    val msg = if (isInWishlist) "Ditambahkan ke wishlist ❤️" else "Dihapus dari wishlist"
                    Toast.makeText(this@ProductDetailActivity, msg, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@ProductDetailActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateWishlistIcon() {
        if (isInWishlist) {
            binding.btnWishlist.setImageResource(R.drawable.ic_heart)
        } else {
            binding.btnWishlist.setImageResource(R.drawable.ic_favorite_border)
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
