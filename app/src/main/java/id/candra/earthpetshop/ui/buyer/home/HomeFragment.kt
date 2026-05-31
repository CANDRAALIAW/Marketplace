package id.candra.earthpetshop.ui.buyer.home

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.navigation.fragment.findNavController
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.data.model.Product
import id.candra.earthpetshop.databinding.FragmentHomeBinding
import id.candra.earthpetshop.ui.buyer.product.ProductDetailActivity
import id.candra.earthpetshop.ui.buyer.catalog.CatalogFragment
import id.candra.earthpetshop.R
import id.candra.earthpetshop.ui.common.ProductAdapter
import id.candra.earthpetshop.ui.common.BranchAdapter
import id.candra.earthpetshop.ui.buyer.branch.BranchDetailActivity
import id.candra.earthpetshop.ui.chat.ChatListActivity
import android.widget.Toast
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var productAdapter: ProductAdapter
    private lateinit var branchAdapter: BranchAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupAdapters()
        loadData()

        binding.swipeRefresh.setOnRefreshListener { loadData() }
        binding.etSearch.setOnClickListener {
            // Navigate to catalog via NavController with from_search flag
            val bundle = Bundle().apply {
                putBoolean("from_search", true)
            }
            findNavController().navigate(R.id.catalogFragment, bundle)
        }

        binding.btnCart.setOnClickListener {
            findNavController().navigate(R.id.cartFragment)
        }
        binding.btnNotification.setOnClickListener {
            findNavController().navigate(R.id.notificationFragment)
        }
        binding.btnChat.setOnClickListener {
            startActivity(Intent(requireContext(), ChatListActivity::class.java))
        }

        binding.catFood.setOnClickListener { navigateToCatalog(1) }
        binding.catMedicine.setOnClickListener { navigateToCatalog(2) }
        binding.catAccess.setOnClickListener { navigateToCatalog(3) }
        binding.catToy.setOnClickListener { navigateToCatalog(4) }
        binding.catSand.setOnClickListener { navigateToCatalog(5) }

        val user = TokenManager(requireContext()).getUser()
        binding.tvGreeting.text = "Halo, ${user?.nama?.split(" ")?.firstOrNull() ?: "Pengguna"}! 👋"
    }

    private fun navigateToCatalog(categoryId: Int) {
        val bundle = Bundle().apply {
            putInt("category_id", categoryId)
        }
        findNavController().navigate(R.id.catalogFragment, bundle)
    }

    private fun setupAdapters() {
        productAdapter = ProductAdapter(
            onClick = { product ->
                val intent = Intent(requireContext(), ProductDetailActivity::class.java)
                intent.putExtra("product_id", product.productId)
                startActivity(intent)
            },
            onAddToCart = { product -> addToCart(product) },
            onUpdateQty = { _, cartItemId, newQty -> updateCartQty(cartItemId, newQty) },
            onRemoveFromCart = { _, cartItemId -> removeCartItem(cartItemId) }
        )
        binding.rvFeaturedProducts.apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            adapter = productAdapter
            isNestedScrollingEnabled = false
        }

        branchAdapter = BranchAdapter { branch ->
            val intent = Intent(requireContext(), BranchDetailActivity::class.java)
            intent.putExtra("branch_id", branch.branchId)
            startActivity(intent)
        }
        binding.rvBranches.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = branchAdapter
            isNestedScrollingEnabled = false
        }
    }

    private fun loadCartData() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().getCart()
                if (response.isSuccessful && response.body()?.success == true) {
                    val cart = response.body()!!.data!!
                    val cartMap = mutableMapOf<Int, Pair<Int, Int>>() // productId -> Pair(qty, cartItemId)
                    cart.branches.forEach { branchGroup ->
                        branchGroup.items.forEach { item ->
                            cartMap[item.productId] = Pair(item.qty, item.cartItemId)
                        }
                    }
                    productAdapter.setCartData(cartMap)
                }
            } catch (e: Exception) { }
        }
    }

    private fun addToCart(product: Product) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().addToCart(
                    mapOf("product_id" to product.productId, "qty" to 1)
                )
                if (response.isSuccessful) {
                    loadCartData()
                }
            } catch (e: Exception) { }
        }
    }

    private fun updateCartQty(cartItemId: Int, qty: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().updateCart(cartItemId, mapOf("qty" to qty))
                if (response.isSuccessful) {
                    loadCartData()
                }
            } catch (e: Exception) { }
        }
    }

    private fun removeCartItem(cartItemId: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().removeFromCart(cartItemId)
                if (response.isSuccessful) {
                    loadCartData()
                }
            } catch (e: Exception) { }
        }
    }

    private fun loadData() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                binding.swipeRefresh.isRefreshing = true

                // Load featured products
                val productsResponse = RetrofitClient.getApiService().getFeaturedProducts()
                if (productsResponse.isSuccessful) {
                    productAdapter.submitList(productsResponse.body()?.data ?: emptyList())
                }

                // Load branches
                val branchResponse = RetrofitClient.getApiService().getBranches()
                if (branchResponse.isSuccessful) {
                    branchAdapter.submitList(branchResponse.body()?.data?.items ?: emptyList())
                }

                // Load cart data to update product badges
                loadCartData()

            } catch (e: Exception) {
                // Handle error silently for now
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadCartData()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
