package id.candra.earthpetshop.ui.buyer.branch

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.databinding.ActivityBranchDetailBinding
import id.candra.earthpetshop.ui.common.ProductAdapter
import id.candra.earthpetshop.ui.buyer.product.ProductDetailActivity
import android.content.Intent
import kotlinx.coroutines.launch

class BranchDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBranchDetailBinding
    private var branchId: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBranchDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        RetrofitClient.init(TokenManager(this))
        branchId = intent.getIntExtra("branch_id", 0)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val adapter = ProductAdapter { product ->
            val intent = Intent(this, ProductDetailActivity::class.java)
            intent.putExtra("product_id", product.productId)
            startActivity(intent)
        }
        binding.rvProducts.apply {
            layoutManager = GridLayoutManager(this@BranchDetailActivity, 2)
            this.adapter = adapter
        }

        loadBranch(adapter)
    }

    private fun loadBranch(adapter: ProductAdapter) {
        lifecycleScope.launch {
            try {
                binding.progressBar.visibility = View.VISIBLE
                val response = RetrofitClient.getApiService().getBranch(branchId)
                if (response.isSuccessful) {
                    val branch = response.body()?.data!!
                    supportActionBar?.title = branch.namaBranch
                    binding.tvBranchName.text   = branch.namaBranch
                    binding.tvCity.text         = branch.kota ?: ""
                    binding.tvDescription.text  = branch.deskripsi ?: ""
                    binding.tvRating.text       = String.format("%.1f", branch.ratingAvg)
                    adapter.submitList(branch.products ?: emptyList())
                    binding.progressBar.visibility  = View.GONE
                    binding.contentLayout.visibility = View.VISIBLE
                }
            } catch (e: Exception) {
                Toast.makeText(this@BranchDetailActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
