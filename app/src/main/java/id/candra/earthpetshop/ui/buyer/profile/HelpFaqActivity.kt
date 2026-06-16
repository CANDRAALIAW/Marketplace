package id.candra.earthpetshop.ui.buyer.profile

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import id.candra.earthpetshop.R
import id.candra.earthpetshop.databinding.ActivityHelpFaqBinding

class HelpFaqActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHelpFaqBinding

    private val faqList = listOf(
        Pair(
            "Bagaimana cara memesan produk?",
            "1. Pilih produk yang ingin dibeli dari beranda atau katalog.\n2. Tekan tombol \"Tambah Keranjang\" atau \"Beli Sekarang\".\n3. Buka keranjang dan pilih produk yang akan di-checkout.\n4. Isi alamat pengiriman dan pilih jasa pengiriman.\n5. Lanjutkan ke pembayaran dan scan QRIS.\n6. Tekan \"Saya Sudah Bayar\" untuk mengkonfirmasi."
        ),
        Pair(
            "Metode pembayaran apa yang tersedia?",
            "Earth Petshop menggunakan sistem pembayaran QRIS (Quick Response Code Indonesian Standard). Anda dapat membayar menggunakan aplikasi dompet digital (GoPay, OVO, Dana, ShopeePay, dll) atau m-banking yang mendukung QRIS."
        ),
        Pair(
            "Berapa lama proses pengiriman?",
            "Lama pengiriman tergantung jasa pengiriman yang dipilih:\n• J&T Express: 2-5 hari kerja\n• JNE Reguler: 3-7 hari kerja\n• SiCepat: 2-5 hari kerja\n• POS Indonesia: 3-7 hari kerja\n• GoSend Instant: Same day (dalam kota)"
        ),
        Pair(
            "Apakah pesanan saya bisa dibatalkan?",
            "Pesanan hanya dapat dibatalkan selama status masih 'Menunggu Pembayaran (Pending)'. Setelah pesanan berhasil dibayar, pesanan tidak dapat dibatalkan. Pastikan Anda memeriksa pesanan sebelum melakukan pembayaran."
        ),
        Pair(
            "Bagaimana cara melacak status pesanan?",
            "Anda dapat memantau status pesanan melalui menu 'Pesanan' di aplikasi. Status pesanan akan diperbarui secara otomatis mulai dari 'Pending' → 'Dibayar' → 'Diproses' → 'Dikirim' → 'Selesai'. Anda juga akan menerima notifikasi setiap ada perubahan status."
        ),
        Pair(
            "Bagaimana cara menghubungi penjual/cabang?",
            "Anda dapat menghubungi penjual melalui fitur Chat yang tersedia di:\n• Halaman detail produk (tombol Chat)\n• Halaman detail pesanan (tombol Hubungi Penjual)\n• Beranda (ikon Chat)\n\nChat akan langsung tersambung ke cabang yang mengelola pesanan Anda."
        ),
        Pair(
            "Apakah ada kebijakan pengembalian produk?",
            "Saat ini Earth Petshop tidak menyediakan fasilitas pengembalian (refund) produk setelah pesanan dibayar. Pastikan Anda telah memeriksa detail pesanan dengan teliti sebelum melakukan pembayaran. Jika ada masalah dengan produk yang diterima, hubungi admin melalui fitur Chat."
        ),
        Pair(
            "Bagaimana cara memberikan ulasan produk?",
            "Setelah pesanan selesai (status 'Selesai'), Anda dapat memberikan ulasan pada setiap produk yang dibeli:\n1. Buka halaman detail pesanan.\n2. Tekan tombol 'Tulis Ulasan' di samping produk.\n3. Pilih rating bintang dan tulis komentar.\n4. Tekan 'Kirim Ulasan'."
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHelpFaqBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Bantuan & FAQ"

        buildFaqItems()
    }

    private fun buildFaqItems() {
        val container = binding.faqContainer
        container.removeAllViews()

        faqList.forEachIndexed { index, (question, answer) ->
            val faqView = createFaqItem(question, answer, index)
            container.addView(faqView)

            // Divider between items
            if (index < faqList.size - 1) {
                val divider = View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        1
                    )
                    setBackgroundColor(ContextCompat.getColor(this@HelpFaqActivity, R.color.divider))
                }
                container.addView(divider)
            }
        }
    }

    private fun createFaqItem(question: String, answer: String, index: Int): View {
        val itemContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ContextCompat.getColor(this@HelpFaqActivity, R.color.white))
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = (8 * resources.displayMetrics.density).toInt()
            }
        }

        // Question row
        val questionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(
                (16 * resources.displayMetrics.density).toInt(),
                (14 * resources.displayMetrics.density).toInt(),
                (16 * resources.displayMetrics.density).toInt(),
                (14 * resources.displayMetrics.density).toInt()
            )
            isClickable = true
            isFocusable = true
            background = ContextCompat.getDrawable(this@HelpFaqActivity, android.R.drawable.list_selector_background)
        }

        val tvQuestion = TextView(this).apply {
            text = question
            textSize = 14f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(ContextCompat.getColor(this@HelpFaqActivity, R.color.text_primary))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val tvArrow = TextView(this).apply {
            text = "▼"
            textSize = 12f
            setTextColor(ContextCompat.getColor(this@HelpFaqActivity, R.color.text_secondary))
        }

        questionRow.addView(tvQuestion)
        questionRow.addView(tvArrow)

        // Answer view (hidden by default)
        val tvAnswer = TextView(this).apply {
            text = answer
            textSize = 13f
            setTextColor(ContextCompat.getColor(this@HelpFaqActivity, R.color.text_secondary))
            setPadding(
                (16 * resources.displayMetrics.density).toInt(),
                0,
                (16 * resources.displayMetrics.density).toInt(),
                (14 * resources.displayMetrics.density).toInt()
            )
            visibility = View.GONE
            setLineSpacing(0f, 1.4f)
        }

        // Toggle click
        questionRow.setOnClickListener {
            if (tvAnswer.visibility == View.GONE) {
                tvAnswer.visibility = View.VISIBLE
                tvArrow.text = "▲"
            } else {
                tvAnswer.visibility = View.GONE
                tvArrow.text = "▼"
            }
        }

        itemContainer.addView(questionRow)
        itemContainer.addView(tvAnswer)

        return itemContainer
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
