package com.clearbrowser.ui.settings

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.clearbrowser.ClearBrowserApp
import com.clearbrowser.R
import com.clearbrowser.sync.RiskDataSyncWorker
import com.clearbrowser.ui.history.HistoryActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        supportFragmentManager
            .beginTransaction()
            .replace(R.id.settings_container, SettingsFragment())
            .commit()
    }

    class SettingsFragment : PreferenceFragmentCompat() {
        
        private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)
        }
        
        override fun onViewCreated(view: android.view.View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            setupAntiFraudPreferences()
            setupSyncPreferences()
            setupDataSourcesPreference()
            setupPrivacyPreferences()
            setupWhitelistPreference()
        }
        
        private fun setupAntiFraudPreferences() {
            val apiConfig = findPreference<Preference>("anti_fraud_api_config")
            val stats = findPreference<Preference>("anti_fraud_stats")
            
            apiConfig?.setOnPreferenceClickListener {
                showApiConfigDialog()
                true
            }
            
            stats?.setOnPreferenceClickListener {
                showAntiFraudStats()
                true
            }
        }
        
        private fun showApiConfigDialog() {
            val prefs = requireContext().getSharedPreferences("api_keys", android.content.Context.MODE_PRIVATE)
            val dialogView = layoutInflater.inflate(R.layout.dialog_api_config, null)
            
            val threatBookKey = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etThreatBookKey)
            val key360 = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.et360Key)
            val googleKey = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etGoogleKey)
            
            threatBookKey?.setText(prefs.getString("threatbook_key", ""))
            key360?.setText(prefs.getString("key360_key", ""))
            googleKey?.setText(prefs.getString("google_key", ""))
            
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("API 配置")
                .setMessage("配置第三方威胁情报 API 密钥（可选）")
                .setView(dialogView)
                .setPositiveButton("保存") { _, _ ->
                    prefs.edit().apply {
                        putString("threatbook_key", threatBookKey?.text?.toString() ?: "")
                        putString("key360_key", key360?.text?.toString() ?: "")
                        putString("google_key", googleKey?.text?.toString() ?: "")
                        apply()
                    }
                    Toast.makeText(requireContext(), "API 配置已保存", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton("清除") { _, _ ->
                    prefs.edit().clear().apply()
                    Toast.makeText(requireContext(), "API 配置已清除", Toast.LENGTH_SHORT).show()
                }
                .show()
        }
        
        private fun showAntiFraudStats() {
            lifecycleScope.launch {
                val app = requireActivity().application as ClearBrowserApp
                
                val blockedAds = withContext(Dispatchers.IO) {
                    app.database.filterRuleDao().getEnabledCount()
                }
                
                val maliciousDomains = withContext(Dispatchers.IO) {
                    app.database.maliciousDomainDao().getCount()
                }
                
                val message = buildString {
                    append("🛡️ 反诈防护统计\n\n")
                    append("广告拦截规则: $blockedAds 条\n")
                    append("恶意域名库: $maliciousDomains 条\n\n")
                    append("功能状态:\n")
                    append("✓ 钓鱼网站检测\n")
                    append("✓ 诈骗链接检测\n")
                    append("✓ 风险网站预警\n")
                    append("✓ 本地规则检测\n")
                }
                
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("防护统计")
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
        }
        
        private fun setupWhitelistPreference() {
            findPreference<Preference>("whitelist")?.setOnPreferenceClickListener {
                startActivity(android.content.Intent(requireContext(), com.clearbrowser.ui.whitelist.WhitelistActivity::class.java))
                true
            }
        }
        
        private fun setupSyncPreferences() {
            val autoSync = findPreference<SwitchPreferenceCompat>("auto_sync_risk_data")
            val syncInterval = findPreference<ListPreference>("sync_interval")
            val syncNow = findPreference<Preference>("sync_now")
            val syncStatus = findPreference<Preference>("sync_status")
            
            autoSync?.setOnPreferenceChangeListener { _, newValue ->
                val enabled = newValue as Boolean
                if (enabled) {
                    val interval = syncInterval?.value?.toLongOrNull() ?: 24L
                    RiskDataSyncWorker.schedulePeriodic(requireContext(), interval)
                } else {
                    RiskDataSyncWorker.cancelSync(requireContext())
                }
                true
            }
            
            syncInterval?.setOnPreferenceChangeListener { _, newValue ->
                val interval = (newValue as String).toLongOrNull() ?: 24L
                RiskDataSyncWorker.schedulePeriodic(requireContext(), interval)
                true
            }
            
            syncNow?.setOnPreferenceClickListener {
                performSync()
                true
            }
            
            updateSyncStatus(syncStatus)
            
            WorkManager.getInstance(requireContext())
                .getWorkInfosByTagLiveData(RiskDataSyncWorker.WORK_TAG)
                .observe(viewLifecycleOwner) { workInfos ->
                    workInfos.firstOrNull()?.let { workInfo ->
                        when (workInfo.state) {
                            WorkInfo.State.RUNNING -> {
                                syncStatus?.summary = getString(R.string.sync_in_progress)
                            }
                            WorkInfo.State.SUCCEEDED -> {
                                val count = workInfo.outputData.getInt("total_records", 0)
                                syncStatus?.summary = "${getString(R.string.sync_completed)} - ${getString(R.string.records_updated, count)}"
                                updateSyncStatus(syncStatus)
                            }
                            WorkInfo.State.FAILED -> {
                                syncStatus?.summary = getString(R.string.sync_failed)
                            }
                            else -> {}
                        }
                    }
                }
        }
        
        private fun performSync() {
            lifecycleScope.launch {
                try {
                    val workId = RiskDataSyncWorker.syncNow(requireContext())
                    Toast.makeText(requireContext(), R.string.sync_in_progress, Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(requireContext(), "${getString(R.string.sync_failed)}: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
        
        private fun updateSyncStatus(syncStatus: Preference?) {
            lifecycleScope.launch {
                val sources = withContext(Dispatchers.IO) {
                    (requireActivity().application as ClearBrowserApp)
                        .database.riskDataSourceDao()
                        .getEnabledSources()
                }
                
                val lastSync = sources
                    .filter { it.lastSyncAt != null }
                    .maxOfOrNull { it.lastSyncAt!! }
                
                val totalRecords = withContext(Dispatchers.IO) {
                    (requireActivity().application as ClearBrowserApp)
                        .database.maliciousDomainDao()
                        .getCount()
                }
                
                syncStatus?.summary = if (lastSync != null) {
                    "${getString(R.string.last_sync, dateFormat.format(Date(lastSync)))}\n已加载 $totalRecords 条风险记录"
                } else {
                    "${getString(R.string.sync_never)}\n已加载 $totalRecords 条风险记录"
                }
            }
        }
        
        private fun setupDataSourcesPreference() {
            val dataSources = findPreference<Preference>("data_sources")
            
            dataSources?.setOnPreferenceClickListener {
                lifecycleScope.launch {
                    val sources = withContext(Dispatchers.IO) {
                        (requireActivity().application as ClearBrowserApp)
                            .database.riskDataSourceDao()
                            .getEnabledSources()
                    }
                    
                    val enabledCount = sources.count { it.isEnabled }
                    val message = buildString {
                        append("已启用 $enabledCount 个数据源\n\n")
                        sources.forEach { source ->
                            val status = if (source.lastSyncSuccess) "✓" else "✗"
                            val lastSync = source.lastSyncAt?.let { 
                                dateFormat.format(Date(it)) 
                            } ?: "从未"
                            append("$status ${source.name}\n")
                            append("   最后同步: $lastSync\n")
                            append("   记录数: ${source.lastSyncCount}\n\n")
                        }
                    }
                    
                    android.app.AlertDialog.Builder(requireContext())
                        .setTitle(R.string.data_sources_title)
                        .setMessage(message)
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                }
                true
            }
        }
        
        private fun setupPrivacyPreferences() {
            val viewHistory = findPreference<Preference>("view_history")
            val clearBrowsingData = findPreference<Preference>("clear_browsing_data")
            
            viewHistory?.setOnPreferenceClickListener {
                startActivity(HistoryActivity.newIntent(requireContext()))
                true
            }
            
            clearBrowsingData?.setOnPreferenceClickListener {
                showClearDataDialog()
                true
            }
        }
        
        private fun showClearDataDialog() {
            val dialogView = layoutInflater.inflate(R.layout.dialog_clear_data, null)
            val checkHistory = dialogView.findViewById<com.google.android.material.checkbox.MaterialCheckBox>(R.id.checkHistory)
            val checkCache = dialogView.findViewById<com.google.android.material.checkbox.MaterialCheckBox>(R.id.checkCache)
            val checkCookies = dialogView.findViewById<com.google.android.material.checkbox.MaterialCheckBox>(R.id.checkCookies)
            val checkFormData = dialogView.findViewById<com.google.android.material.checkbox.MaterialCheckBox>(R.id.checkFormData)
            val checkWebViewHistory = dialogView.findViewById<com.google.android.material.checkbox.MaterialCheckBox>(R.id.checkWebViewHistory)
            val warningText = dialogView.findViewById<android.widget.TextView>(R.id.warningText)
            
            checkCookies.setOnCheckedChangeListener { _, isChecked ->
                warningText.visibility = if (isChecked) android.view.View.VISIBLE else android.view.View.GONE
            }
            
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.clear_browsing_data)
                .setView(dialogView)
                .setPositiveButton(R.string.clear) { _, _ ->
                    val clearHistory = checkHistory.isChecked
                    val clearCache = checkCache.isChecked
                    val clearCookies = checkCookies.isChecked
                    val clearForms = checkFormData.isChecked
                    val clearWebViewHistory = checkWebViewHistory.isChecked
                    
                    performClearData(clearHistory, clearCache, clearCookies, clearForms, clearWebViewHistory)
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        
        private fun performClearData(
            clearHistory: Boolean,
            clearCache: Boolean,
            clearCookies: Boolean,
            clearForms: Boolean,
            clearWebViewHistory: Boolean
        ) {
            lifecycleScope.launch {
                var clearedCount = 0
                
                withContext(Dispatchers.IO) {
                    val app = requireActivity().application as ClearBrowserApp
                    
                    if (clearHistory) {
                        app.database.historyDao().deleteAll()
                        clearedCount++
                    }
                    
                    if (clearCache || clearCookies || clearForms || clearWebViewHistory) {
                        withContext(Dispatchers.Main) {
                            if (clearCache) {
                                try {
                                    val cacheDir = requireContext().cacheDir
                                    if (cacheDir.exists()) {
                                        cacheDir.deleteRecursively()
                                    }
                                } catch (e: Exception) {
                                    // Ignore cache clear errors
                                }
                                clearedCount++
                            }
                            
                            if (clearCookies) {
                                android.webkit.CookieManager.getInstance().apply {
                                    removeAllCookies(null)
                                    flush()
                                }
                                clearedCount++
                            }
                            
                            if (clearForms) {
                                android.webkit.WebStorage.getInstance().deleteAllData()
                                clearedCount++
                            }
                        }
                    }
                }
                
                Toast.makeText(requireContext(), R.string.data_cleared, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
