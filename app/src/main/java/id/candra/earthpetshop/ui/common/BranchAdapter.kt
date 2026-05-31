package id.candra.earthpetshop.ui.common
import id.candra.earthpetshop.util.*

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import id.candra.earthpetshop.data.model.Branch
import id.candra.earthpetshop.databinding.ItemBranchCardBinding

class BranchAdapter(
    private val onClick: (Branch) -> Unit
) : ListAdapter<Branch, BranchAdapter.VH>(DiffCallback()) {

    inner class VH(val binding: ItemBranchCardBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(branch: Branch) {
            binding.tvBranchName.text = branch.namaBranch
            binding.tvCity.text       = branch.kota ?: ""
            binding.tvRating.text     = String.format("%.1f", branch.ratingAvg)
            binding.imgBranch.loadFromServer(branch.logo)
            binding.root.setOnClickListener { onClick(branch) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemBranchCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    class DiffCallback : DiffUtil.ItemCallback<Branch>() {
        override fun areItemsTheSame(a: Branch, b: Branch) = a.branchId == b.branchId
        override fun areContentsTheSame(a: Branch, b: Branch) = a == b
    }
}
