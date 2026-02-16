package com.clearbrowser.security.userrule

import android.content.Context
import com.clearbrowser.ClearBrowserApp
import com.clearbrowser.R
import com.clearbrowser.data.database.entity.UserRuleEntity
import com.clearbrowser.security.adblocker.AdBlockerEngine
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import com.google.android.material.snackbar.Snackbar
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ElementSelectionBridge(
    private val context: Context,
    private val onSelectionStart: () -> Unit,
    private val onSelectionEnd: () -> Unit,
    private val onRuleAdded: (Int) -> Unit,
    private val validateRule: ((String) -> Boolean)? = null
) {
    private val gson = Gson()
    private val userRuleDao by lazy { ClearBrowserApp.instance.database.userRuleDao() }
    private val adBlockerEngine by lazy { AdBlockerEngine.getInstance(context) }

    @android.webkit.JavascriptInterface
    fun onElementSelected(ruleInfoJson: String) {
        DebugLog.d(LogTags.USER_RULE) { "Element selected: $ruleInfoJson" }
        
        try {
            val ruleInfo = gson.fromJson(ruleInfoJson, ElementRuleInfo::class.java)
            
            CoroutineScope(Dispatchers.Main).launch {
                showRulePreviewDialog(ruleInfo)
            }
        } catch (e: Exception) {
            DebugLog.e(LogTags.USER_RULE, "Failed to parse rule info", e)
        }
    }

    @android.webkit.JavascriptInterface
    fun onSelectionCancelled() {
        DebugLog.d(LogTags.USER_RULE) { "Selection cancelled" }
        CoroutineScope(Dispatchers.Main).launch {
            onSelectionEnd()
        }
    }

    @android.webkit.JavascriptInterface
    fun onHiddenLinksFound(hiddenLinksJson: String) {
        DebugLog.d(LogTags.USER_RULE) { "Hidden links found: $hiddenLinksJson" }
        
        try {
            val hiddenLinks = gson.fromJson(hiddenLinksJson, Array<HiddenLinkInfo>::class.java)
            
            DebugLog.d(LogTags.USER_RULE) { "Processing ${hiddenLinks.size} hidden links" }
            
            CoroutineScope(Dispatchers.IO).launch {
                hiddenLinks.forEach { link ->
                    val domain = try {
                        java.net.URI(link.href).host ?: ""
                    } catch (e: Exception) {
                        ""
                    }
                    
                    if (domain.isNotEmpty()) {
                        val rule = UserRuleEntity(
                            ruleText = "||$domain^",
                            ruleType = UserRuleEntity.TYPE_URL,
                            category = UserRuleEntity.CATEGORY_AD,
                            domain = domain
                        )
                        userRuleDao.insert(rule)
                        DebugLog.d(LogTags.USER_RULE) { "Added rule for hidden link domain: $domain" }
                    }
                }
                
                withContext(Dispatchers.Main) {
                    onRuleAdded(hiddenLinks.size)
                }
            }
        } catch (e: Exception) {
            DebugLog.e(LogTags.USER_RULE, "Failed to parse hidden links", e)
        }
    }

    private suspend fun showRulePreviewDialog(ruleInfo: ElementRuleInfo) {
        DebugLog.d(LogTags.USER_RULE) { "Showing rule preview dialog for element: ${ruleInfo.tagName}" }
        onSelectionEnd()
        
        val dialog = RulePreviewDialog(context, ruleInfo, { selectedRules ->
            saveRules(selectedRules)
        }, validateRule)
        dialog.show()
    }

    private fun saveRules(rules: List<SuggestedRule>) {
        DebugLog.d(LogTags.USER_RULE) { "Saving ${rules.size} rules" }
        
        CoroutineScope(Dispatchers.IO).launch {
            var savedCount = 0
            
            rules.forEach { suggestedRule ->
                val ruleType = when (suggestedRule.type) {
                    "css" -> UserRuleEntity.TYPE_CSS
                    "url" -> UserRuleEntity.TYPE_URL
                    "script" -> UserRuleEntity.TYPE_SCRIPT
                    else -> UserRuleEntity.TYPE_URL
                }
                
                val category = when {
                    suggestedRule.rule.contains("ad") || suggestedRule.rule.contains("banner") -> 
                        UserRuleEntity.CATEGORY_AD
                    suggestedRule.rule.contains("popup") -> 
                        UserRuleEntity.CATEGORY_POPUP
                    suggestedRule.rule.contains("tracker") -> 
                        UserRuleEntity.CATEGORY_TRACKER
                    else -> 
                        UserRuleEntity.CATEGORY_AD
                }
                
                val domain = extractDomain(suggestedRule.rule)
                
                val rule = UserRuleEntity(
                    ruleText = suggestedRule.rule,
                    ruleType = ruleType,
                    category = category,
                    domain = domain
                )
                
                userRuleDao.insert(rule)
                
                adBlockerEngine.addUserRule(
                    suggestedRule.rule,
                    ruleType,
                    category,
                    domain
                )
                
                savedCount++
                DebugLog.v(LogTags.USER_RULE) { "Saved rule: ${suggestedRule.rule}" }
            }
            
            DebugLog.d(LogTags.USER_RULE) { "Saved $savedCount rules" }
            
            withContext(Dispatchers.Main) {
                onRuleAdded(savedCount)
            }
        }
    }

    private fun extractDomain(rule: String): String? {
        return when {
            rule.startsWith("||") && rule.contains("^") -> {
                rule.substring(2).substringBefore("^")
            }
            rule.contains("://") -> {
                try {
                    java.net.URI(rule).host
                } catch (e: Exception) {
                    null
                }
            }
            else -> null
        }
    }

    data class ElementRuleInfo(
        @SerializedName("tagName") val tagName: String,
        @SerializedName("id") val id: String?,
        @SerializedName("className") val className: String?,
        @SerializedName("width") val width: Int,
        @SerializedName("height") val height: Int,
        @SerializedName("innerText") val innerText: String?,
        @SerializedName("suggestedRules") val suggestedRules: List<SuggestedRule>,
        @SerializedName("pageUrl") val pageUrl: String,
        @SerializedName("domain") val domain: String
    )

    data class SuggestedRule(
        @SerializedName("type") val type: String,
        @SerializedName("rule") val rule: String,
        @SerializedName("description") val description: String
    )

    data class HiddenLinkInfo(
        @SerializedName("href") val href: String,
        @SerializedName("text") val text: String?,
        @SerializedName("hiddenBy") val hiddenBy: String,
        @SerializedName("element") val element: String?
    )
}
