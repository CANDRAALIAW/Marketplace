package id.candra.earthpetshop.ui.admin

import id.candra.earthpetshop.util.*
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import id.candra.earthpetshop.R
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.data.model.RevenuePoint
import id.candra.earthpetshop.data.model.BranchRevenue
import id.candra.earthpetshop.databinding.*
import id.candra.earthpetshop.ui.auth.LoginActivity
import id.candra.earthpetshop.ui.buyer.notification.NotifAdapter
import kotlinx.coroutines.launch

class AdminMainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        RetrofitClient.init(TokenManager(this))
        showFragment(AdminDashboardFragment())

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_dashboard    -> showFragment(AdminDashboardFragment())
                R.id.nav_transactions -> showFragment(AdminTransactionFragment())
                R.id.nav_branches     -> showFragment(AdminBranchFragment())
            }
            true
        }
    }

    private fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.adminNavHost, fragment)
            .commit()
    }
}


class AdminDashboardFragment : Fragment() {

    private var _binding: FragmentAdminDashboardBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    private var selectedPeriod: String = "week"
    private var selectedDate: String = ""
    private var selectedMonth: Int = 1
    private var selectedYear: Int = 2026
    private var currentWeeklyRevenue: List<RevenuePoint> = emptyList()
    private var currentPeriodLabel: String = ""
    private var currentBranchRevenues: List<BranchRevenue> = emptyList()
    private var currentSpinnerSelectionIndex: Int = 0

    init {
        val calendar = java.util.Calendar.getInstance()
        selectedYear = calendar.get(java.util.Calendar.YEAR)
        selectedMonth = calendar.get(java.util.Calendar.MONTH) + 1
        selectedDate = String.format("%04d-%02d-%02d", selectedYear, selectedMonth, calendar.get(java.util.Calendar.DAY_OF_MONTH))
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.swipeRefresh.setOnRefreshListener { loadDashboard(selectedPeriod) }
        binding.btnNotification.setOnClickListener { showAdminNotifications() }

        // Tombol logout di kanan atas header
        binding.btnAdminLogout.setOnClickListener {
            com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Keluar Akun")
                .setMessage("Apakah Anda yakin ingin keluar dari akun admin?")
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

        binding.toggleGroupPeriod.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                val period = when (checkedId) {
                    R.id.btnPeriodWeek -> "week"
                    R.id.btnPeriodMonth -> "month"
                    R.id.btnPeriodYear -> "year"
                    else -> "week"
                }
                loadDashboard(period)
            }
        }

        binding.btnSelectPeriodFilter.setOnClickListener {
            showPeriodPickerDialog()
        }

        binding.spinnerViewSelect.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                updateDashboardView(position)
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

        binding.tvShowAllTable.setOnClickListener {
            showChartTableDetailsDialog()
        }

        loadDashboard(selectedPeriod)
    }

    private fun showPeriodPickerDialog() {
        val context = requireContext()
        when (selectedPeriod) {
            "week" -> {
                val calendar = java.util.Calendar.getInstance()
                try {
                    val parts = selectedDate.split("-")
                    if (parts.size == 3) {
                        calendar.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
                    }
                } catch (e: Exception) {}

                android.app.DatePickerDialog(
                    context,
                    { _, year, month, day ->
                        selectedDate = String.format("%04d-%02d-%02d", year, month + 1, day)
                        selectedYear = year
                        selectedMonth = month + 1
                        loadDashboard(selectedPeriod)
                    },
                    calendar.get(java.util.Calendar.YEAR),
                    calendar.get(java.util.Calendar.MONTH),
                    calendar.get(java.util.Calendar.DAY_OF_MONTH)
                ).show()
            }
            "month" -> showMonthYearPickerDialog()
            "year" -> showYearPickerDialog()
        }
    }

    private fun showMonthYearPickerDialog() {
        val context = requireContext()
        val builder = MaterialAlertDialogBuilder(context)
        val dialogView = layoutInflater.inflate(R.layout.dialog_month_year_picker, null)
        val pickerMonth = dialogView.findViewById<android.widget.NumberPicker>(R.id.pickerMonth)
        val pickerYear = dialogView.findViewById<android.widget.NumberPicker>(R.id.pickerYear)

        val months = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "Mei", "Jun", 
            "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
        )
        pickerMonth.minValue = 1
        pickerMonth.maxValue = 12
        pickerMonth.displayedValues = months
        pickerMonth.value = selectedMonth

        pickerYear.minValue = 2020
        pickerYear.maxValue = 2030
        pickerYear.value = selectedYear

        builder.setTitle("Pilih Bulan dan Tahun")
            .setView(dialogView)
            .setPositiveButton("Pilih") { dialog, _ ->
                selectedMonth = pickerMonth.value
                selectedYear = pickerYear.value
                loadDashboard(selectedPeriod)
                dialog.dismiss()
            }
            .setNegativeButton("Batal") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun showYearPickerDialog() {
        val context = requireContext()
        val builder = MaterialAlertDialogBuilder(context)
        val dialogView = layoutInflater.inflate(R.layout.dialog_year_picker, null)
        val pickerYear = dialogView.findViewById<android.widget.NumberPicker>(R.id.pickerYear)

        pickerYear.minValue = 2020
        pickerYear.maxValue = 2030
        pickerYear.value = selectedYear

        builder.setTitle("Pilih Tahun")
            .setView(dialogView)
            .setPositiveButton("Pilih") { dialog, _ ->
                selectedYear = pickerYear.value
                loadDashboard(selectedPeriod)
                dialog.dismiss()
            }
            .setNegativeButton("Batal") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun loadDashboard(period: String = selectedPeriod) {
        selectedPeriod = period
        
        binding.btnSelectPeriodFilter.text = when (period) {
            "week" -> "📅 Pilih Minggu"
            "month" -> "📅 Pilih Bulan"
            "year" -> "📅 Pilih Tahun"
            else -> "📅 Pilih Periode"
        }

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                binding.swipeRefresh.isRefreshing = true
                val response = RetrofitClient.getApiService().getAdminDashboard(
                    filter = period,
                    date = selectedDate,
                    month = selectedMonth,
                    year = selectedYear
                )

                if (response.isSuccessful && response.body()?.success == true) {
                    val data = response.body()!!.data!!
                    binding.tvTotalTransaksi.text   = data.totalTransaksi.toRupiah()
                    binding.tvTotalPesanan.text     = data.totalPesanan.toString()
                    binding.tvTotalProduk.text      = data.totalProduk.toString()
                    binding.tvTotalPengguna.text    = data.totalPengguna.toString()

                    // Update Dynamic Summary Labels
                    val (lblRevenue, lblOrders) = when (period) {
                        "week" -> "Pendapatan Minggu Ini" to "Pesanan Minggu Ini"
                        "month" -> "Pendapatan Bulan Ini" to "Pesanan Bulan Ini"
                        "year" -> "Pendapatan Tahun Ini" to "Pesanan Tahun Ini"
                        else -> "Pendapatan Periode Ini" to "Pesanan Periode Ini"
                    }
                    binding.tvLabelPendapatanPeriode.text = lblRevenue
                    binding.tvLabelPesananPeriode.text = lblOrders

                    // Update Dynamic Summary values
                    binding.tvPendapatanBulan.text = data.periodRevenue.toRupiah()
                    binding.tvPesananHariIni.text = data.periodCompleted.toString()

                    // Update active period range text
                    binding.tvActivePeriodLabel.text = data.periodLabel

                    // Set Chart Data
                    binding.orderChartView.setData(data.weeklyRevenue)

                    // Save data for details modal
                    currentWeeklyRevenue = data.weeklyRevenue
                    currentPeriodLabel = data.periodLabel
                    currentBranchRevenues = data.branchRevenues

                    // Populate Spinner Options
                    val spinnerOptions = listOf("Grafik", "Tabel Total") + data.branchRevenues.map { "Tabel ${it.namaBranch}" }
                    val spinnerAdapter = android.widget.ArrayAdapter(
                        requireContext(),
                        android.R.layout.simple_spinner_item,
                        spinnerOptions
                    ).apply {
                        setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    }
                    binding.spinnerViewSelect.adapter = spinnerAdapter
                    if (currentSpinnerSelectionIndex >= spinnerOptions.size) {
                        currentSpinnerSelectionIndex = 0
                    }
                    binding.spinnerViewSelect.setSelection(currentSpinnerSelectionIndex)
                    updateDashboardView(currentSpinnerSelectionIndex)

                    // Populate recent transactions list
                    val transactionsRes = RetrofitClient.getApiService().getAdminTransactions(page = 1)
                    if (transactionsRes.isSuccessful) {
                        val orders = transactionsRes.body()?.data?.items ?: emptyList()
                        val recent = orders.take(5)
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
                                    showOrderDetailDialog(order.orderId)
                                }

                                binding.layoutRecentOrders.addView(orderView)
                            }
                        } else {
                            binding.tvRecentOrdersTitle.visibility = View.GONE
                            binding.cardRecentOrders.visibility = View.GONE
                        }
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    private fun updateDashboardView(position: Int) {
        currentSpinnerSelectionIndex = position
        when (position) {
            0 -> {
                binding.orderChartView.visibility = View.VISIBLE
                binding.layoutAdminTableContainer.visibility = View.GONE
            }
            1 -> {
                binding.orderChartView.visibility = View.GONE
                binding.layoutAdminTableContainer.visibility = View.VISIBLE
                populateInlineTable(currentWeeklyRevenue)
            }
            else -> {
                binding.orderChartView.visibility = View.GONE
                binding.layoutAdminTableContainer.visibility = View.VISIBLE
                val branchIndex = position - 2
                if (branchIndex in currentBranchRevenues.indices) {
                    populateInlineTable(currentBranchRevenues[branchIndex].points)
                }
            }
        }
    }

    private fun populateInlineTable(points: List<RevenuePoint>) {
        val container = binding.layoutAdminTableContainer
        container.removeAllViews()

        // Inflate Header
        val headerView = layoutInflater.inflate(R.layout.item_chart_header, container, false)
        container.addView(headerView)

        // Inflate Rows
        points.forEach { pt ->
            val rowView = layoutInflater.inflate(R.layout.item_chart_row, container, false)
            val tvLabel = rowView.findViewById<android.widget.TextView>(R.id.tvRowLabel)
            val tvCompleted = rowView.findViewById<android.widget.TextView>(R.id.tvRowCompleted)
            val tvCancelled = rowView.findViewById<android.widget.TextView>(R.id.tvRowCancelled)
            val tvTotalCount = rowView.findViewById<android.widget.TextView>(R.id.tvRowTotalCount)
            val tvTotal = rowView.findViewById<android.widget.TextView>(R.id.tvRowTotal)

            var labelText = if (pt.label.isNotEmpty()) pt.label else pt.date
            if (labelText.contains("-") && labelText.length >= 8) {
                val parts = labelText.split("-")
                if (parts.size == 3) {
                    labelText = parts[2]
                }
            }
            tvLabel.text = labelText
            tvCompleted.text = pt.count.toString()
            tvCancelled.text = pt.cancelled.toString()
            tvTotalCount.text = (pt.count + pt.cancelled).toString()
            tvTotal.text = pt.total.toRupiah()

            container.addView(rowView)
        }
    }

    private fun showOrderDetailDialog(orderId: Int) {
        val context = requireContext()
        val dialog = BottomSheetDialog(context)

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

        val tvCode = android.widget.TextView(context).apply {
            textSize = 14f
            setTextColor(context.getColor(R.color.text_primary))
            setPadding(0, 0, 0, 16)
        }
        container.addView(tvCode)

        val tvCustomer = android.widget.TextView(context).apply {
            textSize = 14f
            setTextColor(context.getColor(R.color.text_primary))
            setPadding(0, 0, 0, 16)
        }
        container.addView(tvCustomer)

        val tvAmount = android.widget.TextView(context).apply {
            textSize = 14f
            setTextColor(context.getColor(R.color.text_primary))
            setPadding(0, 0, 0, 16)
        }
        container.addView(tvAmount)

        val tvStatusView = android.widget.TextView(context).apply {
            textSize = 14f
            setTextColor(context.getColor(R.color.text_primary))
            setPadding(0, 0, 0, 32)
        }
        container.addView(tvStatusView)

        val btnConfirmRefund = com.google.android.material.button.MaterialButton(context).apply {
            text = "Konfirmasi Refund"
            textSize = 14f
            setTextColor(context.getColor(R.color.white))
            backgroundTintList = android.content.res.ColorStateList.valueOf(context.getColor(R.color.error))
            cornerRadius = (12 * resources.displayMetrics.density).toInt()
            visibility = View.GONE
            insetTop = 0
            insetBottom = 0
        }
        container.addView(btnConfirmRefund)

        dialog.setContentView(container)
        dialog.show()

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().getOrder(orderId)
                if (response.isSuccessful && response.body()?.success == true) {
                    val order = response.body()!!.data!!

                    tvCode.text = "Kode Pesanan: #${order.orderCode}"
                    tvCustomer.text = "Pelanggan: ${order.user?.nama ?: "Anonim"}"
                    tvAmount.text = "Total Transaksi: ${(order.totalHarga + order.ongkir).toRupiah()}"
                    tvStatusView.text = "Status: ${order.status.toStatusLabel()}"

                    if (order.status == "butuh_refund") {
                        btnConfirmRefund.visibility = View.VISIBLE
                        btnConfirmRefund.setOnClickListener {
                            MaterialAlertDialogBuilder(context)
                                .setTitle("Konfirmasi Refund")
                                .setMessage("Apakah Anda yakin ingin menyetujui pengembalian dana untuk pesanan ini? Dana akan dikembalikan secara manual ke rekening pelanggan.")
                                .setPositiveButton("Ya, Setujui") { confirmDialog, _ ->
                                    confirmDialog.dismiss()
                                    dialog.dismiss()
                                    processRefund(order.orderId)
                                }
                                .setNegativeButton("Batal", null)
                                .show()
                        }
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal memuat detail: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showChartTableDetailsDialog() {
        val context = requireContext()
        val dialog = BottomSheetDialog(context)
        val dialogBinding = DialogAdminChartTableBinding.inflate(layoutInflater)
        dialog.setContentView(dialogBinding.root)

        dialogBinding.tvActivePeriod.text = "Periode: $currentPeriodLabel"

        val container = dialogBinding.layoutChartTableModal
        container.removeAllViews()

        if (currentSpinnerSelectionIndex == 0 || currentSpinnerSelectionIndex == 1) {
            // --- 1. TABEL TOTAL KESELURUHAN ---
            // Title Total
            val tvTotalTitle = android.widget.TextView(context).apply {
                text = "Total Keseluruhan"
                textSize = 14f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(context.getColor(R.color.primary))
                setPadding(0, 16, 0, 12)
            }
            container.addView(tvTotalTitle)

            // Header Total
            val totalHeader = layoutInflater.inflate(R.layout.item_chart_header, container, false)
            container.addView(totalHeader)

            // Rows Total
            currentWeeklyRevenue.forEach { pt ->
                val rowView = layoutInflater.inflate(R.layout.item_chart_row, container, false)
                val tvLabel = rowView.findViewById<android.widget.TextView>(R.id.tvRowLabel)
                val tvCompleted = rowView.findViewById<android.widget.TextView>(R.id.tvRowCompleted)
                val tvCancelled = rowView.findViewById<android.widget.TextView>(R.id.tvRowCancelled)
                val tvTotalCount = rowView.findViewById<android.widget.TextView>(R.id.tvRowTotalCount)
                val tvTotal = rowView.findViewById<android.widget.TextView>(R.id.tvRowTotal)

                var labelText = if (pt.label.isNotEmpty()) pt.label else pt.date
                if (labelText.contains("-") && labelText.length >= 8) {
                    val parts = labelText.split("-")
                    if (parts.size == 3) {
                        labelText = parts[2]
                    }
                }
                tvLabel.text = labelText
                tvCompleted.text = pt.count.toString()
                tvCancelled.text = pt.cancelled.toString()
                tvTotalCount.text = (pt.count + pt.cancelled).toString()
                tvTotal.text = pt.total.toRupiah()

                container.addView(rowView)
            }
        } else {
            // --- 2. TABEL PER CABANG TERPILIH ---
            val branchIndex = currentSpinnerSelectionIndex - 2
            if (branchIndex in currentBranchRevenues.indices) {
                val br = currentBranchRevenues[branchIndex]
                // Title Cabang
                val tvBranchTitle = android.widget.TextView(context).apply {
                    text = "Cabang: ${br.namaBranch}"
                    textSize = 14f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                    setTextColor(context.getColor(R.color.text_primary))
                    setPadding(0, 16, 0, 12)
                }
                container.addView(tvBranchTitle)

                // Header Cabang
                val branchHeader = layoutInflater.inflate(R.layout.item_chart_header, container, false)
                container.addView(branchHeader)

                // Rows Cabang
                br.points.forEach { pt ->
                    val rowView = layoutInflater.inflate(R.layout.item_chart_row, container, false)
                    val tvLabel = rowView.findViewById<android.widget.TextView>(R.id.tvRowLabel)
                    val tvCompleted = rowView.findViewById<android.widget.TextView>(R.id.tvRowCompleted)
                    val tvCancelled = rowView.findViewById<android.widget.TextView>(R.id.tvRowCancelled)
                    val tvTotalCount = rowView.findViewById<android.widget.TextView>(R.id.tvRowTotalCount)
                    val tvTotal = rowView.findViewById<android.widget.TextView>(R.id.tvRowTotal)

                    var labelText = if (pt.label.isNotEmpty()) pt.label else pt.date
                    if (labelText.contains("-") && labelText.length >= 8) {
                        val parts = labelText.split("-")
                        if (parts.size == 3) {
                            labelText = parts[2]
                        }
                    }
                    tvLabel.text = labelText
                    tvCompleted.text = pt.count.toString()
                    tvCancelled.text = pt.cancelled.toString()
                    tvTotalCount.text = (pt.count + pt.cancelled).toString()
                    tvTotal.text = pt.total.toRupiah()

                    container.addView(rowView)
                }
            }
        }

        dialogBinding.btnCloseDialog.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun processRefund(orderId: Int) {
        val context = requireContext()
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().confirmRefund(orderId)
                if (response.isSuccessful && response.body()?.success == true) {
                    Toast.makeText(context, "Refund berhasil dikonfirmasi!", Toast.LENGTH_SHORT).show()
                    loadDashboard()
                } else {
                    val errMsg = response.body()?.message ?: "Gagal mengonfirmasi refund"
                    Toast.makeText(context, errMsg, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}

class AdminBranchFragment : Fragment() {

    private var _binding: FragmentAdminBranchBinding? = null
    private val binding get() = _binding!!
    private lateinit var branchAdapter: AdminBranchAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminBranchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnNotification.setOnClickListener { showAdminNotifications() }

        binding.btnAdminLogoutBranch.setOnClickListener {
            com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Keluar Akun")
                .setMessage("Apakah Anda yakin ingin keluar dari akun admin?")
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

        binding.fabAddBranch.setOnClickListener { showAddBranchDialog() }

        branchAdapter = AdminBranchAdapter { branch ->
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val response = RetrofitClient.getApiService().deleteBranch(branch.branchId)
                    if (response.isSuccessful) {
                        Toast.makeText(requireContext(), "Cabang berhasil dihapus", Toast.LENGTH_SHORT).show()
                        loadBranches()
                    } else {
                        Toast.makeText(requireContext(), "Gagal menghapus cabang", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.rvBranches.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(requireContext())
        binding.rvBranches.adapter = branchAdapter

        loadBranches()
    }

    private fun loadBranches() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().getAdminBranches()
                if (response.isSuccessful) {
                    val branches = response.body()?.data?.items ?: emptyList()
                    val activeBranches = branches.filter { it.status == "active" }
                    branchAdapter.submitList(activeBranches)

                    binding.tvSummaryActive.text = activeBranches.size.toString()
                }
            } catch (e: Exception) { }
        }
    }

    private fun showAddBranchDialog() {
        val context = requireContext()
        val dialog = MaterialAlertDialogBuilder(context).create()
        val dialogBinding = DialogAddBranchBinding.inflate(layoutInflater)
        dialog.setView(dialogBinding.root)

        dialogBinding.btnCancel.setOnClickListener { dialog.dismiss() }

        dialogBinding.btnSave.setOnClickListener {
            val name = dialogBinding.etManagerName.text.toString().trim()
            val email = dialogBinding.etManagerEmail.text.toString().trim()
            val password = dialogBinding.etManagerPassword.text.toString().trim()
            val branchName = dialogBinding.etBranchName.text.toString().trim()
            val city = dialogBinding.etBranchCity.text.toString().trim()
            val phone = dialogBinding.etBranchPhone.text.toString().trim()
            val address = dialogBinding.etBranchAddress.text.toString().trim()

            if (name.isEmpty() || email.isEmpty() || password.isEmpty() || branchName.isEmpty()) {
                Toast.makeText(context, "Harap lengkapi field wajib!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val body = mapOf(
                        "nama" to name,
                        "email" to email,
                        "password" to password,
                        "nama_branch" to branchName,
                        "kota" to city,
                        "telepon" to phone,
                        "alamat" to address
                    )
                    val response = RetrofitClient.getApiService().createBranch(body)
                    if (response.isSuccessful) {
                        Toast.makeText(context, "Cabang berhasil ditambahkan", Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                        loadBranches()
                    } else {
                        val errorMsg = response.errorBody()?.string() ?: "Gagal menambahkan cabang"
                        Toast.makeText(context, errorMsg, Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

        dialog.show()
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}

// ==================== HELPER EXTENSIONS FOR HEADERS ====================

fun Fragment.showAdminProfile() {
    val context = requireContext()
    val tokenManager = TokenManager(context)
    val user = tokenManager.getUser()

    val dialog = BottomSheetDialog(context)
    val dialogBinding = DialogAdminProfileBinding.inflate(layoutInflater)
    dialog.setContentView(dialogBinding.root)

    dialogBinding.tvAdminName.text = user?.nama ?: "Administrator"
    dialogBinding.tvAdminEmail.text = user?.email ?: "admin@earthpetshop.com"
    dialogBinding.tvAdminRole.text = user?.role?.uppercase() ?: "ADMIN PUSAT"

    dialogBinding.btnLogout.setOnClickListener {
        dialog.dismiss()
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                RetrofitClient.getApiService().logout()
            } catch (e: Exception) { }
            tokenManager.clear()
            RetrofitClient.reset()
            val intent = Intent(context, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
        }
    }
    dialog.show()
}

fun Fragment.showAdminNotifications() {
    val context = requireContext()
    val dialog = BottomSheetDialog(context)
    val dialogBinding = DialogAdminNotificationsBinding.inflate(layoutInflater)
    dialog.setContentView(dialogBinding.root)

    val adapter = NotifAdapter { notif ->
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                RetrofitClient.getApiService().markNotificationRead(notif.notificationId)
            } catch (e: Exception) { }
        }
    }

    dialogBinding.rvNotifications.apply {
        layoutManager = androidx.recyclerview.widget.LinearLayoutManager(context)
        this.adapter = adapter
    }

    dialogBinding.btnMarkAll.setOnClickListener {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                RetrofitClient.getApiService().markAllRead()
                Toast.makeText(context, "Semua notifikasi dibaca", Toast.LENGTH_SHORT).show()
                loadNotifications(dialogBinding, adapter)
            } catch (e: Exception) { }
        }
    }

    loadNotifications(dialogBinding, adapter)
    dialog.show()
}

private fun Fragment.loadNotifications(
    dialogBinding: DialogAdminNotificationsBinding,
    adapter: NotifAdapter
) {
    viewLifecycleOwner.lifecycleScope.launch {
        try {
            val response = RetrofitClient.getApiService().getNotifications()
            if (response.isSuccessful) {
                val notifs = response.body()?.data?.items ?: emptyList()
                adapter.submitList(notifs)
                dialogBinding.tvEmpty.visibility = if (notifs.isEmpty()) View.VISIBLE else View.GONE
            }
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
