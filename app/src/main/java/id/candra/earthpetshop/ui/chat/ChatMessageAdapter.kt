package id.candra.earthpetshop.ui.chat

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import id.candra.earthpetshop.data.model.ChatMessage
import id.candra.earthpetshop.databinding.ItemChatMessageBinding
import java.text.SimpleDateFormat
import java.util.*

class ChatMessageAdapter(private val currentUserId: Int) :
    ListAdapter<ChatMessage, ChatMessageAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemChatMessageBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: ItemChatMessageBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(message: ChatMessage) {
            val isOutgoing = message.senderId == currentUserId
            
            var timeString = ""
            if (message.createdAt != null) {
                try {
                    val sdfIn = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'", Locale.getDefault())
                    sdfIn.timeZone = TimeZone.getTimeZone("UTC")
                    val date = sdfIn.parse(message.createdAt)
                    
                    val sdfOut = SimpleDateFormat("HH:mm", Locale.getDefault())
                    if (date != null) {
                        timeString = sdfOut.format(date)
                    }
                } catch (e: Exception) {
                    try {
                        val sdfIn = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault())
                        sdfIn.timeZone = TimeZone.getTimeZone("UTC")
                        val date = sdfIn.parse(message.createdAt)
                        
                        val sdfOut = SimpleDateFormat("HH:mm", Locale.getDefault())
                        if (date != null) {
                            timeString = sdfOut.format(date)
                        }
                    } catch (e2: Exception) {
                        // Ignore
                    }
                }
            }

            if (isOutgoing) {
                binding.layoutIncoming.visibility = View.GONE
                binding.layoutOutgoing.visibility = View.VISIBLE
                binding.tvOutgoingMessage.text = message.message
                binding.tvOutgoingTime.text = timeString
            } else {
                binding.layoutOutgoing.visibility = View.GONE
                binding.layoutIncoming.visibility = View.VISIBLE
                binding.tvIncomingMessage.text = message.message
                binding.tvIncomingTime.text = timeString
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<ChatMessage>() {
        override fun areItemsTheSame(oldItem: ChatMessage, newItem: ChatMessage) =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: ChatMessage, newItem: ChatMessage) =
            oldItem == newItem
    }
}
