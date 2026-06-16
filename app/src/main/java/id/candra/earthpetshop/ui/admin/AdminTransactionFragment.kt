package id.candra.earthpetshop.ui.admin

import id.candra.earthpetshop.util.*
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import id.candra.earthpetshop.R
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.model.Order
import id.candra.earthpetshop.databinding.FragmentAdminTransactionBinding
import kotlinx.coroutines.launch

class AdminTransactionFragment : Fragment() {

    private var _binding: FragmentAdminTransactionBinding? = null
    private val binding get() = _binding!!
    private var currentFilter: String? = null
    private var isLoading = false
    private var currentPage = 1
    private var hasMorePages = true
    private val orderList = mutableListOf<Order>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminTransactionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupFilterToggle()

        binding.swipeRefresh.setOnRefreshListener { refreshData() }

        loadTransactions()
    }

    private fun setupRecyclerView() {
        binding.rvTransactions.layoutManager = LinearLayoutManager(requireContext())

        binding.rvTransactions.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                val layoutManager = recyclerView.layoutManager as LinearLayoutManager
                val lastVisible = layoutManager.findLastVisibleItemPosition()
                if (!isLoading && hasMorePages && lastVisible >= orderList.size - 3) {
                    currentPage++
                    loadTransactions(append = true)
                }
            }
        })
    }

    private fun setupFilterToggle() {
        binding.toggleFilterStatus.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            currentFilter = when (checkedId) {
                R.id.btnFilterAll      -> null
                R.id.btnFilterPending  -> "pending"
                R.id.btnFilterDibayar  -> "dibayar"
                R.id.btnFilterDiproses -> "diproses"
                R.id.btnFilterSelesai  -> "selesai"
                else -> null
            }
            refreshData()
        }
    }

    private fun refreshData() {
        currentPage = 1
        hasMorePages = true
        orderList.clear()
        loadTransactions()
    }

    private fun loadTransactions(append: Boolean = false) {
        if (isLoading) return
        isLoading = true

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                if (!append) binding.swipeRefresh.isRefreshing = true

                val response = RetrofitClient.getApiService().getAdminTransactions(
                    status = currentFilter,
                    page = currentPage
                )

                if (response.isSuccessful && response.body() != null) {
                    val items = response.body()!!.data?.items ?: emptyList()
                    val lastPage = response.body()!!.data?.lastPage ?: 1
                    hasMorePages = currentPage < lastPage

                    if (append) {
                        orderList.addAll(items)
                    } else {
                        orderList.clear()
                        orderList.addAll(items)
                    }

                    binding.tvEmpty.visibility = if (orderList.isEmpty()) View.VISIBLE else View.GONE
                    renderOrders()
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                isLoading = false
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    private fun renderOrders() {
        val adapter = AdminTransactionAdapter(orderList) { order ->
            showOrderDetailDialog(order.orderId)
        }
        binding.rvTransactions.adapter = adapter
    }

    private fun showOrderDetailDialog(orderId: Int) {
        // Show a bottom sheet with order detail
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().getOrder(orderId)
                if (response.isSuccessful && response.body()?.success == true) {
                    val order = response.body()!!.data!!
                    val context = requireContext()
                    val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(context)
                    val container = android.widget.LinearLayout(context).apply {
                        orientation = android.widget.LinearLayout.VERTICAL
                        setPadding(64, 64, 64, 80)
                    }
                    val tvTitle = android.widget.TextView(context).apply {
                        text = "Detail Transaksi"
                        textSize = 18f
                        setTypeface(null, android.graphics.Typeface.BOLD)
                        setTextColor(context.getColor(R.color.text_primary))
                        setPadding(0, 0, 0, 32)
                    }
                    container.addView(tvTitle)
                    listOf(
                        "Kode Pesanan: #${order.orderCode}",
                        "Pelanggan: ${order.user?.nama ?: "Anonim"}",
                        "Cabang: ${order.branch?.namaBranch ?: "-"}",
                        "Total: ${(order.totalHarga + order.ongkir).toRupiah()}",
                        "Status: ${order.status.toStatusLabel()}"
                    ).forEach { text ->
                        android.widget.TextView(context).apply {
                            this.text = text
                            textSize = 14f
                            setTextColor(context.getColor(R.color.text_primary))
                            setPadding(0, 0, 0, 16)
                        }.also { container.addView(it) }
                    }

                    // Tampilkan foto bukti pembayaran jika ada
                    val bukti = order.payment?.buktiPembayaran
                    if (!bukti.isNullOrEmpty()) {
                        android.widget.TextView(context).apply {
                            text = "Bukti Pembayaran:"
                            textSize = 14f
                            setTypeface(null, android.graphics.Typeface.BOLD)
                            setTextColor(context.getColor(R.color.text_primary))
                            setPadding(0, 16, 0, 8)
                        }.also { container.addView(it) }

                        android.widget.ImageView(context).apply {
                            layoutParams = android.widget.LinearLayout.LayoutParams(
                                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                                (240 * context.resources.displayMetrics.density).toInt()
                            ).apply {
                                bottomMargin = 16
                            }
                            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                            loadFromServer(bukti)
                        }.also { container.addView(it) }
                    }

                    dialog.setContentView(container)
                    dialog.show()
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Gagal memuat detail", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}

class AdminTransactionAdapter(
    private val orders: List<Order>,
    private val onClick: (Order) -> Unit
) : RecyclerView.Adapter<AdminTransactionAdapter.VH>() {

    inner class VH(val view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_recent_order, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val order = orders[position]
        val ctx = holder.view.context
        holder.view.findViewById<android.widget.TextView>(R.id.tvOrderCode).text = "#${order.orderCode}"
        holder.view.findViewById<android.widget.TextView>(R.id.tvCustomer).text =
            "${order.user?.nama ?: "Anonim"} • ${order.branch?.namaBranch ?: "-"}"
        holder.view.findViewById<android.widget.TextView>(R.id.tvTotal).text =
            (order.totalHarga + order.ongkir).toRupiah()
        val tvStatus = holder.view.findViewById<android.widget.TextView>(R.id.tvStatus)
        tvStatus.text = order.status.toStatusLabel()
        tvStatus.setBackgroundColor(order.status.toStatusColor(ctx))
        holder.view.setOnClickListener { onClick(order) }
    }

    override fun getItemCount() = orders.size
}
