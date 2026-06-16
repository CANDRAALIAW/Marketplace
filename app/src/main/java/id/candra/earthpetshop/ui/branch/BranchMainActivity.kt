package id.candra.earthpetshop.ui.branch
import id.candra.earthpetshop.util.*

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import id.candra.earthpetshop.R
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.databinding.ActivityBranchMainBinding
import id.candra.earthpetshop.databinding.FragmentBranchDashboardBinding
import id.candra.earthpetshop.ui.auth.LoginActivity
import id.candra.earthpetshop.ui.branch.order.BranchOrderFragment
import id.candra.earthpetshop.ui.branch.product.BranchProductFragment
import id.candra.earthpetshop.ui.branch.product.AddEditProductActivity
import id.candra.earthpetshop.ui.chat.ChatActivity
import id.candra.earthpetshop.ui.chat.ChatListActivity
import id.candra.earthpetshop.data.model.Order
import kotlinx.coroutines.launch

class BranchMainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBranchMainBinding
    private lateinit var tokenManager: TokenManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBranchMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        tokenManager = TokenManager(this)
        RetrofitClient.init(tokenManager)

        showFragment(BranchDashboardFragment())

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_dashboard -> showFragment(BranchDashboardFragment())
                R.id.nav_products  -> showFragment(BranchProductFragment())
                R.id.nav_orders    -> showFragment(BranchOrderFragment())
            }
            true
        }
    }

    private fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.branchNavHost, fragment)
            .commit()
    }
}

class BranchDashboardFragment : Fragment() {

    private var _binding: FragmentBranchDashboardBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBranchDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val branch = TokenManager(requireContext()).getUser()?.branch
        binding.tvBranchName.text = branch?.namaBranch ?: "Dashboard Cabang"

        // Tombol logout di kanan atas header
        binding.btnBranchLogout.setOnClickListener {
            com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Keluar Akun")
                .setMessage("Apakah Anda yakin ingin keluar dari akun cabang ini?")
                .setPositiveButton("Ya, Keluar") { _, _ ->
                    val context = requireContext()
                    val tokenManager = TokenManager(context)
                    viewLifecycleOwner.lifecycleScope.launch {
                        try { RetrofitClient.getApiService().logout() } catch (e: Exception) { }
                        tokenManager.clear()
                        RetrofitClient.reset()
                        startActivity(Intent(context, LoginActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        })
                    }
                }
                .setNegativeButton("Batal", null)
                .show()
        }

        // Setup Quick Actions Click Listeners
        binding.btnQuickAddProduct.setOnClickListener {
            startActivity(Intent(requireContext(), AddEditProductActivity::class.java))
        }
        binding.btnQuickManageProducts.setOnClickListener {
            (activity as? BranchMainActivity)?.findViewById<BottomNavigationView>(R.id.bottomNav)?.selectedItemId = R.id.nav_products
        }
        binding.btnQuickManageOrders.setOnClickListener {
            (activity as? BranchMainActivity)?.findViewById<BottomNavigationView>(R.id.bottomNav)?.selectedItemId = R.id.nav_orders
        }
        binding.btnQuickChat.setOnClickListener {
            startActivity(Intent(requireContext(), ChatListActivity::class.java))
        }

        loadDashboard()
        binding.swipeRefresh.setOnRefreshListener { loadDashboard() }
    }

    private fun loadDashboard() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                binding.swipeRefresh.isRefreshing = true
                val response = RetrofitClient.getApiService().getBranchDashboard()

                if (response.isSuccessful && response.body()?.success == true) {
                    val data = response.body()!!.data!!
                    binding.tvTotalProduk.text     = data.totalProduk.toString()
                    binding.tvTotalPesanan.text    = data.totalPesanan.toString()
                    binding.tvPendapatan.text      = data.totalPendapatan.toRupiah()
                    binding.tvPesananBaru.text     = data.pesananBaru.toString()

                    // Populate recent orders list
                    val recent = data.recentOrders
                    if (recent.isNotEmpty()) {
                        binding.tvRecentOrdersTitle.visibility = View.VISIBLE
                        binding.cardRecentOrders.visibility = View.VISIBLE
                        binding.layoutRecentOrders.removeAllViews()

                        recent.forEach { order ->
                            val orderView = layoutInflater.inflate(R.layout.item_recent_order, binding.layoutRecentOrders, false)
                            val tvCode = orderView.findViewById<android.widget.TextView>(R.id.tvOrderCode)
                            val tvCust = orderView.findViewById<android.widget.TextView>(R.id.tvCustomer)
                            val tvTot = orderView.findViewById<android.widget.TextView>(R.id.tvTotal)
                            val tvStat = orderView.findViewById<android.widget.TextView>(R.id.tvStatus)

                            tvCode.text = "#${order.orderCode}"
                            tvCust.text = order.user?.nama ?: "Anonim"
                            tvTot.text = order.totalHarga.toRupiah()
                            tvStat.text = order.status.toStatusLabel()
                            tvStat.setBackgroundColor(order.status.toStatusColor(requireContext()))

                            orderView.setOnClickListener {
                                showOrderStatusDialogFromDashboard(order)
                            }
                            binding.layoutRecentOrders.addView(orderView)
                        }
                    } else {
                        binding.tvRecentOrdersTitle.visibility = View.GONE
                        binding.cardRecentOrders.visibility = View.GONE
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    private fun showOrderStatusDialogFromDashboard(order: Order) {
        val options = arrayOf("Hubungi Pembeli (Chat)", "Update Status Pesanan")

        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle("Aksi Pesanan #${order.orderCode}")
            .setItems(options) { _, which ->
                if (which == 0) {
                    val intent = Intent(requireContext(), ChatActivity::class.java).apply {
                        putExtra("USER_ID", order.userId)
                        putExtra("USER_NAME", order.user?.nama ?: "Pembeli")
                        putExtra("ORDER_CODE", order.orderCode)
                        putExtra("ORDER_SUMMARY", "${order.items?.size ?: 0} item • ${(order.totalHarga + order.ongkir).toRupiah()}")
                        putExtra("ORDER_STATUS", order.status)
                        putExtra("ORDER_PRODUCT_IMAGE", order.items?.firstOrNull()?.product?.gambar)
                    }
                    startActivity(intent)
                } else {
                    showStatusUpdateOptionsDialog(order)
                }
            }
            .show()
    }

    private fun showStatusUpdateOptionsDialog(order: Order) {
        val options    = arrayOf("Proses", "Kirim", "Selesai")
        val statusKeys = arrayOf("diproses", "dikirim", "selesai")

        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle("Update Status Pesanan #${order.orderCode}")
            .setItems(options) { _, which ->
                updateOrderStatusFromDashboard(order.orderId, statusKeys[which])
            }
            .show()
    }

    private fun updateOrderStatusFromDashboard(orderId: Int, status: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().updateOrderStatus(orderId, mapOf("status" to status))
                if (response.isSuccessful) {
                    Toast.makeText(requireContext(), "Status diperbarui", Toast.LENGTH_SHORT).show()
                    loadDashboard()
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}

// BranchProfileFragment has been removed since logout is handled directly in bottomNav listener
