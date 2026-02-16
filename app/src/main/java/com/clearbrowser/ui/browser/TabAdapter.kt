package com.clearbrowser.ui.browser

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.clearbrowser.R

class TabAdapter(
    private val onTabClick: (TabInfo) -> Unit,
    private val onTabClose: (TabInfo) -> Unit
) : ListAdapter<TabInfo, TabAdapter.TabViewHolder>(TabDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TabViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_tab, parent, false)
        return TabViewHolder(view, onTabClick, onTabClose)
    }

    override fun onBindViewHolder(holder: TabViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class TabViewHolder(
        view: View,
        private val onTabClick: (TabInfo) -> Unit,
        private val onTabClose: (TabInfo) -> Unit
    ) : RecyclerView.ViewHolder(view) {

        private val ivFavicon: ImageView = view.findViewById(R.id.iv_favicon)
        private val tvTitle: TextView = view.findViewById(R.id.tv_title)
        private val tvUrl: TextView = view.findViewById(R.id.tv_url)
        private val ivPreview: ImageView = view.findViewById(R.id.iv_preview)
        private val btnClose: ImageButton = view.findViewById(R.id.btn_close_tab)

        fun bind(tab: TabInfo) {
            tvTitle.text = tab.title.ifEmpty { "新标签页" }
            tvUrl.text = tab.url
            
            if (tab.favicon != null) {
                ivFavicon.setImageBitmap(tab.favicon)
            } else {
                ivFavicon.setImageResource(R.drawable.ic_bookmark)
            }
            
            if (tab.preview != null) {
                ivPreview.setImageBitmap(tab.preview)
                ivPreview.scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            } else {
                ivPreview.setImageResource(android.R.color.darker_gray)
            }
            
            itemView.setOnClickListener {
                onTabClick(tab)
            }
            
            btnClose.setOnClickListener {
                onTabClose(tab)
            }
        }
    }

    class TabDiffCallback : DiffUtil.ItemCallback<TabInfo>() {
        override fun areItemsTheSame(oldItem: TabInfo, newItem: TabInfo): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: TabInfo, newItem: TabInfo): Boolean {
            return oldItem == newItem
        }
    }
}
