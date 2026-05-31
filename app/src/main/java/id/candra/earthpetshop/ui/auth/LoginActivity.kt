package id.candra.earthpetshop.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.data.model.LoginRequest
import id.candra.earthpetshop.databinding.ActivityLoginBinding
import id.candra.earthpetshop.ui.admin.AdminMainActivity
import id.candra.earthpetshop.ui.branch.BranchMainActivity
import id.candra.earthpetshop.ui.buyer.BuyerMainActivity
import id.candra.earthpetshop.util.Constants
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var tokenManager: TokenManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        tokenManager = TokenManager(this)
        RetrofitClient.init(tokenManager)

        binding.btnLogin.setOnClickListener { doLogin() }
        binding.tvRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun doLogin() {
        val email    = binding.etEmail.text?.toString()?.trim() ?: ""
        val password = binding.etPassword.text?.toString() ?: ""

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Email dan password wajib diisi", Toast.LENGTH_SHORT).show()
            return
        }

        setLoading(true)

        lifecycleScope.launch {
            try {
                val response = RetrofitClient.getApiService().login(
                    LoginRequest(email = email, password = password)
                )

                if (response.isSuccessful && response.body()?.success == true) {
                    val authData = response.body()!!.data!!
                    tokenManager.saveToken(authData.token)
                    tokenManager.saveUser(authData.user)

                    navigateToHome(authData.user.role)
                } else {
                    val msg = response.body()?.message ?: "Login gagal"
                    Toast.makeText(this@LoginActivity, msg, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@LoginActivity, "Gagal terhubung ke server: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                setLoading(false)
            }
        }
    }

    private fun navigateToHome(role: String) {
        val intent = when (role) {
            Constants.ROLE_ADMIN  -> Intent(this, AdminMainActivity::class.java)
            Constants.ROLE_BRANCH -> Intent(this, BranchMainActivity::class.java)
            else                  -> Intent(this, BuyerMainActivity::class.java)
        }
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun setLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnLogin.isEnabled     = !loading
    }
}
