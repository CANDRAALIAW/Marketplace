package id.candra.earthpetshop.ui.common
import id.candra.earthpetshop.util.*

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import id.candra.earthpetshop.data.model.Product
import id.candra.earthpetshop.databinding.ItemProductGridBinding

class ProductAdapter(
    private val onAddToCart: (Product) -> Unit = {},
    private val onUpdateQty: (productId: Int, cartItemId: Int, newQty: Int) -> Unit = { _, _, _ -> },
    private val onRemoveFromCart: (productId: Int, cartItemId: Int) -> Unit = { _, _ -> },
    private val onClick: (Product) -> Unit
) : ListAdapter<Product, ProductAdapter.VH>(DiffCallback()) {

    private var cartMap: Map<Int, Pair<Int, Int>> = emptyMap() // productId -> Pair(qty, cartItemId)

    fun setCartData(newCartMap: Map<Int, Pair<Int, Int>>) {
        this.cartMap = newCartMap
        notifyDataSetChanged()
    }

    inner class VH(val binding: ItemProductGridBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(product: Product) {
            binding.tvProductName.text  = product.namaProduct
            binding.tvPrice.text        = product.harga.toRupiah()
            binding.tvBranchName.text   = product.branch?.namaBranch ?: ""
            binding.tvRating.text       = String.format("%.1f", product.ratingAvg)
            binding.tvSold.text         = "${product.terjual} terjual"
            binding.imgProduct.loadFromServer(product.gambar)

            binding.root.setOnClickListener { onClick(product) }

            val cartInfo = cartMap[product.productId]
            binding.btnQtyDecreaseGrid.visibility = View.VISIBLE
            binding.tvQtyGrid.visibility = View.VISIBLE

            if (cartInfo != null) {
                val qty = cartInfo.first
                val cartItemId = cartInfo.second

                binding.tvQtyGrid.text = qty.toString()

                binding.btnQtyIncreaseGrid.setOnClickListener {
                    onUpdateQty(product.productId, cartItemId, qty + 1)
                }
                binding.btnQtyDecreaseGrid.setOnClickListener {
                    if (qty <= 1) {
                        onRemoveFromCart(product.productId, cartItemId)
                    } else {
                        onUpdateQty(product.productId, cartItemId, qty - 1)
                    }
                }
            } else {
                binding.tvQtyGrid.text = "0"

                binding.btnQtyIncreaseGrid.setOnClickListener {
                    onAddToCart(product)
                }
                binding.btnQtyDecreaseGrid.setOnClickListener {
                    // Do nothing when qty is 0 and item is not in cart
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemProductGridBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    class DiffCallback : DiffUtil.ItemCallback<Product>() {
        override fun areItemsTheSame(a: Product, b: Product) = a.productId == b.productId
        override fun areContentsTheSame(a: Product, b: Product) = a == b
    }
}
