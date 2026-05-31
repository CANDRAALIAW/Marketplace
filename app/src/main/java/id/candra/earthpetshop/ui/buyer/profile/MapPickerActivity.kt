package id.candra.earthpetshop.ui.buyer.profile

import android.content.Intent
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import id.candra.earthpetshop.databinding.ActivityMapPickerBinding

class MapPickerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMapPickerBinding
    private var initialLat: Double = -6.200000
    private var initialLng: Double = 106.816666

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMapPickerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Pilih Lokasi"

        initialLat = intent.getDoubleExtra("EXTRA_LATITUDE", -6.200000)
        initialLng = intent.getDoubleExtra("EXTRA_LONGITUDE", 106.816666)

        setupWebView()
    }

    private fun setupWebView() {
        binding.webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
        }

        binding.webView.addJavascriptInterface(object {
            @JavascriptInterface
            fun getInitialLatitude(): String = initialLat.toString()

            @JavascriptInterface
            fun getInitialLongitude(): String = initialLng.toString()

            @JavascriptInterface
            fun onLocationSelected(lat: Double, lng: Double, address: String) {
                runOnUiThread {
                    val resultIntent = Intent().apply {
                        putExtra("RESULT_LATITUDE", lat)
                        putExtra("RESULT_LONGITUDE", lng)
                        putExtra("RESULT_ADDRESS", address)
                    }
                    setResult(RESULT_OK, resultIntent)
                    finish()
                }
            }
        }, "Android")

        binding.webView.webChromeClient = WebChromeClient()
        binding.webView.webViewClient = WebViewClient()

        binding.webView.loadUrl("file:///android_asset/map_picker.html")
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
