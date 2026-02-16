package com.clearbrowser.ui.browser

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.clearbrowser.R

data class BookmarkItem(val title: String, val url: String)

class BookmarksAdapter(
    private val onItemClick: (BookmarkItem) -> Unit,
    private val onDeleteClick: (BookmarkItem, Int) -> Unit
) : RecyclerView.Adapter<BookmarksAdapter.ViewHolder>() {

    private val items = mutableListOf<BookmarkItem>()

    fun submitList(newItems: List<BookmarkItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun removeItem(position: Int) {
        items.removeAt(position)
        notifyItemRemoved(position)
        notifyItemRangeChanged(position, items.size)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_bookmark, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.bind(item, position)
    }

    override fun getItemCount() = items.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvTitle: TextView = itemView.findViewById(R.id.tv_title)
        private val tvUrl: TextView = itemView.findViewById(R.id.tv_url)
        private val btnDelete: ImageButton = itemView.findViewById(R.id.btn_delete)

        fun bind(item: BookmarkItem, position: Int) {
            tvTitle.text = item.title
            tvUrl.text = item.url

            itemView.setOnClickListener {
                onItemClick(item)
            }

            btnDelete.setOnClickListener {
                onDeleteClick(item, position)
            }
        }
    }
}
