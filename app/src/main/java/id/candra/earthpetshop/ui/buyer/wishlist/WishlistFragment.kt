package id.candra.earthpetshop.ui.buyer.wishlist

import android.os.Bundle
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.model.Product
import id.candra.earthpetshop.databinding.FragmentWishlistBinding
import id.candra.earthpetshop.ui.common.ProductAdapter
import id.candra.earthpetshop.ui.buyer.product.ProductDetailActivity
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import androidx.navigation.fragment.findNavController

class WishlistFragment : Fragment() {

    private var _binding: FragmentWishlistBinding? = null
    private val binding get() = _binding!!
    private lateinit var wishlistAdapter: ProductAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentWishlistBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        wishlistAdapter = ProductAdapter(
            onWishlistClick = { product -> toggleWishlist(product) },
            onClick = { product ->
                val intent = Intent(requireContext(), ProductDetailActivity::class.java)
                intent.putExtra("product_id", product.productId)
                startActivity(intent)
            }
        )
        binding.rvWishlist.apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            this.adapter = wishlistAdapter
        }

        binding.btnBack.setOnClickListener {
            findNavController().navigateUp()
        }

        loadWishlist()
    }

    private fun loadWishlist() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().getWishlist()
                if (response.isSuccessful) {
                    val products = response.body()?.data?.mapNotNull { it.product } ?: emptyList()
                    wishlistAdapter.submitList(products)
                    val ids = products.map { it.productId }.toSet()
                    wishlistAdapter.setWishlistData(ids)
                    binding.tvEmpty.visibility = if (products.isEmpty()) View.VISIBLE else View.GONE
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun toggleWishlist(product: Product) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().toggleWishlist(mapOf("product_id" to product.productId))
                if (response.isSuccessful) {
                    loadWishlist()
                }
            } catch (e: Exception) {}
        }
    }

    override fun onResume() {
        super.onResume()
        loadWishlist()
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
