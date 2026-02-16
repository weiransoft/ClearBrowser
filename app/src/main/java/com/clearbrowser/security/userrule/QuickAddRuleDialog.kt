package com.clearbrowser.security.userrule

import android.app.Dialog
import android.content.Context
import android.view.LayoutInflater
import android.widget.Toast
import com.clearbrowser.R
import com.clearbrowser.data.database.entity.UserRuleEntity
import com.clearbrowser.databinding.DialogRulePreviewBinding

class QuickAddRuleDialog(
    context: Context,
    private val suggestion: TriggeredRuleHandler.RuleSuggestion,
    private val onSave: (UserRuleEntity) -> Unit
) : Dialog(context, R.style.Theme_ClearBrowser_Dialog) {

    private val binding: DialogRulePreviewBinding

    init {
        binding = DialogRulePreviewBinding.inflate(LayoutInflater.from(context))
        setContentView(binding.root)
        
        setupViews()
        setupListeners()
        
        window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.9).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun setupViews() {
        binding.tvTitle.text = context.getString(R.string.add_rule)
        binding.tvElementInfo.visibility = android.view.View.GONE
        
        val suggestedRule = ElementSelectionBridge.SuggestedRule(
            type = "url",
            rule = suggestion.suggestedUrlRule,
            description = suggestion.description
        )
        
        val radioButton = android.widget.RadioButton(context).apply {
            id = android.view.View.generateViewId()
            text = "${suggestion.description}\n${suggestion.suggestedUrlRule}"
            tag = suggestedRule
            isChecked = true
            setPadding(0, 16, 0, 16)
        }
        binding.rgSuggestedRules.addView(radioButton)
    }

    private fun setupListeners() {
        binding.btnCancel.setOnClickListener {
            dismiss()
        }
        
        binding.btnSave.setOnClickListener {
            val customRule = binding.etCustomRule.text.toString().trim()
            
            val ruleText = if (customRule.isNotEmpty()) {
                customRule
            } else {
                suggestion.suggestedUrlRule
            }
            
            val ruleType = when {
                ruleText.startsWith("##") -> UserRuleEntity.TYPE_CSS
                ruleText.startsWith("||") -> UserRuleEntity.TYPE_URL
                ruleText.contains("+js(") -> UserRuleEntity.TYPE_SCRIPT
                else -> UserRuleEntity.TYPE_URL
            }
            
            val category = when (suggestion.type) {
                TriggeredRuleHandler.RuleType.AD -> UserRuleEntity.CATEGORY_AD
                TriggeredRuleHandler.RuleType.POPUP -> UserRuleEntity.CATEGORY_POPUP
                TriggeredRuleHandler.RuleType.REDIRECT -> UserRuleEntity.CATEGORY_REDIRECT
                TriggeredRuleHandler.RuleType.TRACKER -> UserRuleEntity.CATEGORY_TRACKER
            }
            
            val domain = extractDomain(ruleText)
            
            val rule = UserRuleEntity(
                ruleText = ruleText,
                ruleType = ruleType,
                category = category,
                domain = domain
            )
            
            onSave(rule)
            dismiss()
            
            Toast.makeText(context, R.string.rule_added, Toast.LENGTH_SHORT).show()
        }
    }

    private fun extractDomain(rule: String): String? {
        return when {
            rule.startsWith("||") && rule.contains("^") -> {
                rule.substring(2).substringBefore("^")
            }
            else -> null
        }
    }
}
