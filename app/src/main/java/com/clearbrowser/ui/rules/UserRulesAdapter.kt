package com.clearbrowser.ui.rules

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.clearbrowser.R
import com.clearbrowser.data.database.entity.UserRuleEntity
import com.clearbrowser.databinding.ItemUserRuleBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class UserRulesAdapter(
    private val onEdit: (UserRuleEntity) -> Unit,
    private val onDelete: (UserRuleEntity) -> Unit,
    private val onToggle: (UserRuleEntity) -> Unit
) : ListAdapter<UserRuleEntity, UserRulesAdapter.RuleViewHolder>(RuleDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RuleViewHolder {
        val binding = ItemUserRuleBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return RuleViewHolder(binding)
    }

    override fun onBindViewHolder(holder: RuleViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class RuleViewHolder(
        private val binding: ItemUserRuleBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(rule: UserRuleEntity) {
            binding.tvRuleText.text = rule.ruleText
            
            val typeText = when (rule.ruleType) {
                UserRuleEntity.TYPE_URL -> itemView.context.getString(R.string.rule_type_url)
                UserRuleEntity.TYPE_CSS -> itemView.context.getString(R.string.rule_type_css)
                UserRuleEntity.TYPE_SCRIPT -> itemView.context.getString(R.string.rule_type_script)
                else -> ""
            }
            binding.tvRuleType.text = typeText
            
            val categoryText = when (rule.category) {
                UserRuleEntity.CATEGORY_AD -> itemView.context.getString(R.string.category_ad)
                UserRuleEntity.CATEGORY_POPUP -> itemView.context.getString(R.string.category_popup)
                UserRuleEntity.CATEGORY_REDIRECT -> itemView.context.getString(R.string.category_redirect)
                UserRuleEntity.CATEGORY_TRACKER -> itemView.context.getString(R.string.category_tracker)
                else -> ""
            }
            
            rule.domain?.let { domain ->
                binding.tvDomain.text = domain
                binding.tvDomain.visibility = android.view.View.VISIBLE
            } ?: run {
                binding.tvDomain.visibility = android.view.View.GONE
            }
            
            binding.tvHitCount.text = itemView.context.getString(
                R.string.today_blocked,
                rule.hitCount
            )
            
            binding.switchEnabled.isChecked = rule.isEnabled
            binding.switchEnabled.setOnCheckedChangeListener { _, _ ->
                onToggle(rule)
            }
            
            binding.btnEdit.setOnClickListener { onEdit(rule) }
            binding.btnDelete.setOnClickListener { onDelete(rule) }
        }
    }

    class RuleDiffCallback : DiffUtil.ItemCallback<UserRuleEntity>() {
        override fun areItemsTheSame(oldItem: UserRuleEntity, newItem: UserRuleEntity): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: UserRuleEntity, newItem: UserRuleEntity): Boolean {
            return oldItem == newItem
        }
    }
}
