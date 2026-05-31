package id.candra.earthpetshop.ui.branch.product

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.databinding.ActivityAddEditProductBinding
import id.candra.earthpetshop.util.*
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream

class AddEditProductActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddEditProductBinding
    private var productId: Int = 0
    private val isEdit get() = productId > 0
    private var selectedImageUri: Uri? = null

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedImageUri = it
            binding.imgProduct.setImageURI(it)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddEditProductBinding.inflate(layoutInflater)
        setContentView(binding.root)

        RetrofitClient.init(TokenManager(this))
        productId = intent.getIntExtra("product_id", 0)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = if (isEdit) "Edit Produk" else "Tambah Produk"

        if (isEdit) loadProduct()

        binding.cardProductImage.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        binding.btnSave.setOnClickListener { saveProduct() }
    }

    private fun loadProduct() {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().getProduct(productId)
                if (response.isSuccessful) {
                    val product = response.body()?.data!!
                    binding.etNamaProduct.setText(product.namaProduct)
                    binding.etHarga.setText(product.harga.toInt().toString())
                    binding.etStok.setText(product.stok.toString())
                    binding.etDeskripsi.setText(product.deskripsi)
                    binding.etBerat.setText(product.berat.toString())
                    binding.imgProduct.loadFromServer(product.gambar)
                }
            } catch (e: Exception) { }
        }
    }

    private fun saveProduct() {
        val nama    = binding.etNamaProduct.text?.toString()?.trim() ?: ""
        val harga   = binding.etHarga.text?.toString()?.trim() ?: ""
        val stok    = binding.etStok.text?.toString()?.trim() ?: ""
        val desk    = binding.etDeskripsi.text?.toString()?.trim()
        val berat   = binding.etBerat.text?.toString()?.trim()

        if (nama.isEmpty() || harga.isEmpty() || stok.isEmpty()) {
            Toast.makeText(this, "Nama, harga, dan stok wajib diisi", Toast.LENGTH_SHORT).show()
            return
        }

        setLoading(true)

        lifecycleScope.launch {
            try {
                val imgPart = getMultipartImage()

                if (isEdit) {
                    if (imgPart != null) {
                        val namaBody   = nama.toRequestBody("text/plain".toMediaType())
                        val hargaBody  = harga.toRequestBody("text/plain".toMediaType())
                        val stokBody   = stok.toRequestBody("text/plain".toMediaType())
                        val deskBody   = desk?.toRequestBody("text/plain".toMediaType())
                        val beratBody  = berat?.toRequestBody("text/plain".toMediaType())
                        val methodBody = "PUT".toRequestBody("text/plain".toMediaType())

                        val response = RetrofitClient.getApiService().updateProductMultipart(
                            productId, namaBody, hargaBody, stokBody, deskBody, null, beratBody, methodBody, imgPart
                        )
                        if (response.isSuccessful) {
                            Toast.makeText(this@AddEditProductActivity, "Produk diperbarui", Toast.LENGTH_SHORT).show()
                            finish()
                        } else {
                            Toast.makeText(this@AddEditProductActivity, response.body()?.message ?: "Gagal", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        val body = mutableMapOf<String, Any>(
                            "nama_product" to nama,
                            "harga"        to harga.toDouble(),
                            "stok"         to stok.toInt()
                        )
                        if (!desk.isNullOrEmpty()) body["deskripsi"] = desk
                        if (!berat.isNullOrEmpty()) body["berat"]    = berat.toInt()

                        val response = RetrofitClient.getApiService().updateProduct(productId, body)
                        if (response.isSuccessful) {
                            Toast.makeText(this@AddEditProductActivity, "Produk diperbarui", Toast.LENGTH_SHORT).show()
                            finish()
                        } else {
                            Toast.makeText(this@AddEditProductActivity, response.body()?.message ?: "Gagal", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    val namaBody  = nama.toRequestBody("text/plain".toMediaType())
                    val hargaBody = harga.toRequestBody("text/plain".toMediaType())
                    val stokBody  = stok.toRequestBody("text/plain".toMediaType())
                    val deskBody  = desk?.toRequestBody("text/plain".toMediaType())
                    val beratBody = berat?.toRequestBody("text/plain".toMediaType())

                    val response = RetrofitClient.getApiService().createProduct(
                        namaBody, hargaBody, stokBody, deskBody, null, beratBody, imgPart
                    )
                    if (response.isSuccessful) {
                        Toast.makeText(this@AddEditProductActivity, "Produk ditambahkan", Toast.LENGTH_SHORT).show()
                        finish()
                    } else {
                        Toast.makeText(this@AddEditProductActivity, response.body()?.message ?: "Gagal", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(this@AddEditProductActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                setLoading(false)
            }
        }
    }

    private fun Uri.toFile(): File? {
        val contentResolver = contentResolver ?: return null
        val tempFile = File(cacheDir, "temp_upload_${System.currentTimeMillis()}.jpg")
        try {
            contentResolver.openInputStream(this)?.use { inputStream ->
                FileOutputStream(tempFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            return tempFile
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    private fun getMultipartImage(): MultipartBody.Part? {
        val uri = selectedImageUri ?: return null
        val file = uri.toFile() ?: return null
        val requestFile = RequestBody.create("image/*".toMediaType(), file)
        return MultipartBody.Part.createFormData("gambar", file.name, requestFile)
    }

    private fun setLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnSave.isEnabled = !loading
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
