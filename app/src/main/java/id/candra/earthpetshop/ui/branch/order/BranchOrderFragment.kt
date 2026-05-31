package id.candra.earthpetshop.ui.branch.order
import id.candra.earthpetshop.util.*

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.model.Order
import id.candra.earthpetshop.databinding.FragmentBranchOrderBinding
import id.candra.earthpetshop.databinding.ItemBranchOrderBinding
import id.candra.earthpetshop.ui.chat.ChatActivity
import kotlinx.coroutines.launch

class BranchOrderFragment : Fragment() {

    private var _binding: FragmentBranchOrderBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBranchOrderBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val adapter = BranchOrderAdapter { order ->
            showStatusDialog(order)
        }

        binding.rvOrders.apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        binding.swipeRefresh.setOnRefreshListener { loadOrders(adapter) }
        loadOrders(adapter)
    }
    override fun onResume() {
        super.onResume()
        (binding.rvOrders.adapter as? BranchOrderAdapter)?.let { adapter ->
            loadOrders(adapter)
        }
    }
    private fun loadOrders(adapter: BranchOrderAdapter) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                binding.swipeRefresh.isRefreshing = true
                val response = RetrofitClient.getApiService().getBranchOrders()
                if (response.isSuccessful) {
                    val orders = response.body()?.data?.items ?: emptyList()
                    adapter.submitList(orders)
                    binding.tvEmpty.visibility = if (orders.isEmpty()) View.VISIBLE else View.GONE
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    private fun showStatusDialog(order: Order) {
        val options    = arrayOf("Proses", "Kirim", "Selesai", "Batalkan")
        val statusKeys = arrayOf("diproses", "dikirim", "selesai", "dibatalkan")

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Update Status Pesanan #${order.orderCode}")
            .setItems(options) { _, which ->
                updateStatus(order.orderId, statusKeys[which])
            }
            .show()
    }

    private fun updateStatus(orderId: Int, status: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().updateOrderStatus(orderId, mapOf("status" to status))
                if (response.isSuccessful) {
                    Toast.makeText(requireContext(), "Status diperbarui", Toast.LENGTH_SHORT).show()
                    (binding.rvOrders.adapter as? BranchOrderAdapter)?.let { adapter ->
                        loadOrders(adapter)
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}

class BranchOrderAdapter(private val onUpdateStatus: (Order) -> Unit) :
    ListAdapter<Order, BranchOrderAdapter.VH>(DiffCB()) {

    inner class VH(val b: ItemBranchOrderBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(o: Order) {
            b.tvOrderCode.text  = "#${o.orderCode}"
            b.tvCustomer.text   = o.user?.nama ?: ""
            b.tvStatus.text     = o.status.toStatusLabel()
            b.tvStatus.setBackgroundColor(o.status.toStatusColor(b.tvStatus.context))
            b.tvTotal.text      = (o.totalHarga + o.ongkir).toRupiah()
            b.tvItemCount.text  = "${o.items?.size ?: 0} item"
            b.btnUpdateStatus.setOnClickListener { onUpdateStatus(o) }
            b.btnChatCustomer.setOnClickListener {
                val context = b.btnChatCustomer.context
                val intent = Intent(context, ChatActivity::class.java).apply {
                    putExtra("USER_ID", o.userId)
                    putExtra("USER_NAME", o.user?.nama ?: "Pembeli")
                    putExtra("ORDER_CODE", o.orderCode)
                    putExtra("ORDER_SUMMARY", "${o.items?.size ?: 0} item • ${(o.totalHarga + o.ongkir).toRupiah()}")
                    putExtra("ORDER_STATUS", o.status)
                    putExtra("ORDER_PRODUCT_IMAGE", o.items?.firstOrNull()?.product?.gambar)
                }
                context.startActivity(intent)
            }

            if (o.unreadChatsCount > 0) {
                b.tvChatBadge.visibility = View.VISIBLE
                b.tvChatBadge.text = o.unreadChatsCount.toString()
            } else {
                b.tvChatBadge.visibility = View.GONE
            }
        }
    }

    override fun onCreateViewHolder(p: ViewGroup, v: Int) =
        VH(ItemBranchOrderBinding.inflate(LayoutInflater.from(p.context), p, false))
    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    class DiffCB : DiffUtil.ItemCallback<Order>() {
        override fun areItemsTheSame(a: Order, b: Order) = a.orderId == b.orderId
        override fun areContentsTheSame(a: Order, b: Order) = a == b
    }
}
