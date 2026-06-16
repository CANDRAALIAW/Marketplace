package id.candra.earthpetshop.ui.buyer.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.databinding.FragmentProfileBinding
import id.candra.earthpetshop.ui.auth.LoginActivity
import id.candra.earthpetshop.R
import androidx.navigation.fragment.findNavController
import id.candra.earthpetshop.util.*
import kotlinx.coroutines.launch

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private lateinit var tokenManager: TokenManager

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    private val editProfileLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            fetchLatestUserProfile()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        tokenManager = TokenManager(requireContext())
        RetrofitClient.init(tokenManager)

        loadUserProfile()
        fetchLatestUserProfile()

        binding.menuEditProfile.setOnClickListener {
            val intent = Intent(requireContext(), EditProfileActivity::class.java)
            editProfileLauncher.launch(intent)
        }

        binding.menuWishlist.setOnClickListener {
            findNavController().navigate(R.id.wishlistFragment)
        }

        binding.menuHelpFaq.setOnClickListener {
            startActivity(Intent(requireContext(), HelpFaqActivity::class.java))
        }

        binding.btnLogout.setOnClickListener { doLogout() }
    }

    private fun fetchLatestUserProfile() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().getProfile()
                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.success == true && apiResponse.data != null) {
                        tokenManager.saveUser(apiResponse.data)
                        loadUserProfile()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun loadUserProfile() {
        val user = tokenManager.getUser()
        binding.tvName.text  = user?.nama ?: ""
        binding.tvEmail.text = user?.email ?: ""
        binding.tvRole.text  = user?.role?.uppercase() ?: ""
        binding.tvPhone.text = user?.noHp ?: "-"
        binding.tvAddress.text = user?.alamat ?: "-"
        binding.imgAvatar.loadFromServer(user?.avatar)

        binding.tvOrderCount.text = (user?.ordersCount ?: 0).toString()
        binding.tvWishlistCount.text = (user?.wishlistCount ?: 0).toString()

        val createdDate = user?.createdAt
        val joinYear = if (!createdDate.isNullOrEmpty()) {
            val yearMatch = Regex("\\d{4}").find(createdDate)
            yearMatch?.value ?: "2024"
        } else {
            "2024"
        }
        binding.tvJoinYear.text = joinYear
    }

    private fun doLogout() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                RetrofitClient.getApiService().logout()
            } catch (e: Exception) { }
            tokenManager.clear()
            RetrofitClient.reset()
            val intent = Intent(requireContext(), LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
