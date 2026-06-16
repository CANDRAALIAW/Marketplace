package id.candra.earthpetshop.ui.buyer.catalog

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.navigation.fragment.findNavController
import com.google.android.material.chip.Chip
import id.candra.earthpetshop.R
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.databinding.FragmentCatalogBinding
import id.candra.earthpetshop.ui.buyer.product.ProductDetailActivity
import id.candra.earthpetshop.ui.common.ProductAdapter
import android.widget.Toast
import id.candra.earthpetshop.data.model.Product
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class CatalogFragment : Fragment() {

    private var _binding: FragmentCatalogBinding? = null
    private val binding get() = _binding!!
    private lateinit var productAdapter: ProductAdapter

    private var searchJob: Job? = null
    private var currentSearch: String? = null
    private var currentCategoryId: Int? = null
    private var currentSort: String? = null
    private var currentMinPrice: Double? = null
    private var currentMaxPrice: Double? = null
    private var currentKota: String? = null
    private var currentPage = 1
    private var isLastPage = false
    private var isFilterPanelVisible = true

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCatalogBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Read arguments from home quick chips if present
        currentCategoryId = arguments?.getInt("category_id")?.takeIf { it != 0 }
        val fromSearch = arguments?.getBoolean("from_search") ?: false

        // Show back button if opened from Home page (either via search or categories)
        if (fromSearch || currentCategoryId != null) {
            binding.btnBack.visibility = View.VISIBLE
            binding.btnBack.setOnClickListener {
                findNavController().navigate(R.id.homeFragment)
            }
        } else {
            binding.btnBack.visibility = View.GONE
        }

        setupRecyclerView()
        setupSearch()
        setupSortChips()
        setupFabFilter()
        loadCategories()
        loadProducts()
    }

    private fun setupRecyclerView() {
        productAdapter = ProductAdapter(
            onAddToCart = { product -> addToCart(product) },
            onUpdateQty = { _, cartItemId, newQty -> updateCartQty(cartItemId, newQty) },
            onRemoveFromCart = { _, cartItemId -> removeCartItem(cartItemId) },
            onWishlistClick = { product -> toggleWishlist(product) },
            onClick = { product ->
                val intent = Intent(requireContext(), ProductDetailActivity::class.java)
                intent.putExtra("product_id", product.productId)
                startActivity(intent)
            }
        )
        binding.rvProducts.apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            adapter = productAdapter
        }
    }

    private fun setupFabFilter() {
        binding.fabFilter.setOnClickListener {
            isFilterPanelVisible = !isFilterPanelVisible
            binding.filterPanel.visibility = if (isFilterPanelVisible) View.VISIBLE else View.GONE
            // Rotate FAB icon for open/close indication
            binding.fabFilter.animate()
                .rotation(if (isFilterPanelVisible) 0f else 45f)
                .setDuration(250)
                .start()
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

    private fun setupSearch() {
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                searchJob?.cancel()
                searchJob = viewLifecycleOwner.lifecycleScope.launch {
                    delay(500) // Debounce
                    currentSearch = s?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                    resetAndLoad()
                }
            }
        })
    }

    private fun setupSortChips() {
        val sortOptions = listOf(
            "Terbaru" to null,
            "Harga ↑" to "price_asc",
            "Harga ↓" to "price_desc",
            "Rating" to "rating",
            "Terlaris" to "terlaris"
        )

        sortOptions.forEach { (label, sort) ->
            val chip = Chip(requireContext()).apply {
                text = label
                isCheckable = true
                setOnClickListener {
                    currentSort = sort
                    resetAndLoad()
                }
            }
            binding.chipGroupSort.addView(chip)
        }
    }

    private fun loadCategories() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().getCategories()
                if (response.isSuccessful) {
                    val categories = response.body()?.data ?: emptyList()

                    val allChip = Chip(requireContext()).apply {
                        text = "Semua"
                        isCheckable = true
                        isChecked = (currentCategoryId == null)
                        setOnClickListener {
                            currentCategoryId = null
                            resetAndLoad()
                        }
                    }
                    binding.chipGroupCategory.addView(allChip)

                    categories.forEach { cat ->
                        val chip = Chip(requireContext()).apply {
                            text = cat.nama
                            isCheckable = true
                            isChecked = (cat.id == currentCategoryId)
                            setOnClickListener {
                                currentCategoryId = cat.id
                                resetAndLoad()
                            }
                        }
                        binding.chipGroupCategory.addView(chip)
                    }
                }
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    private fun resetAndLoad() {
        currentPage  = 1
        isLastPage   = false
        productAdapter.submitList(emptyList())
        loadProducts()
    }

    private fun loadProducts() {
        if (isLastPage) return

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                binding.progressBar.visibility = View.VISIBLE

                val response = RetrofitClient.getApiService().getProducts(
                    search     = currentSearch,
                    categoryId = currentCategoryId,
                    minPrice   = currentMinPrice,
                    maxPrice   = currentMaxPrice,
                    kota       = currentKota,
                    sort       = currentSort,
                    page       = currentPage
                )

                if (response.isSuccessful) {
                    val paginatedData = response.body()?.data
                    val items = paginatedData?.items ?: emptyList()

                    if (currentPage == 1) {
                        productAdapter.submitList(items)
                    } else {
                        val currentList = productAdapter.currentList.toMutableList()
                        currentList.addAll(items)
                        productAdapter.submitList(currentList)
                    }

                    isLastPage = (paginatedData?.currentPage ?: 1) >= (paginatedData?.lastPage ?: 1)
                    currentPage++

                    binding.tvEmpty.visibility = if (items.isEmpty() && currentPage == 2) View.VISIBLE else View.GONE
                    
                    // Update cart badges
                    loadCartData()
                    loadWishlistData()
                }
            } catch (e: Exception) {
                // ignore
            } finally {
                binding.progressBar.visibility = View.GONE
            }
        }
    }

    private fun loadWishlistData() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().getWishlist()
                if (response.isSuccessful && response.body()?.success == true) {
                    val wishlistItems = response.body()!!.data ?: emptyList()
                    val ids = wishlistItems.map { it.productId }.toSet()
                    productAdapter.setWishlistData(ids)
                }
            } catch (e: Exception) {}
        }
    }

    private fun toggleWishlist(product: Product) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().toggleWishlist(mapOf("product_id" to product.productId))
                if (response.isSuccessful) {
                    loadWishlistData()
                }
            } catch (e: Exception) {}
        }
    }

    override fun onResume() {
        super.onResume()
        loadCartData()
        loadWishlistData()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
