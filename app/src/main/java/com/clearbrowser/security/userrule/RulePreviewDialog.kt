package com.clearbrowser.security.userrule

import android.app.Dialog
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast
import com.clearbrowser.R
import com.clearbrowser.databinding.DialogRulePreviewBinding

class RulePreviewDialog(
    context: Context,
    private val ruleInfo: ElementSelectionBridge.ElementRuleInfo,
    private val onSave: (List<ElementSelectionBridge.SuggestedRule>) -> Unit,
    private val onValidate: ((String) -> Boolean)? = null
) : Dialog(context, R.style.Theme_ClearBrowser_Dialog) {

    private val binding: DialogRulePreviewBinding
    private val selectedRules = mutableListOf<ElementSelectionBridge.SuggestedRule>()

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
        val defaultName = generateDefaultRuleName()
        binding.tvTitle.text = context.getString(R.string.add_rule)
        
        binding.tvElementInfo.text = buildString {
            append("规则名称: $defaultName")
            append("\n\n元素: ${ruleInfo.tagName}")
            if (ruleInfo.id != null) {
                append("\nID: ${ruleInfo.id}")
            }
            if (ruleInfo.className != null) {
                append("\n类名: ${ruleInfo.className}")
            }
            append("\n尺寸: ${ruleInfo.width}x${ruleInfo.height}")
            if (ruleInfo.innerText != null) {
                append("\n内容: ${ruleInfo.innerText.take(50)}")
            }
        }
        binding.tvElementInfo.visibility = View.VISIBLE
        
        binding.etRuleName.setText(defaultName)
        
        ruleInfo.suggestedRules.forEachIndexed { index, rule ->
            val radioButton = RadioButton(context).apply {
                id = View.generateViewId()
                text = "${rule.description}\n${rule.rule}"
                tag = rule
                isChecked = index == 0
                setPadding(0, 16, 0, 16)
            }
            binding.rgSuggestedRules.addView(radioButton)
            
            if (index == 0) {
                selectedRules.add(rule)
            }
        }
        
        if (ruleInfo.suggestedRules.isEmpty()) {
            binding.rgSuggestedRules.visibility = View.GONE
        }
    }
    
    private fun generateDefaultRuleName(): String {
        val timestamp = System.currentTimeMillis()
        val domain = try {
            java.net.URI(ruleInfo.pageUrl).host ?: "unknown"
        } catch (e: Exception) {
            "unknown"
        }
        
        return when {
            ruleInfo.id != null -> "屏蔽 #${ruleInfo.id} - $domain"
            ruleInfo.className != null -> {
                val shortClass = ruleInfo.className.split(" ").firstOrNull() ?: ""
                "屏蔽 .$shortClass - $domain"
            }
            else -> "屏蔽 ${ruleInfo.tagName} - $domain ($timestamp)"
        }
    }

    private fun setupListeners() {
        binding.rgSuggestedRules.setOnCheckedChangeListener { _, checkedId ->
            val radioButton = binding.rgSuggestedRules.findViewById<RadioButton>(checkedId)
            val rule = radioButton?.tag as? ElementSelectionBridge.SuggestedRule
            
            selectedRules.clear()
            rule?.let { selectedRules.add(it) }
        }
        
        binding.btnCancel.setOnClickListener {
            dismiss()
        }
        
        binding.btnSave.setOnClickListener {
            val customRule = binding.etCustomRule.text.toString().trim()
            val ruleName = binding.etRuleName.text.toString().trim()
            
            val rulesToSave = mutableListOf<ElementSelectionBridge.SuggestedRule>()
            
            if (customRule.isNotEmpty()) {
                if (!validateRule(customRule)) {
                    Toast.makeText(context, "规则格式无效，请检查", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                
                if (onValidate != null && !onValidate.invoke(customRule)) {
                    Toast.makeText(context, "规则在当前页面验证失败", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                
                val type = when {
                    customRule.startsWith("##") -> "css"
                    customRule.startsWith("||") -> "url"
                    customRule.contains("+js(") -> "script"
                    else -> "url"
                }
                
                rulesToSave.add(ElementSelectionBridge.SuggestedRule(
                    type = type,
                    rule = customRule,
                    description = ruleName.ifEmpty { "自定义规则" }
                ))
            } else {
                if (selectedRules.isEmpty()) {
                    Toast.makeText(context, R.string.error_invalid_rule, Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                
                val validatedRules = selectedRules.filter { rule ->
                    validateRule(rule.rule)
                }
                
                if (validatedRules.isEmpty()) {
                    Toast.makeText(context, "规则格式无效", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                
                rulesToSave.addAll(validatedRules.map { rule ->
                    rule.copy(description = ruleName.ifEmpty { rule.description })
                })
            }
            
            if (rulesToSave.isEmpty()) {
                Toast.makeText(context, R.string.error_invalid_rule, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            onSave(rulesToSave)
            dismiss()
            
            Toast.makeText(context, R.string.rule_added, Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun validateRule(rule: String): Boolean {
        return when {
            rule.startsWith("##") -> {
                val selector = rule.substring(2)
                selector.isNotEmpty() && selector.length < 500
            }
            rule.startsWith("||") -> {
                val domain = rule.substring(2).trimEnd('^')
                domain.isNotEmpty() && domain.contains(".")
            }
            else -> rule.isNotEmpty()
        }
    }
}
