package id.candra.earthpetshop.ui.buyer.home

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.navigation.fragment.findNavController
import androidx.viewpager2.widget.ViewPager2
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
    private lateinit var bestSellerAdapter: ProductAdapter
    private lateinit var branchAdapter: BranchAdapter

    // Banner auto-scroll
    private val bannerHandler = Handler(Looper.getMainLooper())
    private var bannerRunnable: Runnable? = null
    private var currentBannerPage = 0
    private val bannerItems = listOf(
        BannerItem(
            title           = "Halo, Cat Lover!",
            subtitle        = "Lengkapi kebutuhan kucing kesayanganmu",
            ctaText         = "Belanja Sekarang →",
            backgroundColor = "#FFF0F5",
            titleColor      = "#E91E8C",
            subtitleColor   = "#6B5775",
            ctaBgColor      = "#E91E8C",
            ctaTextColor    = "#FFFFFF"
        ),
        BannerItem(
            title           = "Diskon Spesial!",
            subtitle        = "Dapatkan penawaran terbaik hari ini",
            ctaText         = "Lihat Promo →",
            backgroundColor = "#FFF8E1",
            titleColor      = "#B45309",
            subtitleColor   = "#78350F",
            ctaBgColor      = "#D97706",
            ctaTextColor    = "#FFFFFF"
        ),
        BannerItem(
            title           = "Produk Premium",
            subtitle        = "Kualitas terjamin untuk si meong",
            ctaText         = "Jelajahi →",
            backgroundColor = "#E6F4EA",
            titleColor      = "#15803D",
            subtitleColor   = "#166534",
            ctaBgColor      = "#16A34A",
            ctaTextColor    = "#FFFFFF"
        )
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupBannerCarousel()
        setupAdapters()
        loadData()

        binding.swipeRefresh.setOnRefreshListener { loadData() }
        binding.etSearch.setOnClickListener {
            val bundle = Bundle().apply {
                putBoolean("from_search", true)
            }
            findNavController().navigate(R.id.catalogFragment, bundle)
        }

        binding.layoutCart.setOnClickListener {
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

        // "Lihat Semua" terlaris → katalog sort by terlaris
        binding.tvSemuaTerlaris.setOnClickListener {
            val bundle = Bundle().apply { putString("sort", "terlaris") }
            findNavController().navigate(R.id.catalogFragment, bundle)
        }

        val user = TokenManager(requireContext()).getUser()
        binding.tvGreeting.text = "Halo, ${user?.nama?.split(" ")?.firstOrNull() ?: "Pengguna"}! 👋"
    }

    // ══════════════════════════════════════════════════════════════
    //  BANNER CAROUSEL
    // ══════════════════════════════════════════════════════════════

    private fun setupBannerCarousel() {
        val bannerAdapter = BannerAdapter(bannerItems)
        binding.bannerViewPager.adapter = bannerAdapter

        // Dot indicators
        setupBannerDots(bannerItems.size)

        binding.bannerViewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                currentBannerPage = position
                updateBannerDots(position)
                // Reset auto-scroll timer on manual swipe
                bannerRunnable?.let { bannerHandler.removeCallbacks(it) }
                startBannerAutoScroll()
            }
        })

        startBannerAutoScroll()
    }

    private fun setupBannerDots(count: Int) {
        binding.bannerDots.removeAllViews()
        val density = resources.displayMetrics.density
        repeat(count) { i ->
            val dot = View(requireContext()).apply {
                val dotSize   = (8 * density).toInt()
                val margin    = (4 * density).toInt()
                layoutParams = ViewGroup.MarginLayoutParams(dotSize, dotSize).apply {
                    setMargins(margin, 0, margin, 0)
                }
                val gd = GradientDrawable().apply {
                    shape  = GradientDrawable.OVAL
                    setColor(if (i == 0) 0xFFE91E8C.toInt() else 0x66FFFFFF.toInt())
                }
                background = gd
            }
            binding.bannerDots.addView(dot)
        }
    }

    private fun updateBannerDots(selectedIndex: Int) {
        for (i in 0 until binding.bannerDots.childCount) {
            val dot = binding.bannerDots.getChildAt(i)
            val color = if (i == selectedIndex) 0xFFE91E8C.toInt() else 0x66FFFFFF.toInt()
            (dot.background as? GradientDrawable)?.setColor(color)
        }
    }

    private fun startBannerAutoScroll() {
        bannerRunnable = Runnable {
            val nextPage = (currentBannerPage + 1) % bannerItems.size
            binding.bannerViewPager.setCurrentItem(nextPage, true)
            bannerRunnable?.let { bannerHandler.postDelayed(it, 3000) }
        }
        bannerRunnable?.let { bannerHandler.postDelayed(it, 3000) }
    }

    private fun stopBannerAutoScroll() {
        bannerRunnable?.let { bannerHandler.removeCallbacks(it) }
    }

    // ══════════════════════════════════════════════════════════════
    //  ADAPTERS & DATA
    // ══════════════════════════════════════════════════════════════

    private fun navigateToCatalog(categoryId: Int) {
        val bundle = Bundle().apply {
            putInt("category_id", categoryId)
        }
        findNavController().navigate(R.id.catalogFragment, bundle)
    }

    private fun setupAdapters() {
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
        binding.rvFeaturedProducts.apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            adapter = productAdapter
            isNestedScrollingEnabled = false
        }

        // Best seller — horizontal scroll, reuse ProductAdapter
        bestSellerAdapter = ProductAdapter(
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
        binding.rvBestSeller.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = bestSellerAdapter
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
                    val cartMap = mutableMapOf<Int, Pair<Int, Int>>()
                    cart.branches.forEach { branchGroup ->
                        branchGroup.items.forEach { item ->
                            cartMap[item.productId] = Pair(item.qty, item.cartItemId)
                        }
                    }
                    productAdapter.setCartData(cartMap)
                    bestSellerAdapter.setCartData(cartMap)
                    updateCartBadge(cart.itemCount)
                }
            } catch (e: Exception) { }
        }
    }

    private fun updateCartBadge(count: Int) {
        if (count > 0) {
            binding.tvCartBadge.text = count.toString()
            if (binding.tvCartBadge.visibility != View.VISIBLE) {
                binding.tvCartBadge.visibility = View.VISIBLE
                binding.tvCartBadge.scaleX = 0f
                binding.tvCartBadge.scaleY = 0f
                binding.tvCartBadge.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(200)
                    .start()
            }
        } else {
            binding.tvCartBadge.visibility = View.GONE
        }
    }

    private fun addToCart(product: Product) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().addToCart(
                    mapOf("product_id" to product.productId, "qty" to 1)
                )
                if (response.isSuccessful) {
                    binding.layoutCart.animate()
                        .scaleX(1.3f).scaleY(1.3f)
                        .setDuration(150)
                        .withEndAction {
                            binding.layoutCart.animate()
                                .scaleX(1.0f).scaleY(1.0f)
                                .setDuration(150)
                                .start()
                        }
                        .start()
                    loadCartData()
                }
            } catch (e: Exception) { }
        }
    }

    private fun updateCartQty(cartItemId: Int, qty: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().updateCart(cartItemId, mapOf("qty" to qty))
                if (response.isSuccessful) { loadCartData() }
            } catch (e: Exception) { }
        }
    }

    private fun removeCartItem(cartItemId: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().removeFromCart(cartItemId)
                if (response.isSuccessful) { loadCartData() }
            } catch (e: Exception) { }
        }
    }

    private fun loadData() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                binding.swipeRefresh.isRefreshing = true

                // Featured products
                val productsResponse = RetrofitClient.getApiService().getFeaturedProducts()
                if (productsResponse.isSuccessful) {
                    productAdapter.submitList(productsResponse.body()?.data ?: emptyList())
                }

                // Best sellers — sort by terjual
                val bestSellerResponse = RetrofitClient.getApiService().getProducts(sort = "terlaris", page = 1)
                if (bestSellerResponse.isSuccessful) {
                    bestSellerAdapter.submitList(bestSellerResponse.body()?.data?.items ?: emptyList())
                }

                // Branches
                val branchResponse = RetrofitClient.getApiService().getBranches()
                if (branchResponse.isSuccessful) {
                    branchAdapter.submitList(branchResponse.body()?.data?.items ?: emptyList())
                }

                loadCartData()
                loadWishlistData()

            } catch (e: Exception) {
                // handle silently
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    private fun loadWishlistData() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().getWishlist()
                if (response.isSuccessful && response.body()?.success == true) {
                    val ids = response.body()!!.data?.map { it.productId }?.toSet() ?: emptySet()
                    productAdapter.setWishlistData(ids)
                    bestSellerAdapter.setWishlistData(ids)
                }
            } catch (e: Exception) {}
        }
    }

    private fun toggleWishlist(product: Product) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().toggleWishlist(mapOf("product_id" to product.productId))
                if (response.isSuccessful) { loadWishlistData() }
            } catch (e: Exception) {}
        }
    }

    override fun onResume() {
        super.onResume()
        loadCartData()
        loadWishlistData()
        startBannerAutoScroll()
    }

    override fun onPause() {
        super.onPause()
        stopBannerAutoScroll()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        stopBannerAutoScroll()
        _binding = null
    }
}
