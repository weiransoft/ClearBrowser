package com.clearbrowser.ui.rules

import android.app.Dialog
import android.content.Context
import android.view.LayoutInflater
import android.widget.ArrayAdapter
import android.widget.Toast
import com.clearbrowser.R
import com.clearbrowser.data.database.entity.UserRuleEntity
import com.clearbrowser.databinding.DialogEditRuleBinding

class EditRuleDialog(
    context: Context,
    private val rule: UserRuleEntity,
    private val onSave: (UserRuleEntity) -> Unit
) : Dialog(context, R.style.Theme_ClearBrowser_Dialog) {

    private val binding: DialogEditRuleBinding

    init {
        binding = DialogEditRuleBinding.inflate(LayoutInflater.from(context))
        setContentView(binding.root)
        
        setupViews()
        setupListeners()
        
        window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.9).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun setupViews() {
        binding.etRuleText.setText(rule.ruleText)
        
        val types = listOf(
            context.getString(R.string.rule_type_url),
            context.getString(R.string.rule_type_css),
            context.getString(R.string.rule_type_script)
        )
        val typeAdapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, types)
        binding.spinnerRuleType.adapter = typeAdapter
        binding.spinnerRuleType.setSelection(rule.ruleType)
        
        val categories = listOf(
            context.getString(R.string.category_ad),
            context.getString(R.string.category_popup),
            context.getString(R.string.category_redirect),
            context.getString(R.string.category_tracker)
        )
        val categoryAdapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, categories)
        binding.spinnerCategory.adapter = categoryAdapter
        binding.spinnerCategory.setSelection(rule.category)
        
        rule.domain?.let {
            binding.etDomain.setText(it)
        }
    }

    private fun setupListeners() {
        binding.btnCancel.setOnClickListener {
            dismiss()
        }
        
        binding.btnSave.setOnClickListener {
            val ruleText = binding.etRuleText.text.toString().trim()
            
            if (ruleText.isEmpty()) {
                Toast.makeText(context, R.string.error_invalid_rule, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            val updatedRule = rule.copy(
                ruleText = ruleText,
                ruleType = binding.spinnerRuleType.selectedItemPosition,
                category = binding.spinnerCategory.selectedItemPosition,
                domain = binding.etDomain.text.toString().trim().ifEmpty { null },
                updatedAt = System.currentTimeMillis()
            )
            
            onSave(updatedRule)
            dismiss()
        }
    }
}
