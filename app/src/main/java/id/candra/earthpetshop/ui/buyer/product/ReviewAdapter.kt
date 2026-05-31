package id.candra.earthpetshop.ui.buyer.product

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import id.candra.earthpetshop.data.model.Review
import id.candra.earthpetshop.databinding.ItemReviewBinding

class ReviewAdapter : ListAdapter<Review, ReviewAdapter.VH>(DiffCallback()) {

    inner class VH(val binding: ItemReviewBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(review: Review) {
            binding.tvReviewerName.text = review.user?.nama ?: "Anonim"
            binding.tvRating.text       = "⭐ ${review.rating}/5"
            binding.tvComment.text      = review.komentar ?: ""
            binding.tvDate.text         = review.createdAt?.take(10) ?: ""
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    class DiffCallback : DiffUtil.ItemCallback<Review>() {
        override fun areItemsTheSame(a: Review, b: Review) = a.reviewId == b.reviewId
        override fun areContentsTheSame(a: Review, b: Review) = a == b
    }
}
