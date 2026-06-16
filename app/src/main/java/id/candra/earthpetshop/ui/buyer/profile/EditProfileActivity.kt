package id.candra.earthpetshop.ui.buyer.profile

import id.candra.earthpetshop.util.*
import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import id.candra.earthpetshop.R
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.data.model.KomerceDestination
import id.candra.earthpetshop.databinding.ActivityEditProfileBinding
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

class EditProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditProfileBinding
    private lateinit var tokenManager: TokenManager
    private var selectedImageUri: Uri? = null
    private var latitude: Double? = null
    private var longitude: Double? = null
    private var selectedDestinationId: Int? = null
    private var destinationsList: List<id.candra.earthpetshop.data.model.KomerceDestination> = emptyList()
    private var selectedGender: String? = null
    private var isMiniMapSetup = false

    private var provincesList: List<WilayahProvince> = emptyList()
    private var regenciesList: List<WilayahRegency> = emptyList()
    private var districtsList: List<WilayahDistrict> = emptyList()
    private var villagesList: List<WilayahVillage> = emptyList()

    private var selectedProvinceId: String? = null
    private var selectedRegencyId: String? = null
    private var selectedDistrictId: String? = null

    private val wilayahApiService: WilayahApiService by lazy {
        retrofit2.Retrofit.Builder()
            .baseUrl("https://emsifa.github.io/api-wilayah-indonesia/")
            .addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
            .build()
            .create(WilayahApiService::class.java)
    }

    private val selectImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            selectedImageUri = it
            binding.imgAvatar.setImageURI(it)
            binding.imgAvatar.visibility     = View.VISIBLE
            binding.layoutInitials.visibility = View.GONE
        }
    }

    private val pickMapLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val data    = result.data
            val lat     = data?.getDoubleExtra("RESULT_LATITUDE", -6.20)
            val lng     = data?.getDoubleExtra("RESULT_LONGITUDE", 106.81)
            val address = data?.getStringExtra("RESULT_ADDRESS") ?: ""

            latitude  = lat
            longitude = lng
            updateCoordinatesCard()

            if (address.isNotEmpty()) {
                val parts = address.split(",").map { it.trim() }
                if (parts.size >= 3) {
                    binding.etNamaJalan.setText(parts.getOrNull(0) ?: address)
                    val lastPart = parts.lastOrNull() ?: ""
                    val postalCode = if (lastPart.any { it.isDigit() }) lastPart.filter { it.isDigit() } else ""
                    if (postalCode.isNotEmpty()) {
                        binding.etKodePos.setText(postalCode)
                    }
                    val size = parts.size
                    val prov = parts.getOrNull(size - (if (postalCode.isNotEmpty()) 2 else 1)) ?: ""
                    val kota = parts.getOrNull(size - (if (postalCode.isNotEmpty()) 3 else 2)) ?: ""
                    val kec = parts.getOrNull(size - (if (postalCode.isNotEmpty()) 4 else 3)) ?: ""
                    val kel = parts.getOrNull(size - (if (postalCode.isNotEmpty()) 5 else 4)) ?: ""

                    binding.actvProvinsi.setText(prov, false)
                    binding.actvKota.setText(kota, false)
                    binding.actvKecamatan.setText(kec, false)
                    binding.actvKelurahan.setText(kel, false)

                    fetchKomerceDestinationDirect(prov, kota, kec, kel)
                } else {
                    binding.etNamaJalan.setText(address)
                }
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

        val user = tokenManager.getUser()

        // ── Avatar: load photo or show initials ─────────────────────
        if (!user?.avatar.isNullOrEmpty()) {
            binding.imgAvatar.loadFromServer(user?.avatar)
            binding.imgAvatar.visibility      = View.VISIBLE
            binding.layoutInitials.visibility  = View.GONE
        } else {
            binding.imgAvatar.visibility      = View.GONE
            binding.layoutInitials.visibility  = View.VISIBLE
            val initials = (user?.nama ?: "U")
                .split(" ")
                .take(2)
                .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                .joinToString("")
            binding.tvInitials.text = initials.ifEmpty { "U" }
        }

        // ── Pre-fill fields ─────────────────────────────────────────
        binding.etEmail.setText(user?.email ?: "")
        binding.etName.setText(user?.nama ?: "")
        binding.etPhone.setText(user?.noHp ?: "")
        binding.etPhoneAlt.setText(user?.noHpAlternatif ?: "")
        binding.etNamaJalan.setText(user?.namaJalan ?: "")
        binding.etNoRumah.setText(user?.noRumah ?: "")
        binding.etRtRw.setText(user?.rtRw ?: "")
        binding.etDeliveryNote.setText(user?.catatanPengiriman ?: "")
        binding.etBirthDate.setText(user?.tanggalLahir ?: "")

        // Initialize cascading select dropdowns and pre-fill values
        initializeCascadingAddress(user)

        selectedDestinationId = user?.destinationId

        latitude  = user?.latitude
        longitude = user?.longitude
        updateCoordinatesCard()

        // ── Gender dropdown ─────────────────────────────────────────
        setupGenderDropdown(user?.jenisKelamin)

        // ── DatePicker for birth date ────────────────────────────────
        binding.etBirthDate.setOnClickListener { showDatePicker() }
        // Also trigger via TextInputLayout end icon
        binding.etBirthDate.isFocusable = false
        binding.etBirthDate.setOnClickListener { showDatePicker() }

        // ── Avatar click ─────────────────────────────────────────────
        binding.cardAvatar.setOnClickListener { selectImageLauncher.launch("image/*") }
        binding.btnChangePhoto.setOnClickListener { selectImageLauncher.launch("image/*") }

        // ── Map picker ───────────────────────────────────────────────
        binding.btnPickMap.setOnClickListener {
            val intent = Intent(this, MapPickerActivity::class.java).apply {
                putExtra("EXTRA_LATITUDE",  latitude  ?: -6.200000)
                putExtra("EXTRA_LONGITUDE", longitude ?: 106.816666)
            }
            pickMapLauncher.launch(intent)
        }

        // ── Cascading Select Dropdown Listeners ───────────────────────
        binding.actvProvinsi.setOnItemClickListener { _, _, position, _ ->
            val selectedName = binding.actvProvinsi.adapter.getItem(position) as String
            val province = provincesList.find { it.name.toTitleCase() == selectedName }
            if (province != null) {
                selectedProvinceId = province.id
                selectedRegencyId = null
                selectedDistrictId = null

                binding.actvKota.setText("", false)
                binding.actvKecamatan.setText("", false)
                binding.actvKelurahan.setText("", false)
                binding.etKodePos.setText("")
                selectedDestinationId = null

                fetchRegencies(province.id)
            }
        }

        binding.actvKota.setOnItemClickListener { _, _, position, _ ->
            val selectedName = binding.actvKota.adapter.getItem(position) as String
            val regency = regenciesList.find { it.name.toTitleCase() == selectedName }
            if (regency != null) {
                selectedRegencyId = regency.id
                selectedDistrictId = null

                binding.actvKecamatan.setText("", false)
                binding.actvKelurahan.setText("", false)
                binding.etKodePos.setText("")
                selectedDestinationId = null

                fetchDistricts(regency.id)
            }
        }

        binding.actvKecamatan.setOnItemClickListener { _, _, position, _ ->
            val selectedName = binding.actvKecamatan.adapter.getItem(position) as String
            val district = districtsList.find { it.name.toTitleCase() == selectedName }
            if (district != null) {
                selectedDistrictId = district.id

                binding.actvKelurahan.setText("", false)
                binding.etKodePos.setText("")
                selectedDestinationId = null

                fetchVillages(district.id)
            }
        }

        binding.actvKelurahan.setOnItemClickListener { _, _, position, _ ->
            fetchKomerceDestination()
        }

        // Show dropdown when clicking anywhere on ExposedDropdownMenu
        binding.actvProvinsi.setOnClickListener { binding.actvProvinsi.showDropDown() }
        binding.actvKota.setOnClickListener { binding.actvKota.showDropDown() }
        binding.actvKecamatan.setOnClickListener { binding.actvKecamatan.showDropDown() }
        binding.actvKelurahan.setOnClickListener { binding.actvKelurahan.showDropDown() }

        // ── Save ─────────────────────────────────────────────────────
        binding.btnSave.setOnClickListener { saveProfile() }
    }

    // ══════════════════════════════════════════════════════════════
    //  GENDER DROPDOWN
    // ══════════════════════════════════════════════════════════════

    private fun setupGenderDropdown(currentGender: String?) {
        val options = listOf("Laki-laki", "Perempuan")
        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, options)
        binding.actvGender.setAdapter(adapter)

        // Pre-select
        val displayText = when (currentGender) {
            "laki-laki" -> "Laki-laki"
            "perempuan" -> "Perempuan"
            else        -> ""
        }
        if (displayText.isNotEmpty()) {
            binding.actvGender.setText(displayText, false)
            selectedGender = currentGender
        }

        binding.actvGender.setOnItemClickListener { _, _, position, _ ->
            selectedGender = when (position) {
                0 -> "laki-laki"
                1 -> "perempuan"
                else -> null
            }
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  DATE PICKER
    // ══════════════════════════════════════════════════════════════

    private fun showDatePicker() {
        val cal = Calendar.getInstance()
        val existingDate = binding.etBirthDate.text?.toString()
        if (!existingDate.isNullOrEmpty() && existingDate.contains("/")) {
            val parts = existingDate.split("/")
            if (parts.size == 3) {
                cal.set(parts[2].toIntOrNull() ?: cal.get(Calendar.YEAR),
                    (parts[1].toIntOrNull() ?: 1) - 1,
                    parts[0].toIntOrNull() ?: 1)
            }
        }

        DatePickerDialog(
            this,
            { _, year, month, day ->
                val formatted = "%02d/%02d/%d".format(day, month + 1, year)
                binding.etBirthDate.setText(formatted)
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).also { dialog ->
            dialog.datePicker.maxDate = Calendar.getInstance().timeInMillis
        }.show()
    }

    // ══════════════════════════════════════════════════════════════
    //  COORDINATE CARD UPDATE
    // ══════════════════════════════════════════════════════════════

    private fun setupMiniMap() {
        if (isMiniMapSetup) return
        binding.webViewMiniMap.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
        }
        binding.webViewMiniMap.webViewClient = android.webkit.WebViewClient()
        binding.webViewMiniMap.webChromeClient = android.webkit.WebChromeClient()
        isMiniMapSetup = true
    }

    private fun updateCoordinatesCard() {
        if (latitude != null && longitude != null) {
            binding.layoutCoordInfo.visibility = View.GONE
            binding.viewMapDivider.visibility = View.GONE
            binding.frameMiniMap.visibility = View.VISIBLE

            setupMiniMap()
            binding.webViewMiniMap.loadUrl("file:///android_asset/mini_map.html?lat=$latitude&lng=$longitude")
        } else {
            binding.layoutCoordInfo.visibility = View.VISIBLE
            binding.viewMapDivider.visibility = View.GONE
            binding.frameMiniMap.visibility = View.GONE
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  SAVE PROFILE
    // ══════════════════════════════════════════════════════════════

    private fun saveProfile() {
        val name         = binding.etName.text?.toString()?.trim() ?: ""
        val phone        = binding.etPhone.text?.toString()?.trim() ?: ""
        val phoneAlt     = binding.etPhoneAlt.text?.toString()?.trim() ?: ""
        val jalan        = binding.etNamaJalan.text?.toString()?.trim() ?: ""
        val noRumah      = binding.etNoRumah.text?.toString()?.trim() ?: ""
        val rtRw         = binding.etRtRw.text?.toString()?.trim() ?: ""
        val kelurahan    = binding.actvKelurahan.text?.toString()?.trim() ?: ""
        val kecamatan    = binding.actvKecamatan.text?.toString()?.trim() ?: ""
        val kota         = binding.actvKota.text?.toString()?.trim() ?: ""
        val provinsi     = binding.actvProvinsi.text?.toString()?.trim() ?: ""
        val kodePos      = binding.etKodePos.text?.toString()?.trim() ?: ""
        val deliveryNote = binding.etDeliveryNote.text?.toString()?.trim() ?: ""
        val birthDate    = binding.etBirthDate.text?.toString()?.trim() ?: ""

        if (name.isEmpty()) {
            Toast.makeText(this, "Nama wajib diisi", Toast.LENGTH_SHORT).show()
            return
        }

        if (jalan.isEmpty()) {
            Toast.makeText(this, "Nama jalan wajib diisi", Toast.LENGTH_SHORT).show()
            return
        }

        // Convert DD/MM/YYYY to YYYY-MM-DD for backend
        val birthDateBackend = if (birthDate.contains("/")) {
            val parts = birthDate.split("/")
            if (parts.size == 3) "%s-%02d-%02d".format(
                parts[2], parts[1].toIntOrNull() ?: 1, parts[0].toIntOrNull() ?: 1
            ) else ""
        } else ""

        val addressParts = mutableListOf<String>()
        if (jalan.isNotEmpty()) addressParts.add(jalan)
        if (noRumah.isNotEmpty()) addressParts.add("No. $noRumah")
        if (rtRw.isNotEmpty()) addressParts.add("RT/RW $rtRw")
        if (kelurahan.isNotEmpty()) addressParts.add("Kel. $kelurahan")
        if (kecamatan.isNotEmpty()) addressParts.add("Kec. $kecamatan")
        if (kota.isNotEmpty()) addressParts.add(kota)
        if (provinsi.isNotEmpty()) addressParts.add(provinsi)
        if (kodePos.isNotEmpty()) addressParts.add(kodePos)
        val combinedAddress = addressParts.joinToString(", ")

        setLoading(true)

        lifecycleScope.launch {
            try {
                val nameBody         = RequestBody.create("text/plain".toMediaTypeOrNull(), name)
                val phoneBody        = RequestBody.create("text/plain".toMediaTypeOrNull(), phone)
                val phoneAltBody     = RequestBody.create("text/plain".toMediaTypeOrNull(), phoneAlt)
                val addressBody      = RequestBody.create("text/plain".toMediaTypeOrNull(), combinedAddress)
                val noteBody         = RequestBody.create("text/plain".toMediaTypeOrNull(), deliveryNote)
                val latBody          = latitude?.let  { RequestBody.create("text/plain".toMediaTypeOrNull(), it.toString()) }
                val lngBody          = longitude?.let { RequestBody.create("text/plain".toMediaTypeOrNull(), it.toString()) }
                val destIdBody       = selectedDestinationId?.let { RequestBody.create("text/plain".toMediaTypeOrNull(), it.toString()) }
                val genderBody       = selectedGender?.let { RequestBody.create("text/plain".toMediaTypeOrNull(), it) }
                val birthDateBody    = if (birthDateBackend.isNotEmpty()) RequestBody.create("text/plain".toMediaTypeOrNull(), birthDateBackend) else null
                val jalanBody        = RequestBody.create("text/plain".toMediaTypeOrNull(), jalan)
                val noRumahBody      = RequestBody.create("text/plain".toMediaTypeOrNull(), noRumah)
                val rtRwBody         = RequestBody.create("text/plain".toMediaTypeOrNull(), rtRw)
                val kelurahanBody    = RequestBody.create("text/plain".toMediaTypeOrNull(), kelurahan)
                val kecamatanBody    = RequestBody.create("text/plain".toMediaTypeOrNull(), kecamatan)
                val kotaBody         = RequestBody.create("text/plain".toMediaTypeOrNull(), kota)
                val provinsiBody     = RequestBody.create("text/plain".toMediaTypeOrNull(), provinsi)
                val kodePosBody      = RequestBody.create("text/plain".toMediaTypeOrNull(), kodePos)
                val avatarPart       = getMultipartImage(selectedImageUri)

                val response = RetrofitClient.getApiService().updateProfileMultipart(
                    nama           = nameBody,
                    noHp           = phoneBody,
                    noHpAlternatif = phoneAltBody,
                    alamat         = addressBody,
                    catatanPengiriman = noteBody,
                    latitude       = latBody,
                    longitude      = lngBody,
                    destinationId  = destIdBody,
                    jenisKelamin   = genderBody,
                    tanggalLahir   = birthDateBody,
                    namaJalan      = jalanBody,
                    noRumah        = noRumahBody,
                    rtRw           = rtRwBody,
                    kelurahan      = kelurahanBody,
                    kecamatan      = kecamatanBody,
                    kota           = kotaBody,
                    provinsi       = provinsiBody,
                    kodePos        = kodePosBody,
                    avatar         = avatarPart
                )

                if (response.isSuccessful && response.body()?.success == true) {
                    val updatedUser = response.body()!!.data!!
                    tokenManager.saveUser(updatedUser)
                    Toast.makeText(this@EditProfileActivity, "Profil berhasil diperbarui ✓", Toast.LENGTH_SHORT).show()
                    setResult(RESULT_OK)
                    finish()
                } else {
                    if (response.code() == 401) {
                        Toast.makeText(this@EditProfileActivity, "Sesi berakhir, silakan login kembali", Toast.LENGTH_LONG).show()
                        tokenManager.clear()
                        val intent = Intent(this@EditProfileActivity, id.candra.earthpetshop.ui.auth.LoginActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        startActivity(intent)
                        finish()
                    } else {
                        val errMsg = try {
                            val errBody = response.errorBody()?.string()
                            val gson    = com.google.gson.Gson()
                            val type    = object : com.google.gson.reflect.TypeToken<Map<String, Any>>() {}.type
                            val errMap: Map<String, Any> = gson.fromJson(errBody, type)
                            errMap["message"]?.toString()
                        } catch (e: Exception) { null } ?: "Gagal memperbarui profil"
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
            val inputStream = contentResolver.openInputStream(uri) ?: return null
            val file        = File(cacheDir, "temp_avatar.jpg")
            FileOutputStream(file).use { output -> inputStream.use { it.copyTo(output) } }
            val requestFile = RequestBody.create(
                (contentResolver.getType(uri) ?: "image/jpeg").toMediaTypeOrNull(), file
            )
            MultipartBody.Part.createFormData("avatar", file.name, requestFile)
        } catch (e: Exception) { e.printStackTrace(); null }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressBar.visibility  = if (loading) View.VISIBLE else View.GONE
        binding.btnSave.isEnabled       = !loading
        binding.btnSave.alpha           = if (loading) 0.7f else 1.0f
        binding.cardAvatar.isEnabled    = !loading
        binding.btnChangePhoto.isEnabled = !loading
    }

    private fun initializeCascadingAddress(user: id.candra.earthpetshop.data.model.User?) {
        lifecycleScope.launch {
            try {
                val provinces = wilayahApiService.getProvinces()
                provincesList = provinces
                val provinceNames = provinces.map { it.name.toTitleCase() }
                val provAdapter = ArrayAdapter(this@EditProfileActivity, android.R.layout.simple_dropdown_item_1line, provinceNames)
                binding.actvProvinsi.setAdapter(provAdapter)

                val savedProv = user?.provinsi
                if (!savedProv.isNullOrEmpty()) {
                    val matchingProv = provinces.find { it.name.toTitleCase().equals(savedProv, ignoreCase = true) }
                    if (matchingProv != null) {
                        selectedProvinceId = matchingProv.id
                        binding.actvProvinsi.setText(matchingProv.name.toTitleCase(), false)

                        val regencies = wilayahApiService.getRegencies(matchingProv.id)
                        regenciesList = regencies
                        val regencyNames = regencies.map { it.name.toTitleCase() }
                        val regencyAdapter = ArrayAdapter(this@EditProfileActivity, android.R.layout.simple_dropdown_item_1line, regencyNames)
                        binding.actvKota.setAdapter(regencyAdapter)

                        val savedKota = user.kota
                        if (!savedKota.isNullOrEmpty()) {
                            val matchingRegency = regencies.find { it.name.toTitleCase().equals(savedKota, ignoreCase = true) }
                            if (matchingRegency != null) {
                                selectedRegencyId = matchingRegency.id
                                binding.actvKota.setText(matchingRegency.name.toTitleCase(), false)

                                val districts = wilayahApiService.getDistricts(matchingRegency.id)
                                districtsList = districts
                                val districtNames = districts.map { it.name.toTitleCase() }
                                val districtAdapter = ArrayAdapter(this@EditProfileActivity, android.R.layout.simple_dropdown_item_1line, districtNames)
                                binding.actvKecamatan.setAdapter(districtAdapter)

                                val savedKec = user.kecamatan
                                if (!savedKec.isNullOrEmpty()) {
                                    val matchingDistrict = districts.find { it.name.toTitleCase().equals(savedKec, ignoreCase = true) }
                                    if (matchingDistrict != null) {
                                        selectedDistrictId = matchingDistrict.id
                                        binding.actvKecamatan.setText(matchingDistrict.name.toTitleCase(), false)

                                        val villages = wilayahApiService.getVillages(matchingDistrict.id)
                                        villagesList = villages
                                        val villageNames = villages.map { it.name.toTitleCase() }
                                        val villageAdapter = ArrayAdapter(this@EditProfileActivity, android.R.layout.simple_dropdown_item_1line, villageNames)
                                        binding.actvKelurahan.setAdapter(villageAdapter)

                                        val savedKel = user.kelurahan
                                        if (!savedKel.isNullOrEmpty()) {
                                            val matchingVillage = villages.find { it.name.toTitleCase().equals(savedKel, ignoreCase = true) }
                                            if (matchingVillage != null) {
                                                binding.actvKelurahan.setText(matchingVillage.name.toTitleCase(), false)
                                            } else {
                                                binding.actvKelurahan.setText(savedKel, false)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                binding.actvProvinsi.setText(user?.provinsi ?: "", false)
                binding.actvKota.setText(user?.kota ?: "", false)
                binding.actvKecamatan.setText(user?.kecamatan ?: "", false)
                binding.actvKelurahan.setText(user?.kelurahan ?: "", false)
            }
        }
    }

    private fun fetchRegencies(provinceId: String) {
        lifecycleScope.launch {
            try {
                val regencies = wilayahApiService.getRegencies(provinceId)
                regenciesList = regencies
                val names = regencies.map { it.name.toTitleCase() }
                val adapter = ArrayAdapter(this@EditProfileActivity, android.R.layout.simple_dropdown_item_1line, names)
                binding.actvKota.setAdapter(adapter)
                binding.actvKota.showDropDown()
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    private fun fetchDistricts(regencyId: String) {
        lifecycleScope.launch {
            try {
                val districts = wilayahApiService.getDistricts(regencyId)
                districtsList = districts
                val names = districts.map { it.name.toTitleCase() }
                val adapter = ArrayAdapter(this@EditProfileActivity, android.R.layout.simple_dropdown_item_1line, names)
                binding.actvKecamatan.setAdapter(adapter)
                binding.actvKecamatan.showDropDown()
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    private fun fetchVillages(districtId: String) {
        lifecycleScope.launch {
            try {
                val villages = wilayahApiService.getVillages(districtId)
                villagesList = villages
                val names = villages.map { it.name.toTitleCase() }
                val adapter = ArrayAdapter(this@EditProfileActivity, android.R.layout.simple_dropdown_item_1line, names)
                binding.actvKelurahan.setAdapter(adapter)
                binding.actvKelurahan.showDropDown()
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    private fun fetchKomerceDestination() {
        val prov = binding.actvProvinsi.text.toString().trim()
        val kota = binding.actvKota.text.toString().trim()
        val kec  = binding.actvKecamatan.text.toString().trim()
        val kel  = binding.actvKelurahan.text.toString().trim()
        fetchKomerceDestinationDirect(prov, kota, kec, kel)
    }

    private fun fetchKomerceDestinationDirect(prov: String, kota: String, kec: String, kel: String) {
        if (prov.isEmpty() || kota.isEmpty() || kec.isEmpty() || kel.isEmpty()) return
        lifecycleScope.launch {
            try {
                val query = "$prov $kota $kec $kel"
                val response = RetrofitClient.getApiService().searchDestinations(query)
                if (response.isSuccessful && response.body()?.success == true) {
                    val list = response.body()?.data ?: emptyList()
                    var dest = list.firstOrNull()
                    if (dest == null) {
                        val fallbackQuery = "$prov $kota $kec"
                        val fbResponse = RetrofitClient.getApiService().searchDestinations(fallbackQuery)
                        if (fbResponse.isSuccessful && fbResponse.body()?.success == true) {
                            dest = fbResponse.body()?.data?.firstOrNull()
                        }
                    }
                    if (dest != null) {
                        selectedDestinationId = dest.id
                        binding.etKodePos.setText(dest.postalCode ?: "")
                    }
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}

// ── Title Case extension helper ─────────────────────────────────────
fun String.toTitleCase(): String {
    return this.split(" ")
        .filter { it.isNotEmpty() }
        .joinToString(" ") { word ->
            word.lowercase().replaceFirstChar { it.uppercase() }
        }
}

// ── Emsifa Indonesian Wilayah API Service ───────────────────────────
interface WilayahApiService {
    @retrofit2.http.GET("api/provinces.json")
    suspend fun getProvinces(): List<WilayahProvince>

    @retrofit2.http.GET("api/regencies/{provinceId}.json")
    suspend fun getRegencies(@retrofit2.http.Path("provinceId") provinceId: String): List<WilayahRegency>

    @retrofit2.http.GET("api/districts/{regencyId}.json")
    suspend fun getDistricts(@retrofit2.http.Path("regencyId") regencyId: String): List<WilayahDistrict>

    @retrofit2.http.GET("api/villages/{districtId}.json")
    suspend fun getVillages(@retrofit2.http.Path("districtId") districtId: String): List<WilayahVillage>
}

data class WilayahProvince(val id: String, val name: String)
data class WilayahRegency(val id: String, val province_id: String, val name: String)
data class WilayahDistrict(val id: String, val regency_id: String, val name: String)
data class WilayahVillage(val id: String, val district_id: String, val name: String)
