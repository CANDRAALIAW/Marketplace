package id.candra.earthpetshop.ui.buyer.payment

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import id.candra.earthpetshop.R
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import kotlinx.coroutines.launch

class MidtransWebViewActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PAYMENT_URL      = "extra_payment_url"
        const val EXTRA_ORDER_ID         = "extra_order_id"
        const val RESULT_PAYMENT_SUCCESS = 100
        const val RESULT_PAYMENT_PENDING = 101
        const val RESULT_PAYMENT_FAILED  = 102
    }

    private lateinit var webView: WebView
    private lateinit var progressBar: ProgressBar
    private var orderId: Int = 0
    private var hasSentResult = false
    private var openedExternalApp = false  // track apakah user dibuka ke app eksternal

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_midtrans_webview)

        val paymentUrl = intent.getStringExtra(EXTRA_PAYMENT_URL) ?: run { finish(); return }
        orderId = intent.getIntExtra(EXTRA_ORDER_ID, 0)

        RetrofitClient.init(TokenManager(this))

        val toolbar = findViewById<Toolbar>(R.id.toolbar_payment)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Pembayaran"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { konfirmasiKeluar() }

        progressBar = findViewById(R.id.progress_bar_payment)
        webView     = findViewById(R.id.web_view_payment)

        webView.settings.apply {
            javaScriptEnabled    = true
            domStorageEnabled    = true
            loadWithOverviewMode = true
            useWideViewPort      = true
            builtInZoomControls  = false
            displayZoomControls  = false
            setSupportZoom(false)
            userAgentString = "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36 Chrome/118.0.0.0 Mobile Safari/537.36"
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
                progressBar.progress   = newProgress
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false

                // Handle deep link (gojek://, shopeepay://, dana://, ovo://, dsb.)
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        startActivity(intent)
                        openedExternalApp = true
                    } catch (e: Exception) {
                        Toast.makeText(
                            this@MidtransWebViewActivity,
                            "Aplikasi pembayaran tidak terinstall. Coba metode lain.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    return true
                }

                return handleUrlRedirect(url)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                url?.let { handleUrlRedirect(it) }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                view?.evaluateJavascript(
                    "(function() { " +
                    "  var text = document.body.innerText || ''; " +
                    "  return text.toLowerCase().includes('transaction is successful') || " +
                    "         text.toLowerCase().includes('status: paid') || " +
                    "         text.toLowerCase().includes('pembayaran berhasil'); " +
                    "})();"
                ) { result ->
                    if (result == "true") {
                        syncStatusDanKirimHasil(RESULT_PAYMENT_SUCCESS)
                    }
                }
            }
        }

        webView.loadUrl(paymentUrl)
    }

    private fun handleUrlRedirect(url: String): Boolean {
        when {
            // Sukses / Finish / Default Redirect ke example.com
            url.contains("transaction_status=capture",    ignoreCase = true) ||
            url.contains("transaction_status=settlement", ignoreCase = true) ||
            url.contains("payment_status=success",        ignoreCase = true) ||
            url.contains("example.com",                   ignoreCase = true) ||
            url.contains("/finish",                       ignoreCase = true) -> {
                syncStatusDanKirimHasil(RESULT_PAYMENT_SUCCESS)
                return true
            }
            // Pending
            url.contains("transaction_status=pending",    ignoreCase = true) ||
            url.contains("payment_status=pending",        ignoreCase = true) ||
            url.contains("/unfinish",                     ignoreCase = true) -> {
                syncStatusDanKirimHasil(RESULT_PAYMENT_PENDING)
                return true
            }
            // Gagal
            url.contains("transaction_status=deny",       ignoreCase = true) ||
            url.contains("transaction_status=cancel",     ignoreCase = true) ||
            url.contains("transaction_status=expire",     ignoreCase = true) ||
            url.contains("payment_status=failed",         ignoreCase = true) ||
            url.contains("/error",                        ignoreCase = true) -> {
                syncStatusDanKirimHasil(RESULT_PAYMENT_FAILED)
                return true
            }
        }
        return false
    }

    /**
     * Ketika user kembali dari app eksternal (GoPay, OVO, DANA, dll.),
     * tanya apakah pembayaran sudah selesai.
     */
    override fun onResume() {
        super.onResume()
        if (openedExternalApp && !hasSentResult) {
            openedExternalApp = false
            tanyaStatusPembayaran()
        }
    }

    private fun tanyaStatusPembayaran() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Status Pembayaran")
            .setMessage("Apakah Anda sudah menyelesaikan pembayaran?")
            .setPositiveButton("Ya, Sudah Bayar") { _, _ ->
                syncStatusDanKirimHasil(RESULT_PAYMENT_PENDING) // sync dulu, biarkan backend yang tentukan
            }
            .setNegativeButton("Belum") { _, _ ->
                // Tetap di halaman pembayaran
            }
            .setCancelable(false)
            .show()
    }

    /**
     * Sinkronisasi status ke backend (query Midtrans API) lalu kirim hasil ke activity pemanggil.
     */
    private fun syncStatusDanKirimHasil(resultCode: Int) {
        if (hasSentResult) return
        hasSentResult = true

        progressBar.visibility = View.VISIBLE

        lifecycleScope.launch {
            var finalResultCode = resultCode
            try {
                if (orderId > 0) {
                    val syncResponse = RetrofitClient.getApiService().syncPaymentStatus(orderId)
                    if (syncResponse.isSuccessful && syncResponse.body()?.success == true) {
                        val data = syncResponse.body()!!.data
                        val orderStatus = data?.get("order_status")?.toString()
                        finalResultCode = when (orderStatus) {
                            "dibayar" -> RESULT_PAYMENT_SUCCESS
                            "dibatalkan" -> RESULT_PAYMENT_FAILED
                            else -> RESULT_PAYMENT_PENDING
                        }
                    } else if (resultCode == RESULT_PAYMENT_SUCCESS) {
                        // Fallback: jika status check gagal di Sandbox tapi WebView sukses,
                        // kita panggil confirmPayment agar database lokal terupdate menjadi 'dibayar'
                        val orderResponse = RetrofitClient.getApiService().getOrder(orderId)
                        if (orderResponse.isSuccessful) {
                            val order = orderResponse.body()?.data
                            order?.payment?.let { payment ->
                                RetrofitClient.getApiService().confirmPayment(
                                    mapOf(
                                        "payment_id" to payment.paymentId,
                                        "metode" to (payment.metodePembayaran ?: "gopay")
                                    )
                                )
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (resultCode == RESULT_PAYMENT_SUCCESS) {
                    try {
                        val orderResponse = RetrofitClient.getApiService().getOrder(orderId)
                        if (orderResponse.isSuccessful) {
                            val order = orderResponse.body()?.data
                            order?.payment?.let { payment ->
                                RetrofitClient.getApiService().confirmPayment(
                                    mapOf(
                                        "payment_id" to payment.paymentId,
                                        "metode" to (payment.metodePembayaran ?: "gopay")
                                    )
                                )
                            }
                        }
                    } catch (ex: Exception) {}
                }
            } finally {
                progressBar.visibility = View.GONE
                kirimHasil(finalResultCode)
            }
        }
    }

    private fun kirimHasil(resultCode: Int) {
        val data = Intent().apply { putExtra(EXTRA_ORDER_ID, orderId) }
        setResult(resultCode, data)
        finish()
    }

    private fun konfirmasiKeluar() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Keluar dari Pembayaran?")
            .setMessage("Pesanan Anda sudah dibuat. Anda dapat melanjutkan pembayaran nanti di menu Pesanan.")
            .setPositiveButton("Keluar") { _, _ ->
                val data = Intent().apply { putExtra(EXTRA_ORDER_ID, orderId) }
                setResult(RESULT_CANCELED, data)
                finish()
            }
            .setNegativeButton("Lanjutkan Bayar", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            konfirmasiKeluar()
        }
    }
}
