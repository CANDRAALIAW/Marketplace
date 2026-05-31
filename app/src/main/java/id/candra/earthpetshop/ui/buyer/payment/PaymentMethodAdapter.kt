package id.candra.earthpetshop.ui.buyer.payment

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import id.candra.earthpetshop.R
import id.candra.earthpetshop.data.model.PaymentMethod
import id.candra.earthpetshop.databinding.ItemPaymentMethodBinding

class PaymentMethodAdapter(
    private val onSelect: (PaymentMethod) -> Unit
) : ListAdapter<PaymentMethod, PaymentMethodAdapter.VH>(DiffCallback()) {

    private var selectedPos = -1

    inner class VH(val binding: ItemPaymentMethodBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: PaymentMethod, isSelected: Boolean) {
            binding.tvMethodName.text = item.name

            // Tampilkan checkmark jika terpilih, sembunyikan jika tidak
            binding.ivCheck.visibility = if (isSelected) View.VISIBLE else View.INVISIBLE

            // Highlight card border jika terpilih
            val strokeColor = if (isSelected) {
                ContextCompat.getColor(binding.root.context, R.color.primary)
            } else {
                ContextCompat.getColor(binding.root.context, R.color.divider)
            }
            binding.root.strokeColor = strokeColor
            binding.root.strokeWidth = if (isSelected) 6 else 2

            // Klik seluruh card untuk memilih metode
            binding.root.setOnClickListener {
                val prev = selectedPos
                selectedPos = bindingAdapterPosition
                if (prev != -1) notifyItemChanged(prev)
                notifyItemChanged(selectedPos)
                onSelect(item)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemPaymentMethodBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position), position == selectedPos)
    }

    fun setSelectedMethod(methodId: String?) {
        if (methodId == null) return
        val items = currentList
        for (i in items.indices) {
            if (items[i].id == methodId) {
                val prev = selectedPos
                selectedPos = i
                if (prev != -1) notifyItemChanged(prev)
                notifyItemChanged(selectedPos)
                break
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<PaymentMethod>() {
        override fun areItemsTheSame(oldItem: PaymentMethod, newItem: PaymentMethod) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: PaymentMethod, newItem: PaymentMethod) = oldItem == newItem
    }
}
