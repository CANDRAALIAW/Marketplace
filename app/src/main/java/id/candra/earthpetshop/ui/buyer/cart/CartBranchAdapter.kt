package id.candra.earthpetshop.ui.buyer.cart
import id.candra.earthpetshop.util.*

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import id.candra.earthpetshop.data.model.CartBranchGroup
import id.candra.earthpetshop.data.model.CartItem
import id.candra.earthpetshop.databinding.ItemCartBranchGroupBinding
import id.candra.earthpetshop.databinding.ItemCartProductBinding

class CartBranchAdapter(
    private val onQtyChange: (Int, Int) -> Unit,
    private val onRemove: (Int) -> Unit
) : ListAdapter<CartBranchGroup, CartBranchAdapter.VH>(DiffCallback()) {

    inner class VH(val binding: ItemCartBranchGroupBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(group: CartBranchGroup) {
            binding.tvBranchName.text   = group.branch.namaBranch
            binding.tvBranchCity.text   = group.branch.kota ?: ""
            binding.tvBranchTotal.text  = group.branchTotal.toRupiah()

            val itemAdapter = CartItemAdapter(onQtyChange, onRemove)
            binding.rvItems.apply {
                layoutManager = LinearLayoutManager(context)
                adapter = itemAdapter
                isNestedScrollingEnabled = false
            }
            itemAdapter.submitList(group.items)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemCartBranchGroupBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    class DiffCallback : DiffUtil.ItemCallback<CartBranchGroup>() {
        override fun areItemsTheSame(a: CartBranchGroup, b: CartBranchGroup) = a.branch.branchId == b.branch.branchId
        override fun areContentsTheSame(a: CartBranchGroup, b: CartBranchGroup) = a == b
    }
}

class CartItemAdapter(
    private val onQtyChange: (Int, Int) -> Unit,
    private val onRemove: (Int) -> Unit
) : ListAdapter<CartItem, CartItemAdapter.VH>(DiffCallback()) {

    inner class VH(val binding: ItemCartProductBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: CartItem) {
            binding.tvProductName.text = item.product?.namaProduct ?: ""
            binding.tvPrice.text       = item.product?.harga?.toRupiah() ?: ""
            binding.tvSubtotal.text    = item.subtotal.toRupiah()
            binding.tvQty.text         = item.qty.toString()
            binding.imgProduct.loadFromServer(item.product?.gambar)

            binding.btnIncrease.setOnClickListener {
                onQtyChange(item.cartItemId, item.qty + 1)
            }
            binding.btnDecrease.setOnClickListener {
                if (item.qty > 1) onQtyChange(item.cartItemId, item.qty - 1)
                else onRemove(item.cartItemId)
            }
            binding.btnRemove.setOnClickListener {
                onRemove(item.cartItemId)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemCartProductBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    class DiffCallback : DiffUtil.ItemCallback<CartItem>() {
        override fun areItemsTheSame(a: CartItem, b: CartItem) = a.cartItemId == b.cartItemId
        override fun areContentsTheSame(a: CartItem, b: CartItem) = a == b
    }
}
