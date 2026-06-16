package id.candra.earthpetshop.ui.buyer.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import id.candra.earthpetshop.databinding.ItemBannerSlideBinding
import android.graphics.Color
import android.content.res.ColorStateList

data class BannerItem(
    val title: String,
    val subtitle: String,
    val ctaText: String = "Belanja Sekarang →",
    val backgroundColor: String,
    val titleColor: String,
    val subtitleColor: String,
    val ctaBgColor: String,
    val ctaTextColor: String
)

class BannerAdapter(
    private val items: List<BannerItem>
) : RecyclerView.Adapter<BannerAdapter.VH>() {

    inner class VH(val binding: ItemBannerSlideBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: BannerItem) {
            binding.tvBannerTitle.text    = item.title
            binding.tvBannerSubtitle.text = item.subtitle
            binding.tvBannerCta.text      = item.ctaText

            // Apply dynamic premium styling
            binding.cardBannerRoot.setCardBackgroundColor(Color.parseColor(item.backgroundColor))
            binding.tvBannerTitle.setTextColor(Color.parseColor(item.titleColor))
            binding.tvBannerSubtitle.setTextColor(Color.parseColor(item.subtitleColor))
            binding.cardBannerCta.setCardBackgroundColor(ColorStateList.valueOf(Color.parseColor(item.ctaBgColor)))
            binding.tvBannerCta.setTextColor(Color.parseColor(item.ctaTextColor))
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemBannerSlideBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])

    override fun getItemCount() = items.size
}
