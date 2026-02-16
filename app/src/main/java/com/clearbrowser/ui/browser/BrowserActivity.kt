package com.clearbrowser.ui.browser

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import com.clearbrowser.ClearBrowserApp
import com.clearbrowser.R
import com.clearbrowser.databinding.ActivityBrowserBinding
import com.clearbrowser.security.hiddenlink.HiddenLinkScanner
import com.clearbrowser.security.userrule.ElementSelectionBridge
import com.clearbrowser.security.userrule.TriggeredRuleHandler
import com.clearbrowser.ui.rules.UserRulesActivity
import com.clearbrowser.ui.settings.SettingsActivity
import com.clearbrowser.util.SecurityStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BrowserActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBrowserBinding
    private lateinit var triggeredRuleHandler: TriggeredRuleHandler
    private lateinit var bookmarksPrefs: SharedPreferences
    private lateinit var settingsPrefs: SharedPreferences
    private lateinit var tabManager: TabManager
    
    private var elementSelectionBridge: ElementSelectionBridge? = null
    private var isSelectionMode = false
    private var isCurrentPageBookmarked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBrowserBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        bookmarksPrefs = getSharedPreferences("bookmarks", MODE_PRIVATE)
        settingsPrefs = getSharedPreferences("browser_settings", MODE_PRIVATE)
        tabManager = TabManager.getInstance(this)
        
        setupTabManager()
        setupWebView()
        setupToolbar()
        setupBackPressedHandler()
        handleIntent(intent)
    }
    
    private fun setupTabManager() {
        tabManager.onTabAdded = { tab ->
            updateTabCount()
        }
        tabManager.onTabRemoved = { _ ->
            updateTabCount()
        }
        tabManager.onTabActivated = { tab ->
            binding.webView.loadUrl(tab.url)
        }
        tabManager.onTabUpdated = { tab ->
            updateTabCount()
        }
        
        if (!tabManager.hasTabs()) {
            tabManager.createTab(getHomePage())
        }
        updateTabCount()
    }
    
    private fun updateTabCount() {
        binding.tvTabCount.text = tabManager.getTabCount().toString()
    }

    private fun setupWebView() {
        val app = application as ClearBrowserApp
        
        binding.webView.setSecurityModules(
            adBlocker = app.adBlockerEngine,
            maliciousDetector = app.maliciousLinkDetector,
            tracker = app.trackingBlocker,
            hiddenScanner = HiddenLinkScanner
        )
        
        elementSelectionBridge = ElementSelectionBridge(
            context = this,
            onSelectionStart = { enterSelectionMode() },
            onSelectionEnd = { exitSelectionMode() },
            onRuleAdded = { count -> onRuleAdded(count) },
            validateRule = { rule -> validateRuleOnPage(rule) }
        )
        binding.webView.setElementSelectionBridge(elementSelectionBridge!!)
        
        triggeredRuleHandler = TriggeredRuleHandler(this, binding.root)
        
        binding.webView.onPageStarted = { url ->
            binding.progressBar.progress = 0
            binding.progressBar.visibility = View.VISIBLE
            updateUrlBar(url)
            updateBookmarkStatus(url)
        }
        
        binding.webView.onPageFinished = { url ->
            binding.progressBar.visibility = View.GONE
            updateUrlBar(url)
            updateBookmarkStatus(url)
            injectScannerScripts()
            
            val activeTab = tabManager.getActiveTab()
            if (activeTab != null) {
                tabManager.updateTab(
                    activeTab.id,
                    url = url,
                    title = binding.webView.getCurrentTitle() ?: "网页"
                )
                
                captureTabPreview(activeTab.id)
            }
            
            saveToHistory(url, binding.webView.getCurrentTitle())
        }
        
        binding.webView.onProgressChanged = { progress ->
            binding.progressBar.progress = progress
        }
        
        binding.webView.onSecurityStatusChanged = { status ->
            updateSecurityStatus(status)
        }
        
        binding.webView.onTitleChanged = { title ->
            val activeTab = tabManager.getActiveTab()
            if (activeTab != null) {
                tabManager.updateTab(activeTab.id, title = title)
            }
        }
        
        binding.webView.onBlockedAd = { url ->
            triggeredRuleHandler.handleBlockedAd(url)
        }
        
        binding.webView.onBlockedTracker = { url ->
            triggeredRuleHandler.handleBlockedTracker(url)
        }
        
        binding.webView.onBlockedThreat = { url ->
            triggeredRuleHandler.handleBlockedMalicious(url)
        }
        
        binding.webView.onHiddenLinksFound = { count ->
            runOnUiThread {
                Toast.makeText(
                    this,
                    "已移除 $count 个隐藏链接",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun injectScannerScripts() {
        binding.webView.evaluateJavascript(HiddenLinkScanner.getCombinedScript(), null)
    }

    private fun setupToolbar() {
        binding.btnBack.setOnClickListener {
            binding.webView.goBack()
        }
        
        binding.btnForward.setOnClickListener {
            binding.webView.goForward()
        }
        
        binding.btnHome.setOnClickListener {
            binding.webView.loadUrl(getHomePage())
        }
        
        binding.btnRefresh.setOnClickListener {
            binding.webView.reload()
        }
        
        binding.etUrl.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                val url = binding.etUrl.text.toString()
                if (url.isNotEmpty()) {
                    binding.webView.loadUrl(url)
                    binding.etUrl.clearFocus()
                    hideKeyboard()
                }
                true
            } else {
                false
            }
        }
        
        binding.etUrl.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                binding.etUrl.selectAll()
                binding.btnClearUrl.visibility = View.VISIBLE
            } else {
                binding.btnClearUrl.visibility = View.GONE
            }
        }
        
        binding.etUrl.setOnClickListener {
            binding.etUrl.selectAll()
        }
        
        binding.btnClearUrl.setOnClickListener {
            binding.etUrl.text?.clear()
        }
        
        binding.btnBookmark.setOnClickListener {
            toggleCurrentPageBookmark()
        }
        
        binding.btnTabs.setOnClickListener {
            showTabsManager()
        }
        
        binding.btnBookmarks.setOnClickListener {
            showBookmarksList()
        }
        
        binding.btnMenu.setOnClickListener {
            showMainMenu()
        }
        
        binding.btnCancelSelection.setOnClickListener {
            exitSelectionMode()
        }
        
        binding.fabSelectElement.setOnClickListener {
            toggleSelectionMode()
        }
    }
    
    private fun getHomePage(): String {
        return settingsPrefs.getString("home_page", "https://www.bing.com") ?: "https://www.bing.com"
    }
    
    private fun getSearchPage(): String {
        return settingsPrefs.getString("search_page", "https://www.bing.com") ?: "https://www.bing.com"
    }
    
    private fun updateBookmarkStatus(url: String?) {
        if (url == null || url == "about:blank") {
            isCurrentPageBookmarked = false
            binding.btnBookmark.setImageResource(R.drawable.ic_star_outline)
            return
        }
        
        isCurrentPageBookmarked = bookmarksPrefs.all.values.contains(url)
        binding.btnBookmark.setImageResource(
            if (isCurrentPageBookmarked) R.drawable.ic_star else R.drawable.ic_star_outline
        )
    }
    
    private fun saveToHistory(url: String?, title: String?) {
        if (url.isNullOrEmpty() || url == "about:blank") return
        
        lifecycleScope.launch {
            try {
                val app = application as ClearBrowserApp
                app.database.historyDao().insert(
                    com.clearbrowser.data.database.entity.HistoryEntity(
                        url = url,
                        title = title?.takeIf { it.isNotEmpty() }
                    )
                )
            } catch (e: Exception) {
                // Ignore history save errors
            }
        }
    }
    
    private fun toggleCurrentPageBookmark() {
        val currentUrl = binding.webView.getCurrentUrl()
        val currentTitle = binding.webView.getCurrentTitle()
        
        if (currentUrl.isNullOrEmpty() || currentUrl == "about:blank") {
            Toast.makeText(this, "当前没有可收藏的页面", Toast.LENGTH_SHORT).show()
            return
        }
        
        if (isCurrentPageBookmarked) {
            val bookmarkKey = bookmarksPrefs.all.entries.find { it.value == currentUrl }?.key
            if (bookmarkKey != null) {
                bookmarksPrefs.edit { remove(bookmarkKey) }
                isCurrentPageBookmarked = false
                binding.btnBookmark.setImageResource(R.drawable.ic_star_outline)
                Toast.makeText(this, "已取消收藏", Toast.LENGTH_SHORT).show()
            }
        } else {
            val title = currentTitle ?: "未命名"
            bookmarksPrefs.edit { putString(title, currentUrl) }
            isCurrentPageBookmarked = true
            binding.btnBookmark.setImageResource(R.drawable.ic_star)
            Toast.makeText(this, "已添加到收藏夹", Toast.LENGTH_SHORT).show()
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        imm.hideSoftInputFromWindow(binding.etUrl.windowToken, 0)
    }
    
    private fun showTabsManager() {
        val dialog = TabManagerDialog.newInstance(
            onTabSelected = { tab ->
                tabManager.activateTab(tab.id)
                binding.webView.loadUrl(tab.url)
            },
            onNewTabRequested = {
                val newTab = tabManager.createTab(getHomePage())
                binding.webView.loadUrl(newTab.url)
            }
        )
        dialog.show(supportFragmentManager, "TabManagerDialog")
    }
    
    private fun showBookmarksList() {
        val bookmarks = bookmarksPrefs.all.map { (key, value) ->
            BookmarkItem(key, value.toString())
        }.toMutableList()
        
        val dialogView = layoutInflater.inflate(R.layout.dialog_bookmarks, null)
        val dialog = android.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .create()
        
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        
        val recyclerView = dialogView.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recycler_bookmarks)
        val emptyView = dialogView.findViewById<View>(R.id.empty_view)
        val tvCount = dialogView.findViewById<TextView>(R.id.tv_count)!!
        val btnClose = dialogView.findViewById<View>(R.id.btn_close)
        val btnClearAll = dialogView.findViewById<View>(R.id.btn_clear_all)
        
        val adapter = BookmarksAdapter(
            onItemClick = { item ->
                val newTab = tabManager.createTab(item.url)
                binding.webView.loadUrl(newTab.url)
                dialog.dismiss()
            },
            onDeleteClick = { item, position ->
                bookmarksPrefs.edit().remove(item.title).apply()
                (recyclerView.adapter as BookmarksAdapter).removeItem(position)
                bookmarks.removeAt(position)
                tvCount.text = "${bookmarks.size} 项"
                if (bookmarks.isEmpty()) {
                    emptyView.visibility = View.VISIBLE
                    recyclerView.visibility = View.GONE
                }
                Toast.makeText(this, "已删除", Toast.LENGTH_SHORT).show()
            }
        )
        
        recyclerView.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this)
        recyclerView.adapter = adapter
        
        if (bookmarks.isEmpty()) {
            emptyView.visibility = View.VISIBLE
            recyclerView.visibility = View.GONE
            tvCount.text = "0 项"
        } else {
            emptyView.visibility = View.GONE
            recyclerView.visibility = View.VISIBLE
            tvCount.text = "${bookmarks.size} 项"
            adapter.submitList(bookmarks)
        }
        
        btnClose.setOnClickListener { dialog.dismiss() }
        
        btnClearAll.setOnClickListener {
            if (bookmarks.isEmpty()) {
                Toast.makeText(this, "收藏夹已为空", Toast.LENGTH_SHORT).show()
            } else {
                android.app.AlertDialog.Builder(this)
                    .setTitle("清空收藏夹")
                    .setMessage("确定要清空所有 ${bookmarks.size} 个收藏吗？")
                    .setPositiveButton("清空") { _, _ ->
                        bookmarksPrefs.edit().clear().apply()
                        adapter.submitList(emptyList())
                        bookmarks.clear()
                        emptyView.visibility = View.VISIBLE
                        recyclerView.visibility = View.GONE
                        tvCount.text = "0 项"
                        Toast.makeText(this, "收藏夹已清空", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("取消", null)
                    .show()
            }
        }
        
        dialog.show()
    }
    
    private fun showDeleteBookmarkDialog(bookmarks: List<Pair<String, String>>) {
        val items = bookmarks.map { it.first }.toTypedArray()
        val selectedItems = mutableSetOf<Int>()
        
        android.app.AlertDialog.Builder(this)
            .setTitle("删除收藏")
            .setMultiChoiceItems(items, null) { _, which, isChecked ->
                if (isChecked) {
                    selectedItems.add(which)
                } else {
                    selectedItems.remove(which)
                }
            }
            .setPositiveButton("删除") { _, _ ->
                selectedItems.forEach { index ->
                    val bookmark = bookmarks[index]
                    bookmarksPrefs.edit().remove(bookmark.first).apply()
                }
                if (selectedItems.isNotEmpty()) {
                    Toast.makeText(this, "已删除 ${selectedItems.size} 个收藏", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun setupBackPressedHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isSelectionMode) {
                    exitSelectionMode()
                    return
                }
                
                if (binding.webView.canGoBack()) {
                    binding.webView.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> {
                intent.dataString?.let { url ->
                    val tab = tabManager.createTab(url)
                    binding.webView.loadUrl(tab.url)
                }
            }
            Intent.ACTION_SEND -> {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { url ->
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        val tab = tabManager.createTab(url)
                        binding.webView.loadUrl(tab.url)
                    }
                }
            }
            else -> {
                val activeTab = tabManager.getActiveTab()
                if (activeTab != null) {
                    binding.webView.loadUrl(activeTab.url)
                } else {
                    val tab = tabManager.createTab(getHomePage())
                    binding.webView.loadUrl(tab.url)
                }
            }
        }
    }

    private fun updateUrlBar(url: String) {
        if (!binding.etUrl.hasFocus()) {
            binding.etUrl.setText(url)
        }
        updateNavigationButtons()
    }

    private fun updateNavigationButtons() {
        binding.btnBack.isEnabled = binding.webView.canGoBack()
        binding.btnForward.isEnabled = binding.webView.canGoForward()
        binding.btnBack.alpha = if (binding.webView.canGoBack()) 1f else 0.3f
        binding.btnForward.alpha = if (binding.webView.canGoForward()) 1f else 0.3f
    }

    private fun updateSecurityStatus(status: SecurityStatus) {
        val (icon, color) = when (status) {
            SecurityStatus.SAFE -> R.drawable.ic_lock to R.color.status_safe
            SecurityStatus.WARNING -> R.drawable.ic_warning to R.color.status_warning
            SecurityStatus.DANGER -> R.drawable.ic_danger to R.color.status_danger
            SecurityStatus.LOADING -> R.drawable.ic_lock to R.color.text_hint
            SecurityStatus.UNKNOWN -> R.drawable.ic_warning to R.color.text_hint
        }
        
        binding.ivSecurityStatus.setImageResource(icon)
        binding.ivSecurityStatus.setColorFilter(getColor(color))
    }

    private fun showMainMenu() {
        val popup = android.widget.PopupMenu(this, binding.btnMenu)
        popup.menuInflater.inflate(R.menu.main_menu, popup.menu)
        
        val readingModeItem = popup.menu.findItem(R.id.action_reading_mode)
        readingModeItem?.title = if (readingModeEnabled) "退出阅读模式" else "阅读模式"
        
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_reading_mode -> {
                    toggleReadingMode()
                    true
                }
                R.id.action_select_element -> {
                    toggleSelectionMode()
                    true
                }
                R.id.action_user_rules -> {
                    startActivity(Intent(this, UserRulesActivity::class.java))
                    true
                }
                R.id.action_history -> {
                    startActivity(com.clearbrowser.ui.history.HistoryActivity.newIntent(this))
                    true
                }
                R.id.action_set_homepage -> {
                    setAsHomepage()
                    true
                }
                R.id.action_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    true
                }
                R.id.action_refresh -> {
                    binding.webView.reload()
                    true
                }
                R.id.action_share -> {
                    shareCurrentPage()
                    true
                }
                else -> false
            }
        }
        
        popup.show()
    }
    
    private var readingModeEnabled = false
    
    private fun toggleReadingMode() {
        readingModeEnabled = !readingModeEnabled
        binding.webView.setReadingMode(readingModeEnabled)
        
        if (readingModeEnabled) {
            Toast.makeText(this, "阅读模式已开启\n左半边：后退\n右半边：下一页", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "阅读模式已关闭", Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun setAsHomepage() {
        val currentUrl = binding.webView.getCurrentUrl()
        if (currentUrl.isNullOrEmpty()) {
            Toast.makeText(this, "当前页面无效", Toast.LENGTH_SHORT).show()
            return
        }
        
        settingsPrefs.edit().putString("home_page", currentUrl).apply()
        Toast.makeText(this, "已设为主页: $currentUrl", Toast.LENGTH_SHORT).show()
    }
    
    private fun debugCurrentPage() {
        binding.webView.debugPageContent { result ->
            lifecycleScope.launch(Dispatchers.Main) {
                val dialog = android.app.AlertDialog.Builder(this@BrowserActivity)
                    .setTitle("页面调试信息")
                    .setMessage(result.take(4000))
                    .setPositiveButton("复制到剪贴板") { _, _ ->
                        val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        val clip = android.content.ClipData.newPlainText("页面调试信息", result)
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(this@BrowserActivity, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("关闭", null)
                    .create()
                dialog.show()
                
                val textView = dialog.findViewById<TextView>(android.R.id.message)
                textView?.textSize = 10f
            }
        }
    }
    
    private fun testDetectionFramework() {
        lifecycleScope.launch(Dispatchers.IO) {
            val testUrls = listOf(
                "https://doubleclick.net/ads/tracking.js",
                "https://malware-site.xyz/download/crack.exe",
                "https://paypa1-secure.com/login",
                "https://ads.google.com/pagead/show_ads.js",
                "https://track.analytics.com/pixel.gif",
                "https://normal-site.com/page.html",
                "https://192.168.1.1/admin",
                "https://abc123def456.suspicious.xyz:8007/redirect",
                "https://m.biquge120.net/214/214449/105586788.html"
            )
            
            val results = StringBuilder()
            results.appendLine("=== 威胁检测框架测试 ===\n")
            
            val stats = com.clearbrowser.security.detection.ThreatDetectionEngine.getRuleFeatureStats()
            results.appendLine("特征统计:")
            results.appendLine("  总特征数: ${stats?.totalFeatures ?: 0}")
            results.appendLine("  域名特征: ${stats?.domainFeatures ?: 0}")
            results.appendLine("  关键词特征: ${stats?.keywordFeatures ?: 0}")
            results.appendLine("  TLD特征: ${stats?.tldFeatures ?: 0}")
            results.appendLine("  模式数: ${stats?.patterns ?: 0}")
            results.appendLine("\n=== URL检测测试 ===\n")
            
            testUrls.forEach { url ->
                val context = com.clearbrowser.security.detection.ThreatDetectionEngine.DetectionContext(
                    url = url,
                    pageUrl = "https://example.com",
                    isMainFrame = false,
                    resourceType = com.clearbrowser.security.detection.ThreatDetectionEngine.ResourceType.OTHER
                )
                
                val result = com.clearbrowser.security.detection.ThreatDetectionEngine.analyzeUrl(context)
                
                results.appendLine("URL: ${url.take(50)}...")
                results.appendLine("  风险分值: ${result.riskScore}")
                results.appendLine("  威胁类型: ${result.threatType}")
                results.appendLine("  置信度: ${"%.2f".format(result.confidence)}")
                results.appendLine("  动作: ${result.action}")
                results.appendLine("  原因: ${result.reasons.take(3).joinToString(", ")}")
                results.appendLine()
            }
            
            withContext(Dispatchers.Main) {
                android.app.AlertDialog.Builder(this@BrowserActivity)
                    .setTitle("检测框架测试结果")
                    .setMessage(results.toString())
                    .setPositiveButton("复制") { _, _ ->
                        val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        val clip = android.content.ClipData.newPlainText("检测结果", results.toString())
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(this@BrowserActivity, "已复制", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("关闭", null)
                    .show()
            }
        }
    }
 
    private fun toggleSelectionMode() {
        if (isSelectionMode) {
            exitSelectionMode()
        } else {
            enterSelectionMode()
        }
    }

    private fun enterSelectionMode() {
        isSelectionMode = true
        binding.selectionModeOverlay.visibility = View.VISIBLE
        binding.fabSelectElement.visibility = View.VISIBLE
        binding.webView.enterSelectionMode()
    }

    private fun exitSelectionMode() {
        isSelectionMode = false
        binding.selectionModeOverlay.visibility = View.GONE
        binding.fabSelectElement.visibility = View.GONE
        binding.webView.exitSelectionMode()
    }

    private fun onRuleAdded(count: Int) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                (application as ClearBrowserApp).adBlockerEngine.loadRules()
            }
            
            val currentDomain = try {
                java.net.URI(binding.webView.getCurrentUrl() ?: "").host ?: ""
            } catch (e: Exception) {
                ""
            }
            
            if (currentDomain.isNotEmpty()) {
                val cosmeticFilters = (application as ClearBrowserApp)
                    .adBlockerEngine.getCosmeticFilters(currentDomain)
                
                if (cosmeticFilters.isNotEmpty()) {
                    val filtersJson = cosmeticFilters.joinToString("\",\"")
                    val script = """
                        (function() {
                            var selectors = ["$filtersJson"];
                            selectors.forEach(function(selector) {
                                try {
                                    var elements = document.querySelectorAll(selector);
                                    elements.forEach(function(el) {
                                        el.style.setProperty('display', 'none', 'important');
                                        el.style.setProperty('visibility', 'hidden', 'important');
                                        el.setAttribute('data-user-rule-hidden', 'true');
                                    });
                                } catch(e) {}
                            });
                            console.log('[UserRule] Applied ' + selectors.length + ' cosmetic filters');
                        })();
                    """.trimIndent()
                    
                    binding.webView.evaluateJavascript(script, null)
                }
            }
            
            Toast.makeText(
                this@BrowserActivity,
                getString(R.string.rule_added) + ": $count 条",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    
    private fun validateRuleOnPage(rule: String): Boolean {
        return when {
            rule.startsWith("##") -> {
                val selector = rule.substring(2)
                if (selector.isEmpty() || selector.length > 500) {
                    return false
                }
                
                val dangerousPatterns = listOf("script", "eval", "function", "javascript:")
                val lowerSelector = selector.lowercase()
                if (dangerousPatterns.any { lowerSelector.contains(it) }) {
                    return false
                }
                
                true
            }
            rule.startsWith("||") -> {
                val domain = rule.substring(2).trimEnd('^')
                domain.isNotEmpty() && domain.contains(".")
            }
            else -> true
        }
    }
    
    private fun captureTabPreview(tabId: String) {
        binding.webView.postDelayed({
            try {
                val preview = binding.webView.capturePreview()
                if (preview != null) {
                    tabManager.updateTab(tabId, preview = preview)
                }
            } catch (e: Exception) {
            }
        }, 500)
    }

    private fun shareCurrentPage() {
        val url = binding.webView.getCurrentUrl() ?: return
        val title = binding.webView.getCurrentTitle() ?: url
        
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
            putExtra(Intent.EXTRA_SUBJECT, title)
        }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.share)))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (isSelectionMode) {
                exitSelectionMode()
                return true
            }
            if (binding.webView.canGoBack()) {
                binding.webView.goBack()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        binding.webView.cleanup()
        super.onDestroy()
    }
}
