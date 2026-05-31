package id.candra.earthpetshop.ui.buyer.profile

import id.candra.earthpetshop.util.*
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.databinding.ActivityEditProfileBinding
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import java.io.File
import java.io.FileOutputStream

class EditProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditProfileBinding
    private lateinit var tokenManager: TokenManager
    private var selectedImageUri: Uri? = null
    private var latitude: Double? = null
    private var longitude: Double? = null

    private val selectImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            selectedImageUri = it
            binding.imgAvatar.setImageURI(it)
        }
    }

    private val pickMapLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val data = result.data
            val lat = data?.getDoubleExtra("RESULT_LATITUDE", -6.20)
            val lng = data?.getDoubleExtra("RESULT_LONGITUDE", 106.81)
            val address = data?.getStringExtra("RESULT_ADDRESS") ?: ""

            latitude = lat
            longitude = lng
            updateCoordinatesText()

            if (address.isNotEmpty()) {
                binding.etAddress.setText(address)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        tokenManager = TokenManager(this)
        RetrofitClient.init(tokenManager)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Edit Profil"

        // Load current data
        val user = tokenManager.getUser()
        binding.etName.setText(user?.nama ?: "")
        binding.etPhone.setText(user?.noHp ?: "")
        binding.etAddress.setText(user?.alamat ?: "")
        binding.imgAvatar.loadFromServer(user?.avatar)

        latitude = user?.latitude
        longitude = user?.longitude
        updateCoordinatesText()

        binding.cardAvatar.setOnClickListener {
            selectImageLauncher.launch("image/*")
        }

        binding.btnPickMap.setOnClickListener {
            val intent = Intent(this, MapPickerActivity::class.java).apply {
                putExtra("EXTRA_LATITUDE", latitude ?: -6.200000)
                putExtra("EXTRA_LONGITUDE", longitude ?: 106.816666)
            }
            pickMapLauncher.launch(intent)
        }

        binding.btnSave.setOnClickListener { saveProfile() }
    }

    private fun updateCoordinatesText() {
        if (latitude != null && longitude != null) {
            binding.tvCoordinates.text = "Koordinat: $latitude, $longitude"
        } else {
            binding.tvCoordinates.text = "Koordinat: Belum ditentukan"
        }
    }

    private fun saveProfile() {
        val name    = binding.etName.text?.toString()?.trim() ?: ""
        val phone   = binding.etPhone.text?.toString()?.trim() ?: ""
        val address = binding.etAddress.text?.toString()?.trim() ?: ""

        if (name.isEmpty()) {
            Toast.makeText(this, "Nama wajib diisi", Toast.LENGTH_SHORT).show()
            return
        }

        setLoading(true)

        lifecycleScope.launch {
            try {
                val nameBody    = RequestBody.create("text/plain".toMediaTypeOrNull(), name)
                val phoneBody   = RequestBody.create("text/plain".toMediaTypeOrNull(), phone)
                val addressBody = RequestBody.create("text/plain".toMediaTypeOrNull(), address)
                val latBody     = latitude?.let { RequestBody.create("text/plain".toMediaTypeOrNull(), it.toString()) }
                val lngBody     = longitude?.let { RequestBody.create("text/plain".toMediaTypeOrNull(), it.toString()) }
                val avatarPart  = getMultipartImage(selectedImageUri)

                val response = RetrofitClient.getApiService().updateProfileMultipart(
                    nama = nameBody,
                    noHp = phoneBody,
                    alamat = addressBody,
                    latitude = latBody,
                    longitude = lngBody,
                    avatar = avatarPart
                )

                if (response.isSuccessful && response.body()?.success == true) {
                    val updatedUser = response.body()!!.data!!
                    // Update user in local preference
                    tokenManager.saveUser(updatedUser)
                    Toast.makeText(this@EditProfileActivity, "Profil berhasil diperbarui", Toast.LENGTH_SHORT).show()
                    setResult(RESULT_OK)
                    finish()
                } else {
                    if (response.code() == 401) {
                        Toast.makeText(this@EditProfileActivity, "Sesi telah berakhir, silakan login kembali", Toast.LENGTH_LONG).show()
                        tokenManager.clear()
                        val intent = Intent(this@EditProfileActivity, id.candra.earthpetshop.ui.auth.LoginActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        startActivity(intent)
                        finish()
                    } else {
                        val errMsg = try {
                            val errBody = response.errorBody()?.string()
                            val gson = com.google.gson.Gson()
                            val type = object : com.google.gson.reflect.TypeToken<Map<String, Any>>() {}.type
                            val errMap: Map<String, Any> = gson.fromJson(errBody, type)
                            errMap["message"]?.toString()
                        } catch (e: Exception) {
                            null
                        } ?: "Gagal memperbarui profil"
                        Toast.makeText(this@EditProfileActivity, errMsg, Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(this@EditProfileActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                setLoading(false)
            }
        }
    }

    private fun getMultipartImage(uri: Uri?): MultipartBody.Part? {
        if (uri == null) return null
        return try {
            val contentResolver = contentResolver
            val inputStream = contentResolver.openInputStream(uri) ?: return null
            val file = File(cacheDir, "temp_avatar.jpg")
            val outputStream = FileOutputStream(file)
            inputStream.use { input ->
                outputStream.use { output ->
                    input.copyTo(output)
                }
            }
            val requestFile = RequestBody.create(
                (contentResolver.getType(uri) ?: "image/jpeg").toMediaTypeOrNull(),
                file
            )
            MultipartBody.Part.createFormData("avatar", file.name, requestFile)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnSave.isEnabled = !loading
        binding.cardAvatar.isEnabled = !loading
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
