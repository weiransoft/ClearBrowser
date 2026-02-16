package com.clearbrowser.security.userrule

import android.content.Context
import android.view.View
import android.widget.Toast
import com.clearbrowser.ClearBrowserApp
import com.clearbrowser.R
import com.clearbrowser.data.database.entity.UserRuleEntity
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TriggeredRuleHandler(
    private val context: Context,
    private val rootView: View
) {
    private val userRuleDao by lazy { ClearBrowserApp.instance.database.userRuleDao() }

    fun handleBlockedPopup(url: String) {
        val domain = extractDomain(url) ?: return
        
        showQuickActionSnackbar(
            message = context.getString(R.string.blocked_popup) + ": $domain",
            actionText = context.getString(R.string.add_rule)
        ) {
            showAddRuleDialog(
                RuleSuggestion(
                    type = RuleType.POPUP,
                    suggestedUrlRule = "||$domain^",
                    description = context.getString(R.string.category_popup)
                )
            )
        }
    }

    fun handleBlockedRedirect(fromUrl: String, toUrl: String) {
        val domain = extractDomain(toUrl) ?: return
        
        showQuickActionSnackbar(
            message = context.getString(R.string.blocked_redirect) + ": $domain",
            actionText = context.getString(R.string.add_rule)
        ) {
            showAddRuleDialog(
                RuleSuggestion(
                    type = RuleType.REDIRECT,
                    suggestedUrlRule = "||$domain^",
                    description = context.getString(R.string.category_redirect)
                )
            )
        }
    }

    fun handleBlockedAd(adUrl: String) {
        val domain = extractDomain(adUrl) ?: return
        
        showQuickActionSnackbar(
            message = context.getString(R.string.blocked_ad) + ": $domain",
            actionText = context.getString(R.string.add_rule)
        ) {
            showAddRuleDialog(
                RuleSuggestion(
                    type = RuleType.AD,
                    suggestedUrlRule = "||$domain^",
                    description = context.getString(R.string.category_ad)
                )
            )
        }
    }

    fun handleBlockedTracker(trackerUrl: String) {
        val domain = extractDomain(trackerUrl) ?: return
        
        showQuickActionSnackbar(
            message = context.getString(R.string.blocked_tracker) + ": $domain",
            actionText = context.getString(R.string.add_rule)
        ) {
            showAddRuleDialog(
                RuleSuggestion(
                    type = RuleType.TRACKER,
                    suggestedUrlRule = "||$domain^",
                    description = context.getString(R.string.category_tracker)
                )
            )
        }
    }

    fun handleBlockedMalicious(url: String) {
        val domain = extractDomain(url) ?: return
        
        showQuickActionSnackbar(
            message = context.getString(R.string.blocked_malicious) + ": $domain",
            actionText = context.getString(R.string.add_rule)
        ) {
            addToBlacklist(url)
        }
    }

    private fun showQuickActionSnackbar(
        message: String,
        actionText: String,
        action: () -> Unit
    ) {
        Snackbar.make(rootView, message, Snackbar.LENGTH_LONG)
            .setAction(actionText) { action() }
            .setActionTextColor(context.getColor(R.color.primary))
            .show()
    }

    private fun showAddRuleDialog(suggestion: RuleSuggestion) {
        val dialog = QuickAddRuleDialog(context, suggestion) { rule ->
            saveRule(rule)
        }
        dialog.show()
    }

    private fun addToBlacklist(url: String) {
        CoroutineScope(Dispatchers.IO).launch {
            val domain = extractDomain(url) ?: return@launch
            
            val rule = UserRuleEntity(
                ruleText = "||$domain^",
                ruleType = UserRuleEntity.TYPE_URL,
                category = UserRuleEntity.CATEGORY_AD,
                domain = domain
            )
            
            userRuleDao.insert(rule)
            
            withContext(Dispatchers.Main) {
                Toast.makeText(context, R.string.rule_added, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun saveRule(rule: UserRuleEntity) {
        CoroutineScope(Dispatchers.IO).launch {
            userRuleDao.insert(rule)
            
            withContext(Dispatchers.Main) {
                Toast.makeText(context, R.string.rule_added, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun extractDomain(url: String): String? {
        return try {
            java.net.URI(url).host
        } catch (e: Exception) {
            url.substringBefore("/").substringBefore(":")
        }
    }

    data class RuleSuggestion(
        val type: RuleType,
        val suggestedUrlRule: String,
        val description: String
    )

    enum class RuleType {
        AD,
        POPUP,
        REDIRECT,
        TRACKER
    }
}
