package com.clearbrowser.ui.history

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.clearbrowser.databinding.ItemHistoryBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryAdapter(
    private val onItemClick: (HistoryItem) -> Unit,
    private val onItemLongClick: (HistoryItem) -> Boolean,
    private val onDeleteClick: (HistoryItem) -> Unit
) : ListAdapter<HistoryAdapter.HistoryItem, HistoryAdapter.ViewHolder>(DiffCallback) {

    data class HistoryItem(
        val id: Long,
        val url: String,
        val title: String?,
        val visitedAt: Long
    ) {
        fun getDomain(): String {
            return try {
                val uri = java.net.URI(url)
                uri.host ?: url
            } catch (e: Exception) {
                url
            }
        }
        
        fun getDisplayTime(): String {
            val now = System.currentTimeMillis()
            val diff = now - visitedAt
            
            return when {
                diff < 60_000 -> "刚刚"
                diff < 3600_000 -> "${diff / 60_000}分钟前"
                diff < 86400_000 -> "${diff / 3600_000}小时前"
                diff < 604800_000 -> "${diff / 86400_000}天前"
                else -> {
                    val format = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
                    format.format(Date(visitedAt))
                }
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<HistoryItem>() {
        override fun areItemsTheSame(oldItem: HistoryItem, newItem: HistoryItem): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: HistoryItem, newItem: HistoryItem): Boolean {
            return oldItem == newItem
        }
    }

    class ViewHolder(
        private val binding: ItemHistoryBinding,
        private val onItemClick: (HistoryItem) -> Unit,
        private val onItemLongClick: (HistoryItem) -> Boolean,
        private val onDeleteClick: (HistoryItem) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: HistoryItem) {
            binding.apply {
                titleText.text = item.title ?: item.getDomain()
                urlText.text = item.url
                timeText.text = item.getDisplayTime()
                
                val faviconUrl = "https://www.google.com/s2/favicons?domain=${item.getDomain()}&sz=64"
                
                root.setOnClickListener { onItemClick(item) }
                root.setOnLongClickListener { onItemLongClick(item) }
                
                deleteButton.setOnClickListener { onDeleteClick(item) }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemHistoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding, onItemClick, onItemLongClick, onDeleteClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
}
