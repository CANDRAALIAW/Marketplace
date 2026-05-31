package id.candra.earthpetshop.data.local

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import id.candra.earthpetshop.data.model.User

class TokenManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("earth_petshop_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        const val KEY_TOKEN = "auth_token"
        const val KEY_USER  = "user_data"
        const val KEY_ROLE  = "user_role"
    }

    fun saveToken(token: String) {
        prefs.edit().putString(KEY_TOKEN, token).apply()
    }

    fun getToken(): String? = prefs.getString(KEY_TOKEN, null)

    fun saveUser(user: User) {
        prefs.edit()
            .putString(KEY_USER, gson.toJson(user))
            .putString(KEY_ROLE, user.role)
            .apply()
    }

    fun getUser(): User? {
        val json = prefs.getString(KEY_USER, null) ?: return null
        return try {
            gson.fromJson(json, User::class.java)
        } catch (e: Exception) {
            null
        }
    }

    fun getRole(): String = prefs.getString(KEY_ROLE, "customer") ?: "customer"

    fun isLoggedIn(): Boolean = !getToken().isNullOrEmpty()

    fun clear() {
        prefs.edit().clear().apply()
    }
}
