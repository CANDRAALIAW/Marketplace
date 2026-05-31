package id.candra.earthpetshop.ui.admin

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import id.candra.earthpetshop.data.model.Branch
import id.candra.earthpetshop.databinding.ItemAdminBranchBinding

class AdminBranchAdapter(
    private val onDeleteBranch: (Branch) -> Unit
) : ListAdapter<Branch, AdminBranchAdapter.VH>(DiffCallback()) {

    inner class VH(val b: ItemAdminBranchBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(branch: Branch) {
            b.tvBranchName.text = branch.namaBranch
            b.tvCity.text       = branch.kota ?: "-"
            b.tvPhone.text      = branch.telepon ?: "-"
            b.tvAddress.text    = branch.alamat ?: "-"
            
            b.tvStatus.text = when(branch.status) {
                "active"    -> "AKTIF"
                "pending"   -> "PENDING"
                "suspended" -> "SUSPENDED"
                else        -> branch.status.uppercase()
            }

            val statusColor = when (branch.status) {
                "active"    -> 0xFF10B981.toInt()
                "pending"   -> 0xFFF59E0B.toInt()
                "suspended" -> 0xFFEF4444.toInt()
                else        -> 0xFF8B6B7A.toInt()
            }
            b.tvStatus.setBackgroundColor(statusColor)

            b.btnAction.setOnClickListener {
                MaterialAlertDialogBuilder(b.root.context)
                    .setTitle("Hapus Cabang")
                    .setMessage("Apakah Anda yakin ingin menghapus cabang ${branch.namaBranch}? Tindakan ini juga akan menghapus akun pengelola cabang tersebut.")
                    .setPositiveButton("Hapus") { _, _ ->
                        onDeleteBranch(branch)
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemAdminBranchBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    class DiffCallback : DiffUtil.ItemCallback<Branch>() {
        override fun areItemsTheSame(a: Branch, b: Branch) = a.branchId == b.branchId
        override fun areContentsTheSame(a: Branch, b: Branch) = a == b
    }
}
