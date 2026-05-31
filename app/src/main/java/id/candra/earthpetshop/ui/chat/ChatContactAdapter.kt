package id.candra.earthpetshop.ui.chat

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import id.candra.earthpetshop.R
import id.candra.earthpetshop.data.model.ChatContact
import id.candra.earthpetshop.databinding.ItemChatContactBinding
import java.text.SimpleDateFormat
import java.util.*

class ChatContactAdapter(
    private val onItemClick: (ChatContact) -> Unit
) : ListAdapter<ChatContact, ChatContactAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemChatContactBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: ItemChatContactBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(contact: ChatContact) {
            binding.apply {
                tvName.text = contact.name
                tvLastMessage.text = contact.lastMessage ?: "Belum ada pesan"
                
                if (contact.lastMessageTime != null) {
                    try {
                        val sdfIn = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'", Locale.getDefault())
                        sdfIn.timeZone = TimeZone.getTimeZone("UTC")
                        val date = sdfIn.parse(contact.lastMessageTime)
                        
                        val sdfOut = SimpleDateFormat("HH:mm", Locale.getDefault())
                        tvTime.text = if (date != null) sdfOut.format(date) else ""
                    } catch (e: Exception) {
                        try {
                            val sdfIn = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault())
                            sdfIn.timeZone = TimeZone.getTimeZone("UTC")
                            val date = sdfIn.parse(contact.lastMessageTime)
                            
                            val sdfOut = SimpleDateFormat("HH:mm", Locale.getDefault())
                            tvTime.text = if (date != null) sdfOut.format(date) else ""
                        } catch (e2: Exception) {
                            tvTime.text = ""
                        }
                    }
                } else {
                    tvTime.text = ""
                }

                if (contact.unreadCount > 0) {
                    tvUnreadBadge.visibility = View.VISIBLE
                    tvUnreadBadge.text = contact.unreadCount.toString()
                } else {
                    tvUnreadBadge.visibility = View.GONE
                }

                Glide.with(itemView.context)
                    .load(contact.avatarUrl)
                    .placeholder(R.drawable.ic_chat)
                    .error(R.drawable.ic_chat)
                    .into(ivAvatar)

                root.setOnClickListener {
                    onItemClick(contact)
                }
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<ChatContact>() {
        override fun areItemsTheSame(oldItem: ChatContact, newItem: ChatContact) =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: ChatContact, newItem: ChatContact) =
            oldItem == newItem
    }
}
