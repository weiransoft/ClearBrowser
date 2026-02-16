package com.clearbrowser.ui.rules

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.clearbrowser.ClearBrowserApp
import com.clearbrowser.R
import com.clearbrowser.data.database.entity.UserRuleEntity
import com.clearbrowser.databinding.ActivityUserRulesBinding
import com.clearbrowser.security.userrule.QuickAddRuleDialog
import com.clearbrowser.security.userrule.TriggeredRuleHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class UserRulesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUserRulesBinding
    private lateinit var adapter: UserRulesAdapter
    private val userRuleDao by lazy { ClearBrowserApp.instance.database.userRuleDao() }
    private var currentCategory = CATEGORY_ALL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUserRulesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        setupTabs()
        setupFab()
        observeRules()
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setupRecyclerView() {
        adapter = UserRulesAdapter(
            onEdit = { rule -> showEditDialog(rule) },
            onDelete = { rule -> deleteRule(rule) },
            onToggle = { rule -> toggleRule(rule) }
        )
        
        binding.rvRules.apply {
            layoutManager = LinearLayoutManager(this@UserRulesActivity)
            adapter = this@UserRulesActivity.adapter
        }
    }

    private fun setupTabs() {
        binding.tabLayout.addOnTabSelectedListener(object : com.google.android.material.tabs.TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: com.google.android.material.tabs.TabLayout.Tab?) {
                currentCategory = when (tab?.position) {
                    0 -> UserRuleEntity.CATEGORY_AD
                    1 -> UserRuleEntity.CATEGORY_POPUP
                    2 -> UserRuleEntity.CATEGORY_TRACKER
                    else -> CATEGORY_ALL
                }
                observeRules()
            }
            
            override fun onTabUnselected(tab: com.google.android.material.tabs.TabLayout.Tab?) {}
            override fun onTabReselected(tab: com.google.android.material.tabs.TabLayout.Tab?) {}
        })
    }

    private fun setupFab() {
        binding.fabAddRule.setOnClickListener {
            showAddRuleDialog()
        }
    }

    private fun observeRules() {
        lifecycleScope.launch {
            val rulesFlow = if (currentCategory == CATEGORY_ALL) {
                userRuleDao.getAllRules()
            } else {
                userRuleDao.getRulesByCategory(currentCategory)
            }
            
            rulesFlow.collect { rules ->
                adapter.submitList(rules)
                binding.tvEmpty.visibility = if (rules.isEmpty()) {
                    android.view.View.VISIBLE
                } else {
                    android.view.View.GONE
                }
            }
        }
    }

    private fun showAddRuleDialog() {
        val suggestion = TriggeredRuleHandler.RuleSuggestion(
            type = TriggeredRuleHandler.RuleType.AD,
            suggestedUrlRule = "||example.com^",
            description = getString(R.string.custom_rule)
        )
        
        QuickAddRuleDialog(this, suggestion) { rule ->
            saveRule(rule)
        }.show()
    }

    private fun showEditDialog(rule: UserRuleEntity) {
        val dialog = EditRuleDialog(this, rule) { updatedRule ->
            updateRule(updatedRule)
        }
        dialog.show()
    }

    private fun saveRule(rule: UserRuleEntity) {
        lifecycleScope.launch(Dispatchers.IO) {
            userRuleDao.insert(rule)
            withContext(Dispatchers.Main) {
                Toast.makeText(this@UserRulesActivity, R.string.rule_added, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateRule(rule: UserRuleEntity) {
        lifecycleScope.launch(Dispatchers.IO) {
            userRuleDao.update(rule)
            withContext(Dispatchers.Main) {
                Toast.makeText(this@UserRulesActivity, R.string.rule_updated, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun deleteRule(rule: UserRuleEntity) {
        lifecycleScope.launch(Dispatchers.IO) {
            userRuleDao.delete(rule)
            withContext(Dispatchers.Main) {
                Toast.makeText(this@UserRulesActivity, R.string.rule_deleted, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun toggleRule(rule: UserRuleEntity) {
        lifecycleScope.launch(Dispatchers.IO) {
            userRuleDao.setEnabled(rule.id, !rule.isEnabled)
        }
    }

    companion object {
        private const val CATEGORY_ALL = -1
    }
}
