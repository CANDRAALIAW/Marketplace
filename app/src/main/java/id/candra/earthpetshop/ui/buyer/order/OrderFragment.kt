package id.candra.earthpetshop.ui.buyer.order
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
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.model.Order
import id.candra.earthpetshop.databinding.FragmentOrderBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import android.view.LayoutInflater as LI
import android.view.ViewGroup as VG
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import id.candra.earthpetshop.databinding.ItemOrderBinding

class OrderFragment : Fragment() {

    private var _binding: FragmentOrderBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentOrderBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val adapter = OrderAdapter { order ->
            val intent = Intent(requireContext(), OrderDetailActivity::class.java)
            intent.putExtra("order_id", order.orderId)
            startActivity(intent)
        }

        binding.rvOrders.apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter  = adapter
        }

        binding.swipeRefresh.setOnRefreshListener { loadOrders(adapter) }
        loadOrders(adapter)
    }

    override fun onResume() {
        super.onResume()
        (binding.rvOrders.adapter as? OrderAdapter)?.let { adapter ->
            loadOrders(adapter)
        }
    }

    private fun loadOrders(adapter: OrderAdapter) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                binding.swipeRefresh.isRefreshing = true
                val response = RetrofitClient.getApiService().getOrders()
                if (response.isSuccessful) {
                    val orders = response.body()?.data?.items ?: emptyList()
                    adapter.submitList(orders)
                    binding.tvEmpty.visibility = if (orders.isEmpty()) View.VISIBLE else View.GONE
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

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}

class OrderAdapter(private val onClick: (Order) -> Unit) :
    ListAdapter<Order, OrderAdapter.VH>(DiffCB()) {

    inner class VH(val b: ItemOrderBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(o: Order) {
            b.tvOrderCode.text   = "#${o.orderCode}"
            b.tvBranchName.text  = o.branch?.namaBranch ?: ""
            b.tvStatus.text      = o.status.toStatusLabel()
            b.tvStatus.setBackgroundColor(o.status.toStatusColor(b.root.context))
            b.tvTotal.text       = (o.totalHarga + o.ongkir).toRupiah()
            b.tvItemCount.text   = "${o.items?.size ?: 0} item"
            b.root.setOnClickListener { onClick(o) }
        }
    }

    override fun onCreateViewHolder(p: VG, v: Int) = VH(ItemOrderBinding.inflate(LI.from(p.context), p, false))
    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))
    class DiffCB : DiffUtil.ItemCallback<Order>() {
        override fun areItemsTheSame(a: Order, b: Order) = a.orderId == b.orderId
        override fun areContentsTheSame(a: Order, b: Order) = a == b
    }
}
