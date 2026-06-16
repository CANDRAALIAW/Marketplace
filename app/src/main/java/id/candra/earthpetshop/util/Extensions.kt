package id.candra.earthpetshop.util
import id.candra.earthpetshop.util.*

import android.content.Context
import android.widget.ImageView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import id.candra.earthpetshop.BuildConfig
import id.candra.earthpetshop.R
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

// ── Format harga ke Rupiah ────────────────────────────────────────────────────
fun Double.toRupiah(): String {
    val format = NumberFormat.getCurrencyInstance(Locale("id", "ID"))
    return format.format(this).replace("Rp", "Rp ")
}

fun Int.toRupiah(): String = this.toDouble().toRupiah()

fun Long.toRupiah(): String = this.toDouble().toRupiah()

// ── Load gambar dari server ───────────────────────────────────────────────────
fun ImageView.loadFromServer(path: String?, placeholder: Int = R.drawable.ic_placeholder) {
    val baseUrl = BuildConfig.BASE_URL.replace("api/", "")
    val url = when {
        path.isNullOrEmpty()      -> null
        path.startsWith("http")  -> path
        path.startsWith("uploads/") -> "${baseUrl}$path"
        else                      -> "${baseUrl}storage/$path"
    }
    Glide.with(this.context)
        .load(url)
        .placeholder(placeholder)
        .error(placeholder)
        .transition(DrawableTransitionOptions.withCrossFade())
        .centerCrop()
        .into(this)
}

// ── Format tanggal ────────────────────────────────────────────────────────────
fun String.toReadableDate(): String {
    return try {
        val inputFormat  = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'", Locale.getDefault())
        val outputFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id"))
        val date = inputFormat.parse(this) ?: return this
        outputFormat.format(date)
    } catch (e: Exception) {
        this
    }
}

// ── Status pesanan ────────────────────────────────────────────────────────────
fun String.toStatusLabel(): String = when (this) {
    "pending"      -> "Menunggu Pembayaran"
    "dibayar"      -> "Dibayar"
    "butuh_refund" -> "Menunggu Refund"
    "diproses"     -> "Sedang Diproses"
    "dikirim"      -> "Sedang Dikirim"
    "selesai"      -> "Selesai"
    "dibatalkan"   -> "Dibatalkan"
    else           -> this.replaceFirstChar { it.uppercase() }
}

fun String.toStatusColor(context: Context): Int {
    val colorRes = when (this) {
        "pending"      -> R.color.status_pending
        "dibayar"      -> R.color.status_paid
        "butuh_refund" -> R.color.warning
        "diproses"     -> R.color.status_processing
        "dikirim"      -> R.color.status_shipped
        "selesai"      -> R.color.status_done
        "dibatalkan"   -> R.color.status_cancelled
        else           -> R.color.status_pending
    }
    return context.getColor(colorRes)
}

// ── Constants ─────────────────────────────────────────────────────────────────
object Constants {
    const val PREF_NAME       = "earth_petshop_prefs"
    const val ROLE_ADMIN      = "admin"
    const val ROLE_BRANCH     = "branch"
    const val ROLE_CUSTOMER   = "customer"
    const val SORT_NEWEST     = "newest"
    const val SORT_PRICE_ASC  = "price_asc"
    const val SORT_PRICE_DESC = "price_desc"
    const val SORT_RATING     = "rating"
    const val SORT_BESTSELLER = "terlaris"
}
