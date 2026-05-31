package id.candra.earthpetshop.ui.buyer.notification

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
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.model.Notification
import id.candra.earthpetshop.databinding.FragmentNotificationBinding
import id.candra.earthpetshop.databinding.ItemNotificationBinding
import kotlinx.coroutines.launch
import androidx.navigation.fragment.findNavController

class NotificationFragment : Fragment() {

    private var _binding: FragmentNotificationBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentNotificationBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val adapter = NotifAdapter { notif ->
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    RetrofitClient.getApiService().markNotificationRead(notif.notificationId)
                } catch (e: Exception) { }
            }
        }

        binding.rvNotifications.apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        binding.btnBack.setOnClickListener {
            findNavController().navigateUp()
        }

        binding.btnMarkAll.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    RetrofitClient.getApiService().markAllRead()
                    Toast.makeText(requireContext(), "Semua notifikasi dibaca", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) { }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().getNotifications()
                if (response.isSuccessful) {
                    val notifs = response.body()?.data?.items ?: emptyList()
                    adapter.submitList(notifs)
                    binding.tvEmpty.visibility = if (notifs.isEmpty()) View.VISIBLE else View.GONE
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}

class NotifAdapter(private val onClick: (Notification) -> Unit) :
    ListAdapter<Notification, NotifAdapter.VH>(DiffCB()) {

    inner class VH(val b: ItemNotificationBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(n: Notification) {
            b.tvTitle.text   = n.title ?: "Notifikasi"
            b.tvMessage.text = n.pesan
            b.tvTime.text    = n.createdAt ?: ""
            b.root.alpha     = if (n.statusBaca == "belum") 1f else 0.6f
            b.root.setOnClickListener { onClick(n) }
        }
    }

    override fun onCreateViewHolder(p: ViewGroup, v: Int) =
        VH(ItemNotificationBinding.inflate(LayoutInflater.from(p.context), p, false))
    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    class DiffCB : DiffUtil.ItemCallback<Notification>() {
        override fun areItemsTheSame(a: Notification, b: Notification) = a.notificationId == b.notificationId
        override fun areContentsTheSame(a: Notification, b: Notification) = a == b
    }
}
