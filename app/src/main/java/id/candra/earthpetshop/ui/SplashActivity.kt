package id.candra.earthpetshop.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import id.candra.earthpetshop.R
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.ui.admin.AdminMainActivity
import id.candra.earthpetshop.ui.auth.LoginActivity
import id.candra.earthpetshop.ui.branch.BranchMainActivity
import id.candra.earthpetshop.ui.buyer.BuyerMainActivity
import id.candra.earthpetshop.util.Constants

@SuppressLint("CustomSplashScreen")
class SplashActivity : AppCompatActivity() {

    private lateinit var tokenManager: TokenManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        tokenManager = TokenManager(this)
        RetrofitClient.init(tokenManager)

        Handler(Looper.getMainLooper()).postDelayed({
            navigateBasedOnRole()
        }, 1800)
    }

    private fun navigateBasedOnRole() {
        if (!tokenManager.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
        } else {
            val intent = when (tokenManager.getRole()) {
                Constants.ROLE_ADMIN  -> Intent(this, AdminMainActivity::class.java)
                Constants.ROLE_BRANCH -> Intent(this, BranchMainActivity::class.java)
                else                  -> Intent(this, BuyerMainActivity::class.java)
            }
            startActivity(intent)
        }
        finish()
    }
}
