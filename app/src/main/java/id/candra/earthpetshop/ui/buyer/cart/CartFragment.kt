package id.candra.earthpetshop.ui.buyer.cart
import id.candra.earthpetshop.util.*

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import id.candra.earthpetshop.R
import androidx.navigation.fragment.findNavController
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.model.CartBranchGroup
import id.candra.earthpetshop.databinding.FragmentCartBinding
import id.candra.earthpetshop.ui.buyer.order.CheckoutActivity
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

class CartFragment : Fragment() {

    private var _binding: FragmentCartBinding? = null
    private val binding get() = _binding!!
    private lateinit var cartAdapter: CartBranchAdapter
    private var cartBranches: List<CartBranchGroup> = emptyList()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCartBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        cartAdapter = CartBranchAdapter(
            onQtyChange = { itemId, qty -> updateCartItem(itemId, qty) },
            onRemove    = { itemId -> removeCartItem(itemId) }
        )
        binding.rvCart.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = cartAdapter
        }

        binding.btnCheckout.setOnClickListener { goToCheckout() }
        binding.swipeRefresh.setOnRefreshListener { loadCart() }
        binding.btnBack.setOnClickListener {
            findNavController().navigate(R.id.homeFragment)
        }

        loadCart()
    }

    private fun loadCart() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                binding.swipeRefresh.isRefreshing = true
                val response = RetrofitClient.getApiService().getCart()

                if (response.isSuccessful && response.body()?.success == true) {
                    val data = response.body()!!.data!!
                    cartBranches = data.branches

                    cartAdapter.submitList(cartBranches)
                    binding.tvGrandTotal.text  = data.grandTotal.toRupiah()
                    binding.tvItemCount.text   = "${data.itemCount} item"

                    val isEmpty = data.itemCount == 0
                    binding.emptyLayout.visibility  = if (isEmpty) View.VISIBLE else View.GONE
                    binding.contentLayout.visibility = if (isEmpty) View.GONE else View.VISIBLE
                    binding.btnCheckout.isEnabled = !isEmpty
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    private fun updateCartItem(itemId: Int, qty: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                RetrofitClient.getApiService().updateCart(itemId, mapOf("qty" to qty))
                loadCart()
            } catch (e: Exception) { }
        }
    }

    private fun removeCartItem(itemId: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                RetrofitClient.getApiService().removeFromCart(itemId)
                loadCart()
            } catch (e: Exception) { }
        }
    }

    private fun goToCheckout() {
        startActivity(Intent(requireContext(), CheckoutActivity::class.java))
    }

    override fun onResume() {
        super.onResume()
        loadCart()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
