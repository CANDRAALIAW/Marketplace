package id.candra.earthpetshop.ui.chat

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.databinding.ActivityChatListBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChatListActivity : AppCompatActivity() {
    private lateinit var binding: ActivityChatListBinding
    private lateinit var adapter: ChatContactAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val tokenManager = TokenManager(this)
        RetrofitClient.init(tokenManager)

        setupToolbar()
        setupRecyclerView()

        binding.swipeRefresh.setOnRefreshListener {
            loadChats()
        }
    }

    override fun onResume() {
        super.onResume()
        loadChats()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Chat"
        binding.toolbar.setNavigationOnClickListener { onBackPressed() }
    }

    private fun setupRecyclerView() {
        adapter = ChatContactAdapter { contact ->
            val intent = Intent(this, ChatActivity::class.java).apply {
                putExtra("USER_ID", contact.id)
                putExtra("USER_NAME", contact.name)
            }
            startActivity(intent)
        }
        binding.rvChats.layoutManager = LinearLayoutManager(this)
        binding.rvChats.adapter = adapter
    }

    private fun loadChats() {
        binding.swipeRefresh.isRefreshing = true
        binding.tvEmpty.visibility = View.GONE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val response = RetrofitClient.getApiService().getChats()
                withContext(Dispatchers.Main) {
                    binding.swipeRefresh.isRefreshing = false
                    if (response.isSuccessful) {
                        val contacts = response.body()?.data ?: emptyList()
                        adapter.submitList(contacts)
                        if (contacts.isEmpty()) {
                            binding.tvEmpty.visibility = View.VISIBLE
                        }
                    } else {
                        Toast.makeText(this@ChatListActivity, "Gagal memuat daftar chat", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.swipeRefresh.isRefreshing = false
                    Toast.makeText(this@ChatListActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
