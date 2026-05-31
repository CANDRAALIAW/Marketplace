package id.candra.earthpetshop.ui.chat

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import id.candra.earthpetshop.data.api.RetrofitClient
import id.candra.earthpetshop.data.local.TokenManager
import id.candra.earthpetshop.databinding.ActivityChatBinding
import id.candra.earthpetshop.util.*
import kotlinx.coroutines.*

class ChatActivity : AppCompatActivity() {
    private lateinit var binding: ActivityChatBinding
    private lateinit var adapter: ChatMessageAdapter
    private var targetUserId: Int = 0
    private var targetUserName: String = ""
    private var currentUserId: Int = 0

    private var pollJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    companion object {
        private const val TAG = "ChatActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        targetUserId = intent.getIntExtra("USER_ID", 0)
        targetUserName = intent.getStringExtra("USER_NAME") ?: "Chat"

        val tokenManager = TokenManager(this)
        RetrofitClient.init(tokenManager)
        currentUserId = tokenManager.getUser()?.id ?: 0

        Log.d(TAG, "Init: currentUserId=$currentUserId, targetUserId=$targetUserId")

        if (targetUserId == 0) {
            Toast.makeText(this, "ID penjual tidak valid", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        setupToolbar()
        setupRecyclerView()
        setupOrderInfoCard()

        binding.btnSend.setOnClickListener {
            val message = binding.etMessage.text.toString().trim()
            if (message.isNotEmpty()) {
                sendMessage(message)
            }
        }
    }

    private fun setupOrderInfoCard() {
        val orderCode = intent.getStringExtra("ORDER_CODE")
        val orderSummary = intent.getStringExtra("ORDER_SUMMARY")
        val orderStatus = intent.getStringExtra("ORDER_STATUS")
        val orderProductImage = intent.getStringExtra("ORDER_PRODUCT_IMAGE")

        if (!orderCode.isNullOrEmpty()) {
            binding.cardOrderInfo.visibility = View.VISIBLE
            binding.tvOrderCode.text = "#$orderCode"
            binding.tvOrderSummary.text = orderSummary ?: ""
            binding.tvOrderStatus.text = orderStatus?.toStatusLabel() ?: ""
            orderStatus?.let { status ->
                try {
                    binding.tvOrderStatus.setBackgroundColor(status.toStatusColor(this))
                } catch (e: Exception) {
                    // Fallback in case of color resource error
                }
            }
            binding.ivOrderProduct.loadFromServer(orderProductImage)

            binding.btnDismissOrderCard.setOnClickListener {
                binding.cardOrderInfo.visibility = View.GONE
            }
        } else {
            binding.cardOrderInfo.visibility = View.GONE
        }
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = targetUserName
        binding.toolbar.setNavigationOnClickListener { onBackPressed() }
    }

    private fun setupRecyclerView() {
        adapter = ChatMessageAdapter(currentUserId)
        val layoutManager = LinearLayoutManager(this)
        layoutManager.stackFromEnd = true
        binding.rvMessages.layoutManager = layoutManager
        binding.rvMessages.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        startPolling()
        markAsRead()
    }

    override fun onPause() {
        super.onPause()
        stopPolling()
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                loadMessages()
                delay(3000)
            }
        }
    }

    private fun stopPolling() {
        pollJob?.cancel()
    }

    private suspend fun loadMessages() {
        try {
            val response = withContext(Dispatchers.IO) {
                RetrofitClient.getApiService().getChatMessages(targetUserId)
            }
            Log.d(TAG, "loadMessages: code=${response.code()}, success=${response.isSuccessful}")

            if (response.isSuccessful) {
                val messages = response.body()?.data ?: emptyList()
                Log.d(TAG, "loadMessages: got ${messages.size} messages")

                val isAtBottom = !binding.rvMessages.canScrollVertically(1)
                val isNewMessage = messages.size > adapter.currentList.size

                adapter.submitList(messages) {
                    if (isAtBottom && messages.isNotEmpty()) {
                        binding.rvMessages.scrollToPosition(adapter.itemCount - 1)
                    }
                }

                if (isNewMessage && messages.lastOrNull()?.senderId == targetUserId) {
                    markAsRead()
                }
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e(TAG, "loadMessages error: ${response.code()} - $errorBody")
            }
        } catch (e: Exception) {
            Log.e(TAG, "loadMessages exception: ${e.message}", e)
        }
    }

    private fun sendMessage(message: String) {
        binding.etMessage.setText("")
        binding.btnSend.isEnabled = false

        scope.launch {
            try {
                val body: Map<String, Any> = mapOf(
                    "receiver_id" to targetUserId,
                    "message" to message
                )

                Log.d(TAG, "sendMessage: to=$targetUserId, msg=$message")

                val response = withContext(Dispatchers.IO) {
                    RetrofitClient.getApiService().sendChatMessage(body)
                }

                Log.d(TAG, "sendMessage response: code=${response.code()}, success=${response.isSuccessful}")

                if (response.isSuccessful) {
                    // Langsung reload pesan setelah kirim berhasil
                    loadMessages()
                } else {
                    val errorBody = response.errorBody()?.string()
                    Log.e(TAG, "sendMessage error: ${response.code()} - $errorBody")
                    Toast.makeText(this@ChatActivity, "Gagal: ${response.code()} - ${errorBody?.take(100)}", Toast.LENGTH_LONG).show()
                    // Kembalikan pesan ke input box
                    binding.etMessage.setText(message)
                }
            } catch (e: Exception) {
                Log.e(TAG, "sendMessage exception: ${e.message}", e)
                Toast.makeText(this@ChatActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                binding.etMessage.setText(message)
            } finally {
                binding.btnSend.isEnabled = true
            }
        }
    }

    private fun markAsRead() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                RetrofitClient.getApiService().markChatAsRead(targetUserId)
            } catch (e: Exception) {
                Log.e(TAG, "markAsRead error: ${e.message}")
            }
        }
    }
}
