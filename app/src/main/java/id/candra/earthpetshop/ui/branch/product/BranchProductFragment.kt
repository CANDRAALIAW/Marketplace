package id.candra.earthpetshop.ui.branch.product

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.databinding.FragmentBranchProductBinding
import id.candra.earthpetshop.ui.common.ProductAdapter
import kotlinx.coroutines.launch

class BranchProductFragment : Fragment() {

    private var _binding: FragmentBranchProductBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBranchProductBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val adapter = ProductAdapter { product ->
            // Navigate to edit product
            val intent = android.content.Intent(requireContext(), AddEditProductActivity::class.java)
            intent.putExtra("product_id", product.productId)
            startActivity(intent)
        }

        binding.rvProducts.apply {
            layoutManager = androidx.recyclerview.widget.GridLayoutManager(requireContext(), 2)
            this.adapter  = adapter
        }

        binding.fabAdd.setOnClickListener {
            startActivity(android.content.Intent(requireContext(), AddEditProductActivity::class.java))
        }

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                binding.progressBar.visibility = View.VISIBLE
                val response = RetrofitClient.getApiService().getBranchProducts()
                if (response.isSuccessful) {
                    val products = response.body()?.data?.items ?: emptyList()
                    adapter.submitList(products)
                    binding.tvEmpty.visibility = if (products.isEmpty()) View.VISIBLE else View.GONE
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                binding.progressBar.visibility = View.GONE
            }
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
