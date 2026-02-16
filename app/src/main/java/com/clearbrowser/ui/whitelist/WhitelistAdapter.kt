package com.clearbrowser.ui.whitelist

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.clearbrowser.R

class WhitelistAdapter(
    private val onDeleteClick: (String) -> Unit
) : ListAdapter<String, WhitelistAdapter.ViewHolder>(DiffCallback) {
    
    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val domainText: TextView = view.findViewById(R.id.text_domain)
        val deleteButton: ImageButton = view.findViewById(R.id.btn_delete)
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_whitelist, parent, false)
        return ViewHolder(view)
    }
    
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val domain = currentList[position]
        holder.domainText.text = domain
        holder.deleteButton.setOnClickListener {
            onDeleteClick(domain)
        }
    }
    
    companion object DiffCallback : DiffUtil.ItemCallback<String>() {
        override fun areItemsTheSame(oldItem: String, newItem: String): Boolean {
            return oldItem == newItem
        }
        
        override fun areContentsTheSame(oldItem: String, newItem: String): Boolean {
            return oldItem == newItem
        }
    }
}
