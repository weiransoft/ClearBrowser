package com.clearbrowser.core.webview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Message
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.webkit.*
import android.widget.FrameLayout
import com.clearbrowser.R
import com.clearbrowser.security.adblocker.AdBlockerEngine
import com.clearbrowser.security.config.AdBlockerConfig
import com.clearbrowser.security.detection.BehaviorFeatureDetector
import com.clearbrowser.security.detection.DomFeatureDetector
import com.clearbrowser.security.detection.ThreatDetectionEngine
import com.clearbrowser.security.detection.UrlFeatureDetector
import com.clearbrowser.security.hiddenlink.HiddenLinkScanner
import com.clearbrowser.security.malicious.MaliciousLinkDetector
import com.clearbrowser.security.privacy.TrackingBlocker
import com.clearbrowser.security.userrule.ElementSelectionBridge
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import com.clearbrowser.util.SecurityStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URI
import java.util.concurrent.ConcurrentHashMap

class SecureWebView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val webView: WebView
    private var adBlockerEngine: AdBlockerEngine? = null
    private var maliciousLinkDetector: MaliciousLinkDetector? = null
    private var trackingBlocker: TrackingBlocker? = null
    private var hiddenLinkScanner: HiddenLinkScanner? = null
    private var elementSelectionBridge: ElementSelectionBridge? = null
    private val gestureDetector: GestureDetector
    
    private var securityInterceptor: SecurityInterceptor? = null
    private var javaScriptInjector: JavaScriptInjector? = null
    private var pageLoadOptimizer: PageLoadOptimizer? = null
    private var smartAdDetector: SmartAdDetector? = null
    
    private val urlFeatureDetector = UrlFeatureDetector()
    private val behaviorFeatureDetector by lazy { BehaviorFeatureDetector(context) }
    private val fraudContentDetector by lazy { com.clearbrowser.security.fraud.FraudContentDetector(context) }
    private val adBlockerConfig: AdBlockerConfig by lazy { AdBlockerConfig.getInstance(context) }

    private val scope = CoroutineScope(Dispatchers.Main)
    
    @Volatile private var isCurrentPageWhitelisted = false
    
    var onPageStarted: ((String) -> Unit)? = null
    var onPageFinished: ((String) -> Unit)? = null
    var onProgressChanged: ((Int) -> Unit)? = null
    var onSecurityStatusChanged: ((SecurityStatus) -> Unit)? = null
    var onTitleChanged: ((String) -> Unit)? = null
    var onBlockedAd: ((String) -> Unit)? = null
    var onBlockedTracker: ((String) -> Unit)? = null
    var onBlockedThreat: ((String) -> Unit)? = null
    var onHiddenLinksFound: ((Int) -> Unit)? = null
    var onSwipeLeft: (() -> Unit)? = null
    var onSwipeRight: (() -> Unit)? = null
    
    private var readingModeEnabled = false
    private var nextChapterUrl: String? = null
    private var prevChapterUrl: String? = null
    @Volatile private var currentPageUrl: String = ""

    init {
        DebugLog.d(LogTags.WEBVIEW) { "SecureWebView initializing" }
        webView = WebView(context.applicationContext)
        addView(webView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        configureSafeSettings()
        
        gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            private val SWIPE_THRESHOLD = 150
            private val SWIPE_VELOCITY_THRESHOLD = 200
            
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (!readingModeEnabled) return false
                
                val screenWidth = width
                val tapX = e.x
                
                if (tapX < screenWidth / 2) {
                    handleGoBack()
                    return true
                } else {
                    handleGoForward()
                    return true
                }
            }
            
            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (!readingModeEnabled) return false
                if (e1 == null) return false
                
                val diffX = e2.x - e1.x
                val diffY = e2.y - e1.y
                val screenWidth = width
                val startX = e1.x
                
                if (Math.abs(diffX) > Math.abs(diffY)) {
                    if (Math.abs(diffX) > SWIPE_THRESHOLD && Math.abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {
                        val isLeftHalf = startX < screenWidth / 2
                        
                        if (diffX < 0 && isLeftHalf) {
                            handleGoBack()
                            return true
                        } else if (diffX > 0 && !isLeftHalf) {
                            handleGoForward()
                            return true
                        }
                    }
                }
                return false
            }
        })
    }
    
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(ev)
        return super.onInterceptTouchEvent(ev)
    }
    
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(ev)
        return super.onTouchEvent(ev)
    }
    
    fun setReadingMode(enabled: Boolean) {
        readingModeEnabled = enabled
        if (enabled) {
            detectChapterLinks()
        }
    }
    
    private fun handleGoBack() {
        if (prevChapterUrl != null) {
            loadUrl(prevChapterUrl!!)
        } else if (webView.canGoBack()) {
            webView.goBack()
        }
    }
    
    private fun handleGoForward() {
        if (nextChapterUrl != null) {
            loadUrl(nextChapterUrl!!)
        } else if (webView.canGoForward()) {
            webView.goForward()
        }
    }
    
    private fun detectChapterLinks() {
        val script = """
            (function() {
                var nextPatterns = ['下一章', '下一页', 'next', 'next chapter', '>', '›', '»', '下页', '后一章'];
                var prevPatterns = ['上一章', '上一页', 'prev', 'previous', 'previous chapter', '<', '‹', '«', '上页', '前一章'];
                
                var links = document.querySelectorAll('a[href]');
                var nextLink = null;
                var prevLink = null;
                
                for (var i = 0; i < links.length; i++) {
                    var link = links[i];
                    var text = (link.innerText || link.textContent || '').trim().toLowerCase();
                    var href = link.href;
                    
                    if (!href || href === '#' || href === 'javascript:void(0)') continue;
                    
                    for (var j = 0; j < nextPatterns.length; j++) {
                        if (text.indexOf(nextPatterns[j].toLowerCase()) !== -1) {
                            if (!nextLink) {
                                nextLink = href;
                            }
                            break;
                        }
                    }
                    
                    for (var j = 0; j < prevPatterns.length; j++) {
                        if (text.indexOf(prevPatterns[j].toLowerCase()) !== -1) {
                            if (!prevLink) {
                                prevLink = href;
                            }
                            break;
                        }
                    }
                }
                
                var result = {
                    next: nextLink,
                    prev: prevLink
                };
                
                return JSON.stringify(result);
            })();
        """.trimIndent()
        
        webView.evaluateJavascript(script) { result ->
            try {
                val json = result.trim('"').replace("\\/", "/")
                val jsonObj = org.json.JSONObject(json)
                nextChapterUrl = if (jsonObj.has("next") && !jsonObj.isNull("next")) jsonObj.getString("next") else null
                prevChapterUrl = if (jsonObj.has("prev") && !jsonObj.isNull("prev")) jsonObj.getString("prev") else null
                
                DebugLog.d(LogTags.WEBVIEW) { 
                    "Reading mode: next=$nextChapterUrl, prev=$prevChapterUrl" 
                }
            } catch (e: Exception) {
                DebugLog.e(LogTags.WEBVIEW) { "Failed to parse chapter links: ${e.message}" }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureSafeSettings() {
        DebugLog.d(LogTags.WEBVIEW) { "Configuring safe WebView settings" }
        
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            blockNetworkImage = false
            loadsImagesAutomatically = true
            
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            
            useWideViewPort = true
            loadWithOverviewMode = true
            
            cacheMode = WebSettings.LOAD_DEFAULT
            
            userAgentString = userAgentString.replace("Mobile", "")
            
            mediaPlaybackRequiresUserGesture = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
        }
        
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        DebugLog.d(LogTags.WEBVIEW) { "WebView settings configured: JS enabled, file access disabled, mixed content blocked" }
    }

    fun setSecurityModules(
        adBlocker: AdBlockerEngine,
        maliciousDetector: MaliciousLinkDetector,
        tracker: TrackingBlocker,
        hiddenScanner: HiddenLinkScanner
    ) {
        DebugLog.d(LogTags.WEBVIEW) { "Setting security modules" }
        
        this.adBlockerEngine = adBlocker
        this.maliciousLinkDetector = maliciousDetector
        this.trackingBlocker = tracker
        this.hiddenLinkScanner = hiddenScanner
        
        this.securityInterceptor = SecurityInterceptor.getInstance(context)
        this.javaScriptInjector = JavaScriptInjector.getInstance(context)
        this.pageLoadOptimizer = PageLoadOptimizer.getInstance(context)
        this.smartAdDetector = SmartAdDetector.getInstance(context)
        
        scope.launch {
            behaviorFeatureDetector.initialize()
            fraudContentDetector.initialize()
        }
        
        setupWebViewClient()
        setupWebChromeClient()
        setupJsBridge()
        
        DebugLog.d(LogTags.WEBVIEW) { "Security modules configured successfully" }
    }

    fun setElementSelectionBridge(bridge: ElementSelectionBridge) {
        DebugLog.d(LogTags.WEBVIEW) { "Setting element selection bridge" }
        this.elementSelectionBridge = bridge
        webView.addJavascriptInterface(bridge, "SecureBrowser")
    }

    private fun setupWebViewClient() {
        DebugLog.d(LogTags.WEBVIEW) { "Setting up WebViewClient" }
        
        webView.webViewClient = object : WebViewClient() {
            private var blockedAdsCount = 0
            private var blockedTrackersCount = 0
            private var blockedThreatsCount = 0
            
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest
            ): WebResourceResponse? {
                val url = request.url.toString()
                val isMainFrame = request.isForMainFrame
                
                if (isMainFrame) {
                    return super.shouldInterceptRequest(view, request)
                }
                
                val pageUrl = currentPageUrl
                
                smartAdDetector?.let { detector ->
                    val result = detector.detect(url, pageUrl)
                    if (result.isAd && result.confidence >= 0.7) {
                        when (result.category) {
                            SmartAdDetector.Category.TRACKER -> {
                                blockedTrackersCount++
                                DebugLog.v(LogTags.WEBVIEW) { "Blocked tracker: $url (confidence: ${result.confidence})" }
                                scope.launch {
                                    onBlockedTracker?.invoke(url)
                                }
                                return createEmptyResponse()
                            }
                            SmartAdDetector.Category.AD_NETWORK,
                            SmartAdDetector.Category.BANNER,
                            SmartAdDetector.Category.POPUP -> {
                                blockedAdsCount++
                                DebugLog.v(LogTags.WEBVIEW) { "Blocked ad: $url (confidence: ${result.confidence})" }
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        adBlockerEngine?.recordBlocked(url)
                                    }
                                    onBlockedAd?.invoke(url)
                                }
                                return createEmptyResponse()
                            }
                            else -> {}
                        }
                    }
                }
                
                val urlLower = url.lowercase()
                val acceptHeader = request.requestHeaders?.get("Accept") ?: ""
                
                val isCss = urlLower.contains(".css") || acceptHeader.contains("text/css")
                if (isCss) {
                    return super.shouldInterceptRequest(view, request)
                }
                
                val isFont = urlLower.contains(".woff") || 
                    urlLower.contains(".woff2") || 
                    urlLower.contains(".ttf") || 
                    urlLower.contains(".eot") ||
                    acceptHeader.contains("font/")
                if (isFont) {
                    return super.shouldInterceptRequest(view, request)
                }
                
                val isJs = urlLower.contains(".js")
                if (isJs) {
                    val isAdJs = adBlockerConfig.isAdJs(url)
                    val isSuspiciousJs = (adBlockerConfig.jsDetection.enablePunycodeDetection && isPunycodeDomain(url)) ||
                        adBlockerConfig.isSuspiciousJs(url)
                    
                    if (isSuspiciousJs) {
                        blockedAdsCount++
                        DebugLog.w(LogTags.WEBVIEW) { "Blocked suspicious JS #$blockedAdsCount: $url" }
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                adBlockerEngine?.recordBlocked(url)
                            }
                            onBlockedAd?.invoke(url)
                        }
                        return createEmptyResponse()
                    }
                    
                    if (isAdJs) {
                        blockedAdsCount++
                        DebugLog.v(LogTags.WEBVIEW) { "Blocked ad JS #$blockedAdsCount: $url" }
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                adBlockerEngine?.recordBlocked(url)
                            }
                            onBlockedAd?.invoke(url)
                        }
                        return createEmptyResponse()
                    }
                    
                    if (adBlockerEngine?.shouldBlock(url, pageUrl) != true &&
                        trackingBlocker?.shouldBlock(url) != true &&
                        maliciousLinkDetector?.isMalicious(url) != true) {
                        return super.shouldInterceptRequest(view, request)
                    }
                }
                
                if (adBlockerEngine?.shouldBlock(url, pageUrl) == true) {
                    blockedAdsCount++
                    DebugLog.v(LogTags.WEBVIEW) { "Blocked ad #$blockedAdsCount: $url" }
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            adBlockerEngine?.recordBlocked(url)
                        }
                        onBlockedAd?.invoke(url)
                    }
                    return createEmptyResponse()
                }
                
                if (trackingBlocker?.shouldBlock(url) == true) {
                    blockedTrackersCount++
                    DebugLog.v(LogTags.WEBVIEW) { "Blocked tracker #$blockedTrackersCount: $url" }
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            trackingBlocker?.recordBlocked(url)
                        }
                        onBlockedTracker?.invoke(url)
                    }
                    return createEmptyResponse()
                }
                
                if (maliciousLinkDetector?.isMalicious(url) == true) {
                    blockedThreatsCount++
                    DebugLog.w(LogTags.WEBVIEW) { "Blocked malicious URL #$blockedThreatsCount: $url" }
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            maliciousLinkDetector?.recordBlocked(url)
                        }
                        onBlockedThreat?.invoke(url)
                    }
                    return createEmptyResponse()
                }
                
                val isImage = adBlockerConfig.isImageResource(url) || acceptHeader.contains("image/")
                if (isImage) {
                    try {
                        val uri = URI(url)
                        val host = uri.host?.lowercase() ?: ""
                        
                        if (adBlockerConfig.isTrustedImageDomain(host)) {
                            return super.shouldInterceptRequest(view, request)
                        }
                    } catch (e: Exception) {}
                    
                    if (adBlockerConfig.isSafeImage(url)) {
                        return super.shouldInterceptRequest(view, request)
                    }
                    
                    if (adBlockerConfig.isAdImage(url)) {
                        blockedAdsCount++
                        DebugLog.v(LogTags.WEBVIEW) { "Blocked ad image #$blockedAdsCount: $url" }
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                adBlockerEngine?.recordBlocked(url)
                            }
                            onBlockedAd?.invoke(url)
                        }
                        return createEmptyResponse()
                    }
                    
                    if (adBlockerEngine?.shouldBlock(url, pageUrl) != true &&
                        trackingBlocker?.shouldBlock(url) != true &&
                        maliciousLinkDetector?.isMalicious(url) != true) {
                        return super.shouldInterceptRequest(view, request)
                    }
                }
                
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                if (request == null) return false
                
                val url = request.url.toString()
                val urlLower = url.lowercase()
                
                if (maliciousLinkDetector?.isMalicious(url) == true) {
                    DebugLog.w(LogTags.WEBVIEW) { "Blocked navigation to malicious URL: $url" }
                    onBlockedThreat?.invoke(url)
                    return true
                }
                
                val currentHost = try {
                    java.net.URI(currentPageUrl).host
                } catch (e: Exception) {
                    null
                }
                
                val targetHost = try {
                    java.net.URI(url).host
                } catch (e: Exception) {
                    null
                }
                
                val isSameDomain = currentHost != null && targetHost != null && 
                    (currentHost == targetHost || 
                     currentHost.endsWith(".$targetHost") || 
                     targetHost.endsWith(".$currentHost"))
                
                if (isSameDomain) {
                    val hasSuspiciousPort = isSuspiciousPort(url)
                    val hasSuspiciousPath = isSuspiciousRedirectPath(url)
                    
                    if (hasSuspiciousPort || hasSuspiciousPath) {
                        DebugLog.w(LogTags.WEBVIEW) { "Blocked suspicious same-domain navigation: $url" }
                        onBlockedAd?.invoke(url)
                        return true
                    }
                    
                    return false
                }
                
                val isAdUrl = urlLower.contains("/ad/") ||
                    urlLower.contains("/ads/") ||
                    urlLower.contains("/adv/") ||
                    urlLower.contains("click") && urlLower.contains("ad") ||
                    urlLower.contains("affiliate") ||
                    urlLower.contains("promo") ||
                    urlLower.contains("sponsor") ||
                    urlLower.contains("doubleclick") ||
                    urlLower.contains("googlesyndication") ||
                    urlLower.contains("aizhantj") ||
                    urlLower.contains("nsykxwf") ||
                    urlLower.contains("feonhtx") ||
                    isSuspiciousPort(url) ||
                    isSuspiciousRedirectDomain(url)
                
                if (isAdUrl) {
                    DebugLog.w(LogTags.WEBVIEW) { "Blocked navigation to ad URL: $url" }
                    onBlockedAd?.invoke(url)
                    return true
                }
                
                return false
            }
            
            private fun isSuspiciousPort(url: String): Boolean {
                val suspiciousPorts = listOf(":2087", ":2082", ":2083", ":2086", ":2081", ":2088", ":8888")
                return suspiciousPorts.any { url.contains(it) }
            }
            
            private fun isSuspiciousRedirectPath(url: String): Boolean {
                val suspiciousPaths = listOf("/3016", "/4031", "/1002", "/8888", "/9999", "/1234")
                return suspiciousPaths.any { url.contains(it) }
            }
            
            private fun isSuspiciousRedirectDomain(url: String): Boolean {
                try {
                    val uri = java.net.URI(url)
                    val host = uri.host ?: return false
                    val hostLower = host.lowercase()
                    
                    if (host.contains(":2087") || host.contains(":2082") || 
                        host.contains(":2083") || host.contains(":2086")) {
                        return true
                    }
                    
                    if (host.length > 15 && !host.contains("baidu") && 
                        !host.contains("qq") && !host.contains("163") && 
                        !host.contains("sina") && !host.contains("sohu")) {
                        if (host.matches(Regex(".*[a-z]{8,}.*\\.com.*"))) {
                            return true
                        }
                    }
                    
                    if (host.matches(Regex(".*[a-z]{6,}[0-9]{2,}.*"))) {
                        return true
                    }
                    
                    return false
                } catch (e: Exception) {
                    return false
                }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                DebugLog.d(LogTags.WEBVIEW) { "Page started loading: $url" }
                
                url?.let { currentUrl ->
                    currentPageUrl = currentUrl
                    onPageStarted?.invoke(currentUrl)
                    
                    isCurrentPageWhitelisted = false
                    
                    scope.launch {
                        val whitelisted = com.clearbrowser.security.whitelist.SiteWhitelistManager.isAdBlockerDisabled(context, currentUrl)
                        isCurrentPageWhitelisted = whitelisted
                        
                        if (whitelisted) {
                            DebugLog.d(LogTags.WEBVIEW) { "Page is whitelisted, skipping protection injection" }
                        } else {
                            withContext(Dispatchers.Main) {
                                injectBehaviorProtection()
                            }
                        }
                    }
                }
                
                blockedAdsCount = 0
                blockedTrackersCount = 0
                blockedThreatsCount = 0
                
                onSecurityStatusChanged?.invoke(SecurityStatus.LOADING)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                DebugLog.d(LogTags.WEBVIEW) { 
                    "Page finished loading: $url (blocked: $blockedAdsCount ads, $blockedTrackersCount trackers, $blockedThreatsCount threats)"
                }
                
                url?.let { finishedUrl ->
                    onPageFinished?.invoke(finishedUrl)
                    
                    scope.launch {
                        val whitelisted = com.clearbrowser.security.whitelist.SiteWhitelistManager.isAdBlockerDisabled(context, finishedUrl)
                        
                        if (!whitelisted) {
                            withContext(Dispatchers.Main) {
                                injectFilterScripts(finishedUrl)
                                scanAndRemoveClickjacking()
                            }
                        }
                    }
                }
                updateSecurityStatus(url)
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                DebugLog.w(LogTags.WEBVIEW) { "SSL error received: ${error?.toString() ?: "unknown"}" }
                handler?.cancel()
                onSecurityStatusChanged?.invoke(SecurityStatus.DANGER)
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                super.onReceivedHttpError(view, request, errorResponse)
                DebugLog.w(LogTags.WEBVIEW) { 
                    "HTTP error: ${request?.url} - ${errorResponse?.statusCode}"
                }
            }
        }
    }

    private fun setupWebChromeClient() {
        DebugLog.d(LogTags.WEBVIEW) { "Setting up WebChromeClient" }
        
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                onProgressChanged?.invoke(newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                super.onReceivedTitle(view, title)
                title?.let { 
                    DebugLog.v(LogTags.WEBVIEW) { "Title received: $it" }
                    onTitleChanged?.invoke(it) 
                }
            }

            override fun onJsAlert(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                DebugLog.v(LogTags.WEBVIEW) { "JS alert blocked: $message" }
                result?.cancel()
                return true
            }

            override fun onJsConfirm(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                DebugLog.v(LogTags.WEBVIEW) { "JS confirm blocked: $message" }
                result?.cancel()
                return true
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val href = view?.hitTestResult?.extra
                if (!isUserGesture && href != null) {
                    DebugLog.d(LogTags.WEBVIEW) { "Blocked popup: $href" }
                    onBlockedAd?.invoke(href)
                    return false
                }
                return super.onCreateWindow(view, isDialog, isUserGesture, resultMsg)
            }
        }
    }

    private fun setupJsBridge() {
        webView.addJavascriptInterface(EmptyJsObject(), "ClearBrowserInternal")
        DebugLog.d(LogTags.WEBVIEW) { "JavaScript bridge installed" }
    }

    private fun injectFilterScripts(url: String) {
        val domain = try {
            java.net.URI(url).host ?: ""
        } catch (e: Exception) {
            ""
        }
        
        DebugLog.d(LogTags.WEBVIEW) { "Injecting filter scripts for domain: $domain" }
        
        injectAdBlockerScripts(domain)
    }
    
    private fun injectAdBlockerScripts(domain: String) {
        val cosmeticFilters = adBlockerEngine?.getCosmeticFilters(domain) ?: emptyList()
        val injectionScripts = adBlockerEngine?.getInjectionScripts(domain) ?: emptyList()
        
        DebugLog.d(LogTags.WEBVIEW) { 
            "Injecting ${cosmeticFilters.size} cosmetic filters and ${injectionScripts.size} scripts"
        }
        
        injectNovelSiteRedirectBlocker()
        
        val allSelectors = mutableListOf<String>()
        
        cosmeticFilters.map { filter ->
            escapeCssSelector(filter)
        }.filter { it.isNotEmpty() }.forEach { allSelectors.add(it) }
        
        val genericAdSelectors = listOf(
            "[class*=\"ad-\"]",
            "[class*=\"ads-\"]",
            "[class*=\"adv-\"]",
            "[class*=\"banner-\"]",
            "[class*=\"popup-\"]",
            "[id*=\"ad-\"]",
            "[id*=\"ads-\"]",
            "[id*=\"adv-\"]",
            "[id*=\"banner-\"]",
            "[id*=\"popup-\"]",
            "[class*=\"_ad_\"]",
            "[class*=\"_ads_\"]",
            "[class*=\"-ad-\"]",
            "[class*=\"-ads-\"]",
            "[class*=\"google-ad\"]",
            "[class*=\"googleads\"]",
            "[class*=\"adsense\"]",
            "[class*=\"doubleclick\"]",
            "iframe[src*=\"ad\"]",
            "iframe[src*=\"ads\"]",
            "iframe[src*=\"banner\"]",
            "iframe[src*=\"popup\"]",
            "iframe[src*=\"doubleclick\"]",
            "iframe[src*=\"googlesyndication\"]",
            "a[href*=\"/ad/\"]",
            "a[href*=\"/ads/\"]",
            "a[href*=\"/adv/\"]",
            "a[href*=\"click\"][href*=\"ad\"]",
            "a[href*=\"affiliate\"]",
            "a[href*=\"promo\"]",
            "a[href*=\"sponsor\"]",
            "div[data-ad]",
            "div[data-ads]",
            "div[data-ad-slot]",
            "div[data-google-query-id]",
            "ins[data-ad-slot]",
            "ins[class*=\"adsbygoogle\"]",
            "img[src*=\"ad\"][src*=\".\"]",
            "img[src*=\"ads\"][src*=\".\"]",
            "img[src*=\"banner\"][src*=\".\"]",
            "img[src*=\"popup\"][src*=\".\"]",
            "img[src*=\"tracking\"]",
            "img[src*=\"pixel\"]",
            "img[src*=\"beacon\"]",
            "img[width=\"1\"][height=\"1\"]",
            "img[width=\"0\"][height=\"0\"]",
            "img[style*=\"display:none\"]",
            "img[style*=\"visibility:hidden\"]",
            "script[src*=\"ad\"]",
            "script[src*=\"ads\"]",
            "script[src*=\"analytics\"]",
            "script[src*=\"tracking\"]",
            "script[src*=\"tongji\"]",
            "script[src*=\"stat\"]",
            "[onclick*=\"ad\"]",
            "[onclick*=\"ads\"]",
            "[onclick*=\"click\"][onclick*=\"http\"]",
            "div[style*=\"position:fixed\"][style*=\"bottom\"][style*=\"z-index\"]",
            "div[style*=\"position:fixed\"][style*=\"top\"][style*=\"z-index:999\"]",
            "div[style*=\"position:absolute\"][style*=\"z-index:9999\"]",
            "div[style*=\"position:fixed\"][style*=\"bottom:0\"]",
            "div[style*=\"position:fixed\"][style*=\"bottom: 0\"]",
            "div[style*=\"position:fixed\"][style*=\"left:0\"][style*=\"right:0\"]",
            "div[class*=\"footer\"][class*=\"ad\"]",
            "div[class*=\"bottom\"][class*=\"ad\"]",
            "div[class*=\"sticky\"][class*=\"ad\"]",
            "div[class*=\"footer\"] a[href*=\"javascript\"]",
            "div[class*=\"bottom\"] a[href*=\"javascript\"]",
            "a[onclick*=\"popup\"]",
            "a[onclick*=\"window\"]",
            "[class*=\"share\"]:not([class*=\"social\"])",
            ".ad-container a",
            ".ads-container a",
            ".ad-wrapper a",
            ".ad-banner a",
            ".adsbygoogle a",
            ".google-ad a",
            "div[style*=\"position:fixed\"][style*=\"bottom\"] a",
            "footer a[href*=\"跳转\"]",
            "div[class*=\"copy\"] a:not([href*=\"http\"])",
            ".ad-container",
            ".ads-container",
            ".ad-wrapper",
            ".ads-wrapper",
            ".ad-banner",
            ".ad-box",
            ".ad-frame",
            ".ad-slot",
            ".ad-unit",
            ".ad-widget",
            ".ad-wrapper",
            ".advertisement",
            ".advertising",
            ".adblock",
            ".adslot",
            ".adunit",
            ".ad-placement",
            ".ad-wrap",
            ".adsbygoogle",
            ".google-ad",
            ".dfp-ad",
            ".adsbygoogle",
            "[data-ad]",
            "[data-ads]",
            "[data-ad-slot]",
            "[data-ad-unit]",
            "[data-ad-client]",
            "[data-google-query-id]",
            "ins.adsbygoogle",
            "iframe[id*=\"google_ads\"]",
            "iframe[id*=\"ad-\"]"
        )
        allSelectors.addAll(genericAdSelectors)
        
        if (allSelectors.isNotEmpty()) {
            val cssRules = allSelectors.map { selector ->
                "$selector { display: none !important; visibility: hidden !important; height: 0 !important; width: 0 !important; overflow: hidden !important; pointer-events: none !important; }"
            }
            
            val cssContent = cssRules.joinToString(" ")
            val escapedCss = escapeJsString(cssContent)
            
            val cssScript = """
                (function() {
                    try {
                        var style = document.createElement('style');
                        style.type = 'text/css';
                        style.id = 'clearbrowser-adblock-style';
                        style.textContent = "$escapedCss";
                        var head = document.head || document.getElementsByTagName('head')[0];
                        if (head) {
                            var oldStyle = document.getElementById('clearbrowser-adblock-style');
                            if (oldStyle) oldStyle.remove();
                            head.appendChild(style);
                        }
                    } catch(e) {}
                })();
            """.trimIndent()
            webView.evaluateJavascript(cssScript, null)
            
            val observerScript = """
                (function() {
                    if (window.clearbrowserAdObserver) return;
                    
                    var adPatterns = [
                        /^ad-/, /^ads-/, /^adv-/, /^banner-/, /^popup-/, /^google-ad/, /adsense/, 
                        /doubleclick/, /googlesyndication/, /affiliate-/, /^promo-/, /^sponsor-/,
                        /tracking-/, /pixel-/, /beacon-/, /tongji/, /analytics-/, /aizhantj/,
                        /nsykxwf/, /feonhtx/, /tjjs/, /tj\./, /advert-/, /commercial-/, /sponsored-/,
                        /adunit/, /adslot/, /adcontainer/, /adwrapper/, /adwrap/, /adplacement/,
                        /dfp-/, /googletag/, /adsbygoogle/, /ad-placement/, /ad-wrapper/,
                        /-ad$/, /-ads$/, /_ad$/, /_ads$/
                    ];
                    
                    var adKeywords = [
                        'doubleclick', 'googlesyndication', 'adsense', 'googletag', 'adsbygoogle',
                        'aizhantj', 'nsykxwf', 'feonhtx', 'tjjs', 'affiliate', 'sponsored'
                    ];
                    
                    var whitelistPatterns = [
                        'content', 'article', 'main', 'post', 'entry', 'text', 'body',
                        'chapter', 'novel', 'story', 'read', 'page-content', 'main-content',
                        'nav', 'menu', 'header', 'footer', 'sidebar', 'widget',
                        'button', 'btn', 'link', 'item', 'list', 'dropdown',
                        'modal', 'dialog', 'popup-menu', 'context-menu', 'toolbar',
                        'search', 'form', 'input', 'select', 'option', 'headline',
                        'news', 'card', 'tile', 'slide', 'image', 'thumb', 'title',
                        'load', 'loading', 'refresh', 'more', 'next', 'prev', 'back',
                        'home', 'bing', 'google', 'baidu', 'result', 'answer', 'query'
                    ];
                    
                    function isWhitelisted(el) {
                        if (!el || !el.tagName) return false;
                        var className = (el.className || '').toString().toLowerCase();
                        var id = (el.id || '').toLowerCase();
                        
                        for (var i = 0; i < whitelistPatterns.length; i++) {
                            if (className.indexOf(whitelistPatterns[i]) !== -1 || 
                                id.indexOf(whitelistPatterns[i]) !== -1) {
                                return true;
                            }
                        }
                        
                        if (el.tagName === 'A' || el.tagName === 'BUTTON' || el.tagName === 'INPUT') {
                            return true;
                        }
                        
                        return false;
                    }
                    
                    function matchAdPattern(str) {
                        if (!str) return false;
                        var lower = str.toLowerCase();
                        
                        for (var i = 0; i < adPatterns.length; i++) {
                            if (adPatterns[i].test(lower)) {
                                return true;
                            }
                        }
                        
                        return false;
                    }
                    
                    function containsAdKeyword(str) {
                        if (!str) return false;
                        var lower = str.toLowerCase();
                        
                        for (var i = 0; i < adKeywords.length; i++) {
                            if (lower.indexOf(adKeywords[i]) !== -1) {
                                return true;
                            }
                        }
                        
                        return false;
                    }
                    
                    function isAdElement(el) {
                        if (!el || !el.tagName) return false;
                        
                        if (isWhitelisted(el)) return false;
                        
                        var className = (el.className || '').toString();
                        var id = el.id || '';
                        var src = (el.src || el.href || '');
                        
                        if (matchAdPattern(className) || matchAdPattern(id)) {
                            return true;
                        }
                        
                        if (containsAdKeyword(src)) {
                            return true;
                        }
                        
                        var dataAttrs = el.dataset || {};
                        var adDataAttrs = ['ad', 'ads', 'advert', 'sponsor', 'promo', 'affiliate'];
                        for (var key in dataAttrs) {
                            var keyLower = key.toLowerCase();
                            for (var j = 0; j < adDataAttrs.length; j++) {
                                if (keyLower === adDataAttrs[j] || keyLower.indexOf(adDataAttrs[j] + '-') === 0) {
                                    return true;
                                }
                            }
                        }
                        
                        var style = el.getAttribute('style') || '';
                        style = style.toLowerCase();
                        if (style.indexOf('position:fixed') !== -1 && 
                            (style.indexOf('bottom:0') !== -1 || style.indexOf('bottom: 0') !== -1) &&
                            style.indexOf('z-index') !== -1 &&
                            (matchAdPattern(className) || matchAdPattern(id))) {
                            return true;
                        }
                        
                        var parent = el.parentElement;
                        var parentAdCount = 0;
                        while (parent && parentAdCount < 2) {
                            var parentClass = (parent.className || '').toString();
                            var parentId = parent.id || '';
                            
                            if (matchAdPattern(parentClass) || matchAdPattern(parentId)) {
                                return true;
                            }
                            
                            parent = parent.parentElement;
                            parentAdCount++;
                        }
                        
                        if (el.tagName === 'IFRAME') {
                            if (containsAdKeyword(src)) {
                                return true;
                            }
                        }
                        
                        if (el.tagName === 'IMG') {
                            var w = el.getAttribute('width') || el.naturalWidth || 0;
                            var h = el.getAttribute('height') || el.naturalHeight || 0;
                            if ((w == 1 && h == 1) || (w == 0 && h == 0)) {
                                return true;
                            }
                        }
                        
                        if (el.tagName === 'A') {
                            var href = (el.href || '').toLowerCase();
                            
                            if (href.indexOf('/ad/') !== -1 || 
                                href.indexOf('/ads/') !== -1 ||
                                href.indexOf('/adv/') !== -1 ||
                                (href.indexOf('click') !== -1 && href.indexOf('ad') !== -1) ||
                                href.indexOf('affiliate') !== -1 ||
                                href.indexOf('aizhantj') !== -1 ||
                                href.indexOf('nsykxwf') !== -1 ||
                                href.indexOf('feonhtx') !== -1) {
                                return true;
                            }
                        }
                        
                        return false;
                    }
                    
                    function removeAdElement(el) {
                        if (!el || !el.parentNode) return;
                        
                        try {
                            el.parentNode.removeChild(el);
                        } catch(e) {
                            try {
                                el.style.display = 'none';
                                el.style.visibility = 'hidden';
                                el.style.height = '0';
                                el.style.width = '0';
                                el.style.overflow = 'hidden';
                                el.style.pointerEvents = 'none';
                                el.style.opacity = '0';
                                el.style.position = 'absolute';
                                el.style.left = '-9999px';
                                el.removeAttribute('href');
                                el.removeAttribute('onclick');
                                el.removeAttribute('ontouchstart');
                                el.removeAttribute('ontouchend');
                                el.removeAttribute('onmouseover');
                                el.removeAttribute('onmousedown');
                                el.removeAttribute('onmouseup');
                            } catch(e2) {}
                        }
                    }
                    
                    function blockAllClickEvents() {
                        try {
                            document.addEventListener('click', function(e) {
                                var target = e.target;
                                while (target && target !== document) {
                                    if (isAdElement(target)) {
                                        e.preventDefault();
                                        e.stopPropagation();
                                        e.stopImmediatePropagation();
                                        return false;
                                    }
                                    target = target.parentElement;
                                }
                            }, true);
                            
                            document.addEventListener('touchstart', function(e) {
                                var target = e.target;
                                while (target && target !== document) {
                                    if (isAdElement(target)) {
                                        e.preventDefault();
                                        e.stopPropagation();
                                        e.stopImmediatePropagation();
                                        return false;
                                    }
                                    target = target.parentElement;
                                }
                            }, true);
                        } catch(e) {}
                    }
                    
                    function scanAndRemoveAds() {
                        try {
                            var elements = document.querySelectorAll('*');
                            var toRemove = [];
                            
                            for (var i = 0; i < elements.length; i++) {
                                if (isAdElement(elements[i])) {
                                    toRemove.push(elements[i]);
                                }
                            }
                            
                            for (var j = 0; j < toRemove.length; j++) {
                                removeAdElement(toRemove[j]);
                            }
                        } catch(e) {}
                    }
                    
                    window.clearbrowserAdObserver = new MutationObserver(function(mutations) {
                        for (var i = 0; i < mutations.length; i++) {
                            var mutation = mutations[i];
                            if (mutation.type === 'childList') {
                                for (var j = 0; j < mutation.addedNodes.length; j++) {
                                    var node = mutation.addedNodes[j];
                                    if (node.nodeType === 1) {
                                        if (isAdElement(node)) {
                                            removeAdElement(node);
                                        } else {
                                            var children = node.querySelectorAll ? node.querySelectorAll('*') : [];
                                            for (var k = 0; k < children.length; k++) {
                                                if (isAdElement(children[k])) {
                                                    removeAdElement(children[k]);
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    });
                    
                    window.clearbrowserAdObserver.observe(document.body || document.documentElement, {
                        childList: true,
                        subtree: true
                    });
                    
                    scanAndRemoveAds();
                    blockAllClickEvents();
                    
                    var adScanScheduled = false;
                    function scheduleAdScan() {
                        if (adScanScheduled) return;
                        adScanScheduled = true;
                        
                        if (window.requestIdleCallback) {
                            requestIdleCallback(function() {
                                scanAndRemoveAds();
                                adScanScheduled = false;
                            }, { timeout: 2000 });
                        } else {
                            setTimeout(function() {
                                scanAndRemoveAds();
                                adScanScheduled = false;
                            }, 100);
                        }
                    }
                    
                    setInterval(scheduleAdScan, 3000);
                })();
            """.trimIndent()
            webView.evaluateJavascript(observerScript, null)
            
            injectHiddenLinkBlocker()
        }
        
        injectionScripts.forEach { script ->
            webView.evaluateJavascript(script, null)
        }
    }
    
    private fun injectDebugLogger() {
        val debugScript = """
            (function() {
                if (window.clearbrowserDebugLogger) return;
                window.clearbrowserDebugLogger = true;
                
                console.log('%c[ClearBrowser Debug] 调试模式已开启', 'color: yellow; background: blue; font-size: 14px; padding: 4px;');
                
                var originalClick = HTMLElement.prototype.click;
                HTMLElement.prototype.click = function() {
                    console.log('[ClearBrowser Debug] click() called on', this.tagName, 'href:', this.href, 'class:', this.className, 'id:', this.id);
                    return originalClick.apply(this, arguments);
                };
                
                document.addEventListener('click', function(e) {
                    var target = e.target;
                    var path = [];
                    while (target && target !== document) {
                        path.push(target.tagName + (target.className ? '.' + target.className.toString().split(' ')[0] : '') + (target.id ? '#' + target.id : ''));
                        target = target.parentElement;
                    }
                    console.log('[ClearBrowser Debug] CLICK on:', e.target.tagName, 
                        'href:', e.target.href, 
                        'class:', e.target.className, 
                        'id:', e.target.id,
                        'path:', path.join(' > '));
                }, true);
                
                document.addEventListener('touchstart', function(e) {
                    console.log('[ClearBrowser Debug] TOUCHSTART on:', e.target.tagName, 'href:', e.target.href);
                }, true);
                
                document.addEventListener('touchend', function(e) {
                    console.log('[ClearBrowser Debug] TOUCHEND on:', e.target.tagName, 'href:', e.target.href);
                }, true);
                
                var originalOpen = window.open;
                window.open = function(url, name, features) {
                    console.log('[ClearBrowser Debug] window.open called with URL:', url);
                    return originalOpen.apply(this, arguments);
                };
                
                var originalAssign = window.location.assign;
                window.location.assign = function(url) {
                    console.log('[ClearBrowser Debug] location.assign called with URL:', url);
                    return originalAssign.apply(this, arguments);
                };
                
                var originalReplace = window.location.replace;
                window.location.replace = function(url) {
                    return originalReplace.apply(this, arguments);
                };
                
                try {
                    Object.defineProperty(window.location, 'href', {
                        set: function(url) {
                            return Object.getOwnPropertyDescriptor(HTMLAnchorElement.prototype, 'href').set.call(this, url);
                        },
                        get: function() {
                            return Object.getOwnPropertyDescriptor(HTMLAnchorElement.prototype, 'href').get.call(this);
                        }
                    });
                } catch(e) {}
                
                var originalSetTimeout = window.setTimeout;
                window.setTimeout = function(func, delay) {
                    return originalSetTimeout.apply(this, arguments);
                };
                
                var originalEval = window.eval;
                window.eval = function(code) {
                    console.log('[ClearBrowser Debug] eval called with:', code.substring(0, 200));
                    return originalEval.apply(this, arguments);
                };
                
                document.addEventListener('submit', function(e) {
                    var form = e.target;
                    console.log('[ClearBrowser Debug] FORM submit to:', form.action, 'method:', form.method);
                }, true);
                
                window.addEventListener('beforeunload', function(e) {
                    console.log('[ClearBrowser Debug] beforeunload triggered');
                });
                
                window.addEventListener('unload', function(e) {
                    console.log('[ClearBrowser Debug] unload triggered');
                });
                
                console.log('%c[ClearBrowser Debug] 所有事件监听器已安装', 'color: green;');
            })();
        """.trimIndent()
        
        webView.evaluateJavascript(debugScript, null)
    }
    
    private fun injectHiddenLinkBlocker() {
        val currentDomain = try {
            webView.url?.let { java.net.URI(it).host } ?: ""
        } catch (e: Exception) {
            ""
        }
        
        val blockerScript = """
            (function() {
                if (window.clearbrowserHiddenLinkBlocker) return;
                window.clearbrowserHiddenLinkBlocker = true;
                
                var currentDomain = '$currentDomain';
                
                function isHiddenElement(el) {
                    if (!el) return false;
                    
                    var style = window.getComputedStyle(el);
                    if (!style) return false;
                    
                    var display = style.getPropertyValue('display');
                    var visibility = style.getPropertyValue('visibility');
                    var opacity = style.getPropertyValue('opacity');
                    var height = parseInt(style.getPropertyValue('height')) || 0;
                    var width = parseInt(style.getPropertyValue('width')) || 0;
                    var position = style.getPropertyValue('position');
                    
                    if (display === 'none' || visibility === 'hidden' || opacity === '0') {
                        return true;
                    }
                    
                    if (height <= 1 || width <= 1) {
                        return true;
                    }
                    
                    var rect = el.getBoundingClientRect();
                    if (rect.width <= 1 || rect.height <= 1) {
                        return true;
                    }
                    
                    var parentHidden = false;
                    var parent = el.parentElement;
                    while (parent) {
                        var parentStyle = window.getComputedStyle(parent);
                        if (parentStyle.getPropertyValue('display') === 'none' || 
                            parentStyle.getPropertyValue('visibility') === 'hidden') {
                            parentHidden = true;
                            break;
                        }
                        parent = parent.parentElement;
                    }
                    
                    return parentHidden;
                }
                
                function isExternalDomain(url) {
                    if (!url || url.startsWith('javascript:') || url.startsWith('mailto:') || 
                        url.startsWith('tel:') || url.startsWith('#')) {
                        return false;
                    }
                    
                    try {
                        var linkUrl = new URL(url, window.location.href);
                        var linkHost = linkUrl.hostname;
                        var currentHost = window.location.hostname;
                        
                        if (linkHost === currentHost || 
                            linkHost.endsWith('.' + currentHost) || 
                            currentHost.endsWith('.' + linkHost)) {
                            return false;
                        }
                        
                        var suspiciousPatterns = [':2087', ':2082', ':2083', ':2086', ':2081', ':2088', ':8888'];
                        for (var i = 0; i < suspiciousPatterns.length; i++) {
                            if (url.indexOf(suspiciousPatterns[i]) !== -1) {
                                return true;
                            }
                        }
                        
                        return true;
                    } catch(e) {
                        return false;
                    }
                }
                
                function blockHiddenLinks() {
                    try {
                        var links = document.querySelectorAll('a[href]');
                        for (var i = 0; i < links.length; i++) {
                            var link = links[i];
                            
                            if (isHiddenElement(link)) {
                                link.dataset.clearbrowserBlocked = 'true';
                                link.href = 'javascript:void(0)';
                                link.removeAttribute('href');
                                link.style.pointerEvents = 'none';
                                link.style.cursor = 'default';
                                
                                link.addEventListener('click', function(e) {
                                    e.preventDefault();
                                    e.stopPropagation();
                                    e.stopImmediatePropagation();
                                    return false;
                                }, true);
                                
                                link.addEventListener('touchstart', function(e) {
                                    e.preventDefault();
                                    e.stopPropagation();
                                    e.stopImmediatePropagation();
                                    return false;
                                }, true);
                            }
                        }
                    } catch(e) {}
                }
                
                function blockJsRedirects() {
                    var originalOpen = window.open;
                    var originalLocation = Object.getOwnPropertyDescriptor(window, 'location');
                    var originalAssign = window.location.assign;
                    var originalReplace = window.location.replace;
                    var originalHref = Object.getOwnPropertyDescriptor(HTMLAnchorElement.prototype, 'href');
                    
                    window.open = function(url, name, features) {
                        if (url && isExternalDomain(url)) {
                            console.log('Blocked window.open to external domain: ' + url);
                            return null;
                        }
                        return originalOpen.apply(this, arguments);
                    };
                    
                    window.location.assign = function(url) {
                        if (url && isExternalDomain(url)) {
                            console.log('Blocked location.assign to external domain: ' + url);
                            return;
                        }
                        originalAssign.apply(this, arguments);
                    };
                    
                    window.location.replace = function(url) {
                        if (url && isExternalDomain(url)) {
                            return;
                        }
                        originalReplace.apply(this, arguments);
                    };
                    
                    try {
                        Object.defineProperty(window.location, 'href', {
                            set: function(url) {
                                if (url && isExternalDomain(url)) {
                                    return;
                                }
                                originalHref.set.call(this, url);
                            },
                            get: function() {
                                return originalHref.get.call(this);
                            }
                        });
                    } catch(e) {}
                    
                    try {
                        Object.defineProperty(window.location, 'pathname', {
                            set: function(url) {
                                if (url && isExternalDomain(url)) {
                                    return;
                                }
                            }
                        });
                    } catch(e) {}
                    
                    var originalSetTimeout = window.setTimeout;
                    window.setTimeout = function(func, delay) {
                        var args = arguments;
                        if (typeof func === 'string' && (func.indexOf('location') !== -1 || func.indexOf('href') !== -1 || func.indexOf('open') !== -1)) {
                            return 0;
                        }
                        return originalSetTimeout.apply(this, args);
                    };
                    
                    var originalSetInterval = window.setInterval;
                    window.setInterval = function(func, delay) {
                        if (typeof func === 'string' && (func.indexOf('location') !== -1 || func.indexOf('href') !== -1)) {
                            console.log('Blocked setInterval with navigation');
                            return 0;
                        }
                        return originalSetInterval.apply(this, arguments);
                    };
                    
                    var originalEval = window.eval;
                    window.eval = function(code) {
                        if (code && (code.indexOf('location.href') !== -1 || 
                                     code.indexOf('location.assign') !== -1 ||
                                     code.indexOf('location.replace') !== -1 ||
                                     code.indexOf('window.location') !== -1 ||
                                     code.indexOf('.href') !== -1 ||
                                     code.indexOf('window.open') !== -1)) {
                            console.log('Blocked eval with navigation');
                            return;
                        }
                        return originalEval.apply(this, arguments);
                    };
                    
                    document.write = function(text) {
                        console.log('Blocked document.write with:', text ? text.substring(0, 200) : 'empty');
                        if (text && (text.indexOf('location') !== -1 || text.indexOf('href') !== -1 || text.indexOf('http') !== -1)) {
                            console.log('Blocked redirect via document.write');
                            return;
                        }
                    };
                    
                    document.writeln = function(text) {
                        console.log('Blocked document.writeln with:', text ? text.substring(0, 200) : 'empty');
                        if (text && (text.indexOf('location') !== -1 || text.indexOf('href') !== -1)) {
                            console.log('Blocked redirect via document.writeln');
                            return;
                        }
                    };
                    
                    var originalInsertBefore = Node.prototype.insertBefore;
                    Node.prototype.insertBefore = function(newNode, referenceNode) {
                        if (newNode && newNode.tagName === 'SCRIPT') {
                            var src = newNode.src || '';
                            if (src.indexOf('ad') !== -1 || src.indexOf('track') !== -1 || src.indexOf('analytics') !== -1) {
                                console.log('Blocked script insertion: ' + src);
                                return referenceNode;
                            }
                        }
                        return originalInsertBefore.call(this, newNode, referenceNode);
                    };
                }
                
                blockHiddenLinks();
                blockJsRedirects();
                
                var observer = new MutationObserver(function(mutations) {
                    blockHiddenLinks();
                });
                
                observer.observe(document.body || document.documentElement, {
                    childList: true,
                    subtree: true,
                    attributes: true,
                    attributeFilter: ['style', 'class']
                });
                
                setInterval(blockHiddenLinks, 2000);
            })();
        """.trimIndent()
        
        webView.evaluateJavascript(blockerScript, null)
    }
    
    private fun escapeCssSelector(selector: String): String {
        return selector
            .replace(Regex("[<>\"']"), "")
            .trim()
            .takeIf { it.isNotEmpty() && it.length < 500 }
            ?: ""
    }
    
    private fun escapeJsString(str: String): String {
        return str
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")
    }
    
    private fun injectEarlyProtection() {
        val earlyScript = """
            (function() {
                if (window._clearBrowserEarlyProtection) return;
                window._clearBrowserEarlyProtection = true;
                
                var CLICKJACKING_BEHAVIOR = {
                    MIN_OPACITY_THRESHOLD: 0.15,
                    MIN_ZINDEX_FOR_OVERLAY: 5,
                    MAX_ZINDEX_FOR_LEGITIMATE: 9990,
                    SUSPICIOUS_PORT_PATTERN: /:(8007|8008|8080|8888|2087|2082|2083|2086|2081|2088)\b/,
                    NON_STANDARD_PORT_PATTERN: /:(\d{4,5})\//,
                    DATE_IN_URL_PATTERN: /\d{1,2}[dD]\d+[a-f0-9]+/,
                    RANDOM_CLASS_PATTERN: /^[a-z]{6,12}_[a-z]$/,
                    MAX_FIXED_ELEMENTS_WARNING: 20,
                    createdElementsLog: [],
                    navigationAttempts: []
                };
                
                function analyzeNavigationRisk(url, source, eventType) {
                    if (!url) return { risk: 0, reasons: [] };
                    
                    var risk = 0;
                    var reasons = [];
                    
                    try {
                        var currentHost = window.location.hostname;
                        var currentPort = window.location.port || (window.location.protocol === 'https:' ? '443' : '80');
                        
                        var targetUrl = new URL(url, window.location.href);
                        var targetHost = targetUrl.hostname;
                        var targetPort = targetUrl.port || (targetUrl.protocol === 'https:' ? '443' : '80');
                        
                        if (CLICKJACKING_BEHAVIOR.SUSPICIOUS_PORT_PATTERN.test(url)) {
                            risk += 50;
                            reasons.push('suspicious_port');
                        }
                        
                        if (CLICKJACKING_BEHAVIOR.NON_STANDARD_PORT_PATTERN.test(url) && targetPort !== '80' && targetPort !== '443') {
                            risk += 30;
                            reasons.push('non_standard_port');
                        }
                        
                        if (CLICKJACKING_BEHAVIOR.DATE_IN_URL_PATTERN.test(url)) {
                            risk += 40;
                            reasons.push('date_in_url');
                        }
                        
                        var isSameHost = targetHost === currentHost || 
                            targetHost.endsWith('.' + currentHost) || 
                            currentHost.endsWith('.' + targetHost);
                        
                        if (!isSameHost) {
                            var suspiciousTlds = ['.xyz', '.top', '.club', '.win', '.loan', '.click', '.link', '.work', '.tk', '.ml'];
                            for (var i = 0; i < suspiciousTlds.length; i++) {
                                if (targetHost.endsWith(suspiciousTlds[i])) {
                                    risk += 35;
                                    reasons.push('suspicious_tld');
                                    break;
                                }
                            }
                            
                            var hostParts = targetHost.split('.');
                            if (hostParts.length > 4) {
                                risk += 20;
                                reasons.push('long_subdomain');
                            }
                            
                            var hexPattern = /^[a-f0-9]{10,}/i;
                            if (hexPattern.test(hostParts[0])) {
                                risk += 45;
                                reasons.push('hex_subdomain');
                            }
                        }
                        
                        if (eventType === 'touchend' || eventType === 'touchstart') {
                            risk += 15;
                            reasons.push('touch_event_navigation');
                        }
                        
                        var timeSinceLastNav = CLICKJACKING_BEHAVIOR.navigationAttempts.length > 0 ?
                            Date.now() - CLICKJACKING_BEHAVIOR.navigationAttempts[CLICKJACKING_BEHAVIOR.navigationAttempts.length - 1].time : Infinity;
                        
                        if (timeSinceLastNav < 500) {
                            risk += 25;
                            reasons.push('rapid_navigation');
                        }
                        
                        CLICKJACKING_BEHAVIOR.navigationAttempts.push({
                            url: url,
                            time: Date.now(),
                            source: source
                        });
                        
                        if (CLICKJACKING_BEHAVIOR.navigationAttempts.length > 10) {
                            CLICKJACKING_BEHAVIOR.navigationAttempts.shift();
                        }
                        
                    } catch(e) {
                        risk += 10;
                        reasons.push('parse_error');
                    }
                    
                    return { risk: risk, reasons: reasons };
                }
                
                function isClickjackingElement(el) {
                    if (!el || !el.tagName) return false;
                    if (el.tagName === 'SCRIPT' || el.tagName === 'STYLE' || el.tagName === 'META' || el.tagName === 'LINK' || el.tagName === 'HEAD' || el.tagName === 'HTML') return false;
                    
                    if (el.tagName === 'A' || el.tagName === 'BUTTON' || el.tagName === 'INPUT' || el.tagName === 'SELECT' || el.tagName === 'TEXTAREA' || el.tagName === 'LABEL') return false;
                    
                    var className = (el.className || '').toString().toLowerCase();
                    var id = (el.id || '').toLowerCase();
                    
                    var semanticPatterns = [
                        'header', 'footer', 'nav', 'main', 'content', 'sidebar', 'widget',
                        'title', 'subtitle', 'headline', 'article', 'section', 'container',
                        'wrapper', 'image', 'img', 'video', 'audio', 'player', 'control',
                        'panel', 'modal', 'dialog', 'popup', 'menu', 'dropdown', 'tab',
                        'list', 'item', 'card', 'grid', 'row', 'column', 'cell', 'table',
                        'form', 'input', 'button', 'select', 'label', 'search', 'logo',
                        'icon', 'avatar', 'profile', 'user', 'login', 'logout', 'account',
                        'settings', 'config', 'option', 'theme', 'style', 'layout', 'page',
                        'home', 'about', 'contact', 'help', 'support', 'error', 'warning',
                        'success', 'info', 'message', 'notification', 'loading', 'progress',
                        'status', 'badge', 'tag', 'category', 'filter', 'sort', 'pagination',
                        'breadcrumb', 'left', 'right', 'center', 'top', 'bottom',
                        'news', 'tile', 'slide', 'thumb', 'text', 'desc', 'caption', 'link',
                        'trending', 'popular', 'recommend', 'related', 'similar', 'more',
                        'result', 'answer', 'query', 'bing', 'google', 'baidu'
                    ];
                    
                    for (var i = 0; i < semanticPatterns.length; i++) {
                        if (className.indexOf(semanticPatterns[i]) !== -1 || id.indexOf(semanticPatterns[i]) !== -1) {
                            return false;
                        }
                    }
                    
                    try {
                        var style = window.getComputedStyle(el);
                        var position = style.getPropertyValue('position');
                        var opacity = parseFloat(style.getPropertyValue('opacity'));
                        var visibility = style.getPropertyValue('visibility');
                        var display = style.getPropertyValue('display');
                        var zIndex = parseInt(style.getPropertyValue('z-index')) || 0;
                        var pointerEvents = style.getPropertyValue('pointer-events');
                        
                        if (display === 'none' || visibility === 'hidden') return false;
                        
                        if (position === 'fixed' || position === 'absolute') {
                            if (opacity > 0 && opacity < CLICKJACKING_BEHAVIOR.MIN_OPACITY_THRESHOLD) {
                                if (zIndex >= CLICKJACKING_BEHAVIOR.MIN_ZINDEX_FOR_OVERLAY && 
                                    zIndex < CLICKJACKING_BEHAVIOR.MAX_ZINDEX_FOR_LEGITIMATE) {
                                    
                                    var rect = el.getBoundingClientRect();
                                    if (rect.width < 50 || rect.height < 50) {
                                        return false;
                                    }
                                    
                                    if (/^[a-z]{8,12}$/.test(className) && !/[aeiou]/.test(className)) {
                                        return true;
                                    }
                                }
                            }
                            
                            var rect = el.getBoundingClientRect();
                            var viewportArea = window.innerWidth * window.innerHeight;
                            var elementArea = rect.width * rect.height;
                            
                            if (elementArea > viewportArea * 0.1 && opacity < 0.2 && zIndex > 0) {
                                if (/^[a-z]{8,12}$/.test(className) && !/[aeiou]/.test(className)) {
                                    return true;
                                }
                            }
                        }
                        
                        return false;
                    } catch(e) {
                        return false;
                    }
                }
                
                function checkBatchCreation(className) {
                    if (!className) return false;
                    
                    var match = className.match(CLICKJACKING_BEHAVIOR.RANDOM_CLASS_PATTERN);
                    if (!match) return false;
                    
                    var elements = document.querySelectorAll('[class*="' + className.split('_')[0] + '"]');
                    return elements.length > CLICKJACKING_BEHAVIOR.MAX_FIXED_ELEMENTS_WARNING;
                }
                
                var _originalLocation = window.location;
                var _originalPushState = history.pushState;
                var _originalReplaceState = history.replaceState;
                var _originalOpen = window.open;
                
                history.pushState = function(state, title, url) {
                    var analysis = analyzeNavigationRisk(url, 'pushState', null);
                    if (analysis.risk >= 50) {
                        console.log('[ClearBrowser] Blocked pushState (risk: ' + analysis.risk + '): ' + url + ' - ' + analysis.reasons.join(', '));
                        return;
                    }
                    return _originalPushState.call(history, state, title, url);
                };
                
                history.replaceState = function(state, title, url) {
                    var analysis = analyzeNavigationRisk(url, 'replaceState', null);
                    if (analysis.risk >= 50) {
                        console.log('[ClearBrowser] Blocked replaceState (risk: ' + analysis.risk + '): ' + url + ' - ' + analysis.reasons.join(', '));
                        return;
                    }
                    return _originalReplaceState.call(history, state, title, url);
                };
                
                try {
                    Object.defineProperty(window, 'location', {
                        get: function() { return _originalLocation; },
                        set: function(url) {
                            var analysis = analyzeNavigationRisk(String(url), 'location_setter', null);
                            if (analysis.risk >= 50) {
                                console.log('[ClearBrowser] Blocked location redirect (risk: ' + analysis.risk + '): ' + url);
                                return;
                            }
                            _originalLocation.href = url;
                        },
                        configurable: true
                    });
                } catch(e) {}
                
                window.open = function(url, target, features) {
                    var analysis = analyzeNavigationRisk(url, 'window.open', null);
                    if (analysis.risk >= 50) {
                        console.log('[ClearBrowser] Blocked window.open (risk: ' + analysis.risk + '): ' + url);
                        return null;
                    }
                    return _originalOpen.call(window, url, target, features);
                };
                
                var _originalAddEventListener = EventTarget.prototype.addEventListener;
                EventTarget.prototype.addEventListener = function(type, listener, options) {
                    var el = this;
                    
                    if ((type === 'click' || type === 'touchend' || type === 'touchstart' || type === 'mousedown') && el && el.tagName) {
                        if (isClickjackingElement(el)) {
                            console.log('[ClearBrowser] Blocked event listener on clickjacking element: ' + el.tagName + '.' + (el.className || ''));
                            return;
                        }
                        
                        var className = (el.className || '').toString();
                        if (checkBatchCreation(className)) {
                            console.log('[ClearBrowser] Blocked event listener on batch-created element');
                            return;
                        }
                        
                        var listenerStr = listener ? (listener.toString ? listener.toString() : String(listener)) : '';
                        if (listenerStr.indexOf('location') !== -1 || listenerStr.indexOf('window.open') !== -1) {
                            if (isClickjackingElement(el)) {
                                console.log('[ClearBrowser] Blocked navigation event on hidden element');
                                return;
                            }
                        }
                    }
                    
                    return _originalAddEventListener.call(el, type, listener, options);
                };
                
                var _originalWrite = document.write;
                document.write = function(html) {
                    if (html) {
                        var htmlLower = html.toLowerCase();
                        var hasFixed = htmlLower.indexOf('position:fixed') !== -1 || htmlLower.indexOf('position: fixed') !== -1;
                        var hasLowOpacity = htmlLower.indexOf('opacity:0') !== -1 || htmlLower.indexOf('opacity: 0') !== -1;
                        var hasEventBinding = htmlLower.indexOf('addeventlistener') !== -1 || htmlLower.indexOf('onclick') !== -1;
                        var hasNavigation = htmlLower.indexOf('location') !== -1 || htmlLower.indexOf('window.open') !== -1;
                        
                        if (hasFixed && hasLowOpacity && (hasEventBinding || hasNavigation)) {
                            console.log('[ClearBrowser] Blocked suspicious document.write');
                            return;
                        }
                        
                        var randomClassMatch = html.match(/class=["']([^"']*_[a-z])["']/i);
                        if (randomClassMatch && checkBatchCreation(randomClassMatch[1])) {
                            console.log('[ClearBrowser] Blocked batch element creation via document.write');
                            return;
                        }
                    }
                    return _originalWrite.call(document, html);
                };
                
                console.log('[ClearBrowser] Behavior-based protection activated');
            })();
        """.trimIndent()
        
        webView.evaluateJavascript(earlyScript, null)
    }
    
    private fun injectNovelSiteRedirectBlocker() {
        val blockerScript = """
            (function() {
                if (window.novelRedirectBlocker) return;
                window.novelRedirectBlocker = true;
                
                var blockedClassPrefixes = {};
                var createElementCallCount = {};
                var lastCreateTime = {};
                var rapidCreateThreshold = 30;
                var rapidCreateTimeWindow = 1000;
                var totalDivCreateCount = 0;
                var lastDivCreateTime = 0;
                var divCreateRateLimit = 50;
                var divCreateTimeWindow = 1000;
                var isBlocked = false;
                var blockedScriptPatterns = [];
                
                function getCallerScript() {
                    try {
                        var stack = new Error().stack || '';
                        var lines = stack.split('\n');
                        for (var i = 0; i < lines.length; i++) {
                            var line = lines[i];
                            if (line.indexOf('createElement') === -1 && 
                                line.indexOf('injectNovelSiteRedirectBlocker') === -1 &&
                                line.indexOf('at ') !== -1) {
                                var match = line.match(/(https?:\/\/[^\s:]+|file:\/\/[^\s:]+)/);
                                if (match) {
                                    return match[1].split('/').pop().split('?')[0];
                                }
                            }
                        }
                    } catch(e) {}
                    return 'unknown';
                }
                
                function shouldBlockDivCreation() {
                    var now = Date.now();
                    
                    if (now - lastDivCreateTime > divCreateTimeWindow) {
                        totalDivCreateCount = 0;
                        lastDivCreateTime = now;
                    }
                    
                    totalDivCreateCount++;
                    
                    if (totalDivCreateCount > divCreateRateLimit) {
                        if (!isBlocked) {
                            console.log('[ClearBrowser] Blocked rapid div creation, count: ' + totalDivCreateCount);
                            isBlocked = true;
                        }
                        return true;
                    }
                    
                    return false;
                }
                
                var originalCreateElement = document.createElement.bind(document);
                document.createElement = function(tagName, options) {
                    var upperTag = (tagName || '').toUpperCase();
                    
                    if (upperTag === 'DIV' || upperTag === 'SECTION' || upperTag === 'ASIDE') {
                        if (shouldBlockDivCreation()) {
                            return document.createComment('blocked-ad-element');
                        }
                    }
                    
                    return originalCreateElement(tagName, options);
                };
                
                var originalAppendChild = Element.prototype.appendChild;
                Element.prototype.appendChild = function(child) {
                    try {
                        if (child && child.nodeType === 1) {
                            var tagName = (child.tagName || '').toUpperCase();
                            if (tagName === 'DIV' || tagName === 'SECTION' || tagName === 'ASIDE') {
                                if (isBlocked) {
                                    console.log('[ClearBrowser] Blocked appendChild for div');
                                    return child;
                                }
                            }
                        }
                    } catch(e) {}
                    
                    return originalAppendChild.call(this, child);
                };
                
                var originalInsertBefore = Element.prototype.insertBefore;
                Element.prototype.insertBefore = function(child, reference) {
                    try {
                        if (child && child.nodeType === 1) {
                            var tagName = (child.tagName || '').toUpperCase();
                            if (tagName === 'DIV' || tagName === 'SECTION' || tagName === 'ASIDE') {
                                if (isBlocked) {
                                    console.log('[ClearBrowser] Blocked insertBefore for div');
                                    return child;
                                }
                            }
                        }
                    } catch(e) {}
                    
                    return originalInsertBefore.call(this, child, reference);
                };
                
                var innerHTMLDescriptor = Object.getOwnPropertyDescriptor(Element.prototype, 'innerHTML');
                if (innerHTMLDescriptor && innerHTMLDescriptor.set) {
                    var originalInnerHTMLSetter = innerHTMLDescriptor.set;
                    Object.defineProperty(Element.prototype, 'innerHTML', {
                        set: function(value) {
                            try {
                                if (isBlocked && value && typeof value === 'string') {
                                    var lower = value.toLowerCase();
                                    if (lower.indexOf('<div') !== -1 || lower.indexOf('<section') !== -1 || lower.indexOf('<aside') !== -1) {
                                        console.log('[ClearBrowser] Blocked innerHTML with div');
                                        return;
                                    }
                                }
                            } catch(e) {}
                            return originalInnerHTMLSetter.call(this, value);
                        },
                        get: innerHTMLDescriptor.get
                    });
                }
                
                var originalInsertAdjacentHTML = Element.prototype.insertAdjacentHTML;
                Element.prototype.insertAdjacentHTML = function(position, text) {
                    try {
                        if (isBlocked && text && typeof text === 'string') {
                            var lower = text.toLowerCase();
                            if (lower.indexOf('<div') !== -1 || lower.indexOf('<section') !== -1 || lower.indexOf('<aside') !== -1) {
                                console.log('[ClearBrowser] Blocked insertAdjacentHTML with div');
                                return;
                            }
                        }
                    } catch(e) {}
                    
                    return originalInsertAdjacentHTML.call(this, position, text);
                };
                
                console.log('[ClearBrowser] Element creation interceptor activated');
                
                var CLICKJACKING_CONFIG = {
                    MIN_OPACITY_THRESHOLD: 0.15,
                    MIN_ZINDEX_FOR_OVERLAY: 5,
                    MAX_ZINDEX_FOR_LEGITIMATE: 9990
                };
                
                function isClickjackingElement(el) {
                    if (!el || !el.tagName) return false;
                    if (el.tagName === 'SCRIPT' || el.tagName === 'STYLE' || el.tagName === 'META' || el.tagName === 'LINK' || el.tagName === 'HEAD' || el.tagName === 'HTML') return false;
                    
                    if (el.tagName === 'A' || el.tagName === 'BUTTON' || el.tagName === 'INPUT' || el.tagName === 'SELECT' || el.tagName === 'TEXTAREA' || el.tagName === 'LABEL') return false;
                    
                    var className = (el.className || '').toString().toLowerCase();
                    var id = (el.id || '').toLowerCase();
                    
                    var semanticPatterns = [
                        'header', 'footer', 'nav', 'main', 'content', 'sidebar', 'widget',
                        'title', 'subtitle', 'headline', 'article', 'section', 'container',
                        'wrapper', 'image', 'img', 'video', 'audio', 'player', 'control',
                        'panel', 'modal', 'dialog', 'popup', 'menu', 'dropdown', 'tab',
                        'list', 'item', 'card', 'grid', 'row', 'column', 'cell', 'table',
                        'form', 'input', 'button', 'select', 'label', 'search', 'logo',
                        'icon', 'avatar', 'profile', 'user', 'login', 'logout', 'account',
                        'settings', 'config', 'option', 'theme', 'style', 'layout', 'page',
                        'home', 'about', 'contact', 'help', 'support', 'error', 'warning',
                        'success', 'info', 'message', 'notification', 'loading', 'progress',
                        'status', 'badge', 'tag', 'category', 'filter', 'sort', 'pagination',
                        'breadcrumb', 'left', 'right', 'center', 'top', 'bottom',
                        'news', 'tile', 'slide', 'thumb', 'text', 'desc', 'caption', 'link',
                        'trending', 'popular', 'recommend', 'related', 'similar', 'more',
                        'result', 'answer', 'query', 'bing', 'google', 'baidu'
                    ];
                    
                    for (var i = 0; i < semanticPatterns.length; i++) {
                        if (className.indexOf(semanticPatterns[i]) !== -1 || id.indexOf(semanticPatterns[i]) !== -1) {
                            return false;
                        }
                    }
                    
                    try {
                        var style = window.getComputedStyle(el);
                        var position = style.getPropertyValue('position');
                        var opacity = parseFloat(style.getPropertyValue('opacity'));
                        var visibility = style.getPropertyValue('visibility');
                        var display = style.getPropertyValue('display');
                        var zIndex = parseInt(style.getPropertyValue('z-index')) || 0;
                        
                        if (display === 'none' || visibility === 'hidden') return false;
                        
                        if (position === 'fixed' || position === 'absolute') {
                            if (opacity > 0 && opacity < CLICKJACKING_CONFIG.MIN_OPACITY_THRESHOLD) {
                                if (zIndex >= CLICKJACKING_CONFIG.MIN_ZINDEX_FOR_OVERLAY && 
                                    zIndex < CLICKJACKING_CONFIG.MAX_ZINDEX_FOR_LEGITIMATE) {
                                    
                                    var rect = el.getBoundingClientRect();
                                    if (rect.width < 50 || rect.height < 50) {
                                        return false;
                                    }
                                    
                                    if (/^[a-z]{8,12}$/.test(className) && !/[aeiou]/.test(className)) {
                                        return true;
                                    }
                                }
                            }
                            
                            var rect = el.getBoundingClientRect();
                            var viewportArea = window.innerWidth * window.innerHeight;
                            var elementArea = rect.width * rect.height;
                            
                            if (elementArea > viewportArea * 0.1 && opacity < 0.2 && zIndex > 0) {
                                if (/^[a-z]{8,12}$/.test(className) && !/[aeiou]/.test(className)) {
                                    return true;
                                }
                            }
                        }
                        
                        return false;
                    } catch(e) {
                        return false;
                    }
                }
                
                function removeClickjackingElements() {
                    try {
                        var allElements = document.querySelectorAll('*');
                        var removed = 0;
                        var removedDetails = [];
                        
                        for (var i = allElements.length - 1; i >= 0; i--) {
                            var el = allElements[i];
                            
                            if (isClickjackingElement(el)) {
                                var detail = el.tagName + '.' + (el.className || '').toString().substring(0, 20);
                                removedDetails.push(detail);
                                el.remove();
                                removed++;
                            }
                        }
                        
                        if (removed > 0) {
                            console.log('[ClearBrowser] Removed ' + removed + ' clickjacking elements: ' + removedDetails.slice(0, 5).join(', '));
                        }
                    } catch(e) {}
                }
                
                function scanForBatchPatterns() {
                    var classCounts = {};
                    var allDivs = document.querySelectorAll('div[class]');
                    
                    var semanticPrefixes = [
                        'header', 'footer', 'nav', 'main', 'content', 'sidebar', 'widget',
                        'title', 'subtitle', 'headline', 'article', 'section', 'container',
                        'wrapper', 'image', 'img', 'video', 'audio', 'player', 'control',
                        'panel', 'modal', 'dialog', 'popup', 'menu', 'dropdown', 'tab',
                        'list', 'item', 'card', 'grid', 'row', 'column', 'cell', 'table',
                        'form', 'input', 'button', 'select', 'label', 'search', 'logo',
                        'icon', 'avatar', 'profile', 'user', 'login', 'logout', 'account',
                        'settings', 'config', 'option', 'theme', 'style', 'layout', 'page',
                        'home', 'about', 'contact', 'help', 'support', 'error', 'warning',
                        'success', 'info', 'message', 'notification', 'loading', 'progress',
                        'status', 'badge', 'tag', 'category', 'filter', 'sort', 'pagination',
                        'breadcrumb', 'left', 'right', 'center', 'top', 'bottom', 'cico',
                        'news', 'tile', 'slide', 'thumb', 'text', 'desc', 'caption', 'link'
                    ];
                    
                    function isSemanticPrefix(prefix) {
                        var lower = prefix.toLowerCase().split(' ')[0];
                        for (var i = 0; i < semanticPrefixes.length; i++) {
                            if (lower.indexOf(semanticPrefixes[i]) === 0 || semanticPrefixes[i].indexOf(lower) === 0) {
                                return true;
                            }
                        }
                        if (/^[a-z]{1,5}$/.test(lower)) {
                            return true;
                        }
                        return false;
                    }
                    
                    function isRandomClassName(className) {
                        if (!className) return false;
                        var lower = className.toLowerCase();
                        
                        if (/^[a-z]{7,15}$/.test(lower)) {
                            var vowelCount = (lower.match(/[aeiou]/g) || []).length;
                            var length = lower.length;
                            var vowelRatio = vowelCount / length;
                            
                            if (vowelRatio < 0.35) {
                                return true;
                            }
                            
                            if (/[^aeiou]{4,}/.test(lower)) {
                                return true;
                            }
                        }
                        
                        if (/^[a-z]{6,12}_[a-z]$/i.test(className)) {
                            return true;
                        }
                        
                        return false;
                    }
                    
                    for (var i = 0; i < allDivs.length; i++) {
                        var className = allDivs[i].className;
                        if (className && typeof className === 'string') {
                            if (!isRandomClassName(className)) {
                                continue;
                            }
                            
                            var prefix = className.split('_')[0].split(' ')[0];
                            if (prefix.length >= 6 && !isSemanticPrefix(prefix)) {
                                classCounts[prefix] = (classCounts[prefix] || 0) + 1;
                            }
                        }
                    }
                    
                    var suspiciousBatches = [];
                    for (var prefix in classCounts) {
                        if (classCounts[prefix] > 10) {
                            suspiciousBatches.push(prefix);
                        }
                    }
                    
                    if (suspiciousBatches.length > 0) {
                        console.log('[ClearBrowser] Detected batch-created elements: ' + suspiciousBatches.join(', '));
                        for (var i = 0; i < suspiciousBatches.length; i++) {
                            var elements = document.querySelectorAll('[class^="' + suspiciousBatches[i] + '"]');
                            for (var j = 0; j < elements.length; j++) {
                                var el = elements[j];
                                if (isClickjackingElement(el)) {
                                    el.remove();
                                    continue;
                                }
                                
                                try {
                                    var style = window.getComputedStyle(el);
                                    var display = style.getPropertyValue('display');
                                    var visibility = style.getPropertyValue('visibility');
                                    
                                    if (display === 'none' || visibility === 'hidden') continue;
                                    
                                    var position = style.getPropertyValue('position');
                                    if (position === 'fixed' || position === 'absolute') {
                                        el.remove();
                                        console.log('[ClearBrowser] Removed batch ad element: ' + el.tagName + '.' + suspiciousBatches[i]);
                                        continue;
                                    }
                                    
                                    var links = el.querySelectorAll('a[href]');
                                    if (links.length > 0) {
                                        el.remove();
                                        console.log('[ClearBrowser] Removed batch ad container with links: ' + el.tagName + '.' + suspiciousBatches[i]);
                                        continue;
                                    }
                                    
                                    var images = el.querySelectorAll('img');
                                    if (images.length > 0) {
                                        el.remove();
                                        console.log('[ClearBrowser] Removed batch ad container with images: ' + el.tagName + '.' + suspiciousBatches[i]);
                                        continue;
                                    }
                                    
                                    var textContent = (el.textContent || '').trim();
                                    if (textContent.length < 20) {
                                        var rect = el.getBoundingClientRect();
                                        if (rect.width > 100 || rect.height > 50) {
                                            el.remove();
                                            console.log('[ClearBrowser] Removed empty batch ad container: ' + el.tagName + '.' + suspiciousBatches[i]);
                                        }
                                    }
                                } catch(e) {}
                            }
                        }
                    }
                }
                
                setTimeout(function() {
                    removeClickjackingElements();
                    scanForBatchPatterns();
                }, 100);
                
                var scanScheduled = false;
                function scheduleScan() {
                    if (scanScheduled) return;
                    scanScheduled = true;
                    
                    if (window.requestIdleCallback) {
                        requestIdleCallback(function() {
                            removeClickjackingElements();
                            scanForBatchPatterns();
                            scanScheduled = false;
                        }, { timeout: 1000 });
                    } else {
                        setTimeout(function() {
                            removeClickjackingElements();
                            scanForBatchPatterns();
                            scanScheduled = false;
                        }, 100);
                    }
                }
                
                setInterval(function() {
                    scheduleScan();
                }, 5000);
                
                var observer = new MutationObserver(function(mutations) {
                    var hasSuspiciousChanges = false;
                    var immediateRemove = [];
                    
                    for (var i = 0; i < mutations.length; i++) {
                        var mutation = mutations[i];
                        if (mutation.type === 'childList' && mutation.addedNodes.length > 0) {
                            for (var j = 0; j < mutation.addedNodes.length; j++) {
                                var node = mutation.addedNodes[j];
                                if (node.nodeType === 1 && (node.tagName === 'DIV' || node.tagName === 'A' || node.tagName === 'SECTION' || node.tagName === 'ASIDE')) {
                                    var style = node.getAttribute && node.getAttribute('style');
                                    if (style && style.indexOf('position:fixed') !== -1 && style.indexOf('opacity') !== -1) {
                                        hasSuspiciousChanges = true;
                                        break;
                                    }
                                    
                                    var className = (node.className || '').toString();
                                    if (className && /^[a-z]{8,12}$/i.test(className)) {
                                        var lower = className.toLowerCase();
                                        var hasVowel = /[aeiou]/.test(lower);
                                        var hasConsonantCluster = /[^aeiou]{3,}/.test(lower);
                                        
                                        if (!hasVowel || hasConsonantCluster) {
                                            try {
                                                var computedStyle = window.getComputedStyle(node);
                                                var position = computedStyle.getPropertyValue('position');
                                                if (position === 'fixed' || position === 'absolute') {
                                                    immediateRemove.push(node);
                                                    console.log('[ClearBrowser] Immediate remove suspicious element: ' + node.tagName + '.' + className);
                                                } else {
                                                    hasSuspiciousChanges = true;
                                                }
                                            } catch(e) {
                                                hasSuspiciousChanges = true;
                                            }
                                        }
                                    }
                                    
                                    if (/^[a-z]{6,12}_[a-z]$/i.test(className)) {
                                        hasSuspiciousChanges = true;
                                    }
                                }
                            }
                        }
                        if (hasSuspiciousChanges) break;
                    }
                    
                    for (var i = 0; i < immediateRemove.length; i++) {
                        try {
                            immediateRemove[i].remove();
                        } catch(e) {}
                    }
                    
                    if (hasSuspiciousChanges) {
                        removeClickjackingElements();
                        scanForBatchPatterns();
                    }
                });
                
                if (document.body) {
                    observer.observe(document.body, {
                        childList: true,
                        subtree: true
                    });
                } else {
                    document.addEventListener('DOMContentLoaded', function() {
                        observer.observe(document.body, {
                            childList: true,
                            subtree: true
                        });
                    });
                }
                
                console.log('[ClearBrowser] Clickjacking remover activated');
            })();
        """.trimIndent()
        
        webView.evaluateJavascript(blockerScript, null)
    }

    private fun injectBehaviorProtection() {
        val script = behaviorFeatureDetector.getProtectionScript()
        webView.evaluateJavascript(script, null)
        DebugLog.d(LogTags.WEBVIEW) { "Behavior protection injected" }
        
        injectFraudDetection()
    }
    
    private fun injectFraudDetection() {
        val script = fraudContentDetector.getDetectionScript()
        webView.evaluateJavascript(script, null)
        DebugLog.d(LogTags.WEBVIEW) { "Fraud detection injected" }
    }
    
    private fun scanAndRemoveClickjacking() {
        val detectionScript = DomFeatureDetector.getDetectionScript()
        webView.evaluateJavascript(detectionScript) { result ->
            val analysis = DomFeatureDetector.parseResult(result)
            if (analysis.isClickjacking || analysis.isHiddenLink) {
                DebugLog.w(LogTags.WEBVIEW) { 
                    "Detected threats: clickjacking=${analysis.isClickjacking}, hiddenLinks=${analysis.isHiddenLink}, risk=${analysis.riskScore}"
                }
                
                if (analysis.isClickjacking) {
                    removeClickjackingElements()
                }
                
                if (analysis.isHiddenLink) {
                    val hiddenLinkCount = analysis.reasons.count { reason -> reason.startsWith("hidden_link") }
                    onHiddenLinksFound?.invoke(hiddenLinkCount)
                }
            }
        }
        
        webView.postDelayed({
            removeClickjackingElements()
        }, 1000)
    }
    
    private fun removeClickjackingElements() {
        val removalScript = DomFeatureDetector.getRemovalScript()
        webView.evaluateJavascript(removalScript) { result ->
            val count = result.toIntOrNull() ?: 0
            if (count > 0) {
                DebugLog.d(LogTags.WEBVIEW) { "Removed $count clickjacking elements" }
            }
        }
    }

    private fun updateSecurityStatus(url: String?) {
        if (url == null) {
            onSecurityStatusChanged?.invoke(SecurityStatus.UNKNOWN)
            return
        }
        
        val isHttps = url.startsWith("https://")
        val isMalicious = maliciousLinkDetector?.isMalicious(url) == true
        
        val status = when {
            isMalicious -> SecurityStatus.DANGER
            !isHttps -> SecurityStatus.WARNING
            else -> SecurityStatus.SAFE
        }
        
        DebugLog.d(LogTags.WEBVIEW) { 
            "Security status for $url: $status (https=$isHttps, malicious=$isMalicious)"
        }
        
        onSecurityStatusChanged?.invoke(status)
    }

    private fun isPunycodeDomain(url: String): Boolean {
        return try {
            val uri = java.net.URI(url)
            val host = uri.host ?: return false
            host.contains("xn--") || host.contains("--")
        } catch (e: Exception) {
            false
        }
    }

    private fun createEmptyResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "utf-8",
            "".byteInputStream()
        )
    }

    fun loadUrl(url: String) {
        val finalUrl = if (!url.startsWith("http://") && !url.startsWith("https://")) {
            if (url.contains(".") && !url.contains(" ")) {
                "https://$url"
            } else {
                "https://www.bing.com/search?q=${java.net.URLEncoder.encode(url, "UTF-8")}"
            }
        } else {
            url
        }
        
        DebugLog.d(LogTags.WEBVIEW) { "Loading URL: $finalUrl" }
        webView.loadUrl(finalUrl)
    }

    fun goBack(): Boolean {
        val canGoBack = webView.canGoBack()
        DebugLog.v(LogTags.WEBVIEW) { "goBack: canGoBack=$canGoBack" }
        
        return if (canGoBack) {
            webView.goBack()
            true
        } else {
            false
        }
    }

    fun goForward(): Boolean {
        val canGoForward = webView.canGoForward()
        DebugLog.v(LogTags.WEBVIEW) { "goForward: canGoForward=$canGoForward" }
        
        return if (canGoForward) {
            webView.goForward()
            true
        } else {
            false
        }
    }

    fun reload() {
        DebugLog.d(LogTags.WEBVIEW) { "Reloading page" }
        webView.reload()
    }

    fun stopLoading() {
        DebugLog.d(LogTags.WEBVIEW) { "Stopping page load" }
        webView.stopLoading()
    }

    fun clearHistory() {
        DebugLog.d(LogTags.WEBVIEW) { "Clearing history" }
        webView.clearHistory()
    }

    fun clearCache(includeDiskFiles: Boolean = true) {
        DebugLog.d(LogTags.WEBVIEW) { "Clearing cache (includeDiskFiles=$includeDiskFiles)" }
        webView.clearCache(includeDiskFiles)
    }

    fun getCurrentUrl(): String? = webView.url

    fun getCurrentTitle(): String? = webView.title

    fun canGoBack(): Boolean = webView.canGoBack()

    fun canGoForward(): Boolean = webView.canGoForward()
    
    fun capturePreview(): Bitmap? {
        return try {
            val width = webView.width
            val height = webView.height
            
            if (width <= 0 || height <= 0) return null
            
            webView.post {
                try {
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
                    val canvas = android.graphics.Canvas(bitmap)
                    webView.draw(canvas)
                } catch (e: Exception) {
                    DebugLog.e(LogTags.WEBVIEW) { "Failed to capture preview: ${e.message}" }
                }
            }
            
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
            val canvas = android.graphics.Canvas(bitmap)
            canvas.drawColor(android.graphics.Color.WHITE)
            webView.draw(canvas)
            
            val newWidth = 300
            val newHeight = (height * newWidth.toFloat() / width).toInt()
            
            Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
        } catch (e: Exception) {
            DebugLog.e(LogTags.WEBVIEW) { "Failed to capture preview: ${e.message}" }
            null
        }
    }

    fun evaluateJavascript(script: String, callback: ValueCallback<String>?) {
        DebugLog.v(LogTags.WEBVIEW) { "Evaluating JavaScript (${script.length} chars)" }
        webView.evaluateJavascript(script, callback)
    }

    fun enterSelectionMode() {
        DebugLog.d(LogTags.WEBVIEW) { "Entering element selection mode" }
        val script = """
            if (typeof ElementSelector !== 'undefined') {
                ElementSelector.start();
            }
        """.trimIndent()
        webView.evaluateJavascript(script, null)
    }

    fun exitSelectionMode() {
        DebugLog.d(LogTags.WEBVIEW) { "Exiting element selection mode" }
        val script = """
            if (typeof ElementSelector !== 'undefined') {
                ElementSelector.stop();
            }
        """.trimIndent()
        webView.evaluateJavascript(script, null)
    }

    fun debugPageContent(callback: (String) -> Unit) {
        val script = """
            (function() {
                try {
                    var result = {
                        url: window.location.href,
                        title: document.title,
                        bodyEvents: [],
                        suspiciousScripts: [],
                        hiddenLinks: [],
                        onclickElements: [],
                        bottomElements: [],
                        fixedPositionElements: [],
                        bodyHTML: ''
                    };
                    
                    var body = document.body;
                    if (body) {
                        var attrs = body.attributes;
                        for (var i = 0; i < attrs.length; i++) {
                            result.bodyEvents.push({
                                name: attrs[i].name,
                                value: (attrs[i].value || '').substring(0, 200)
                            });
                        }
                        
                        result.bodyHTML = body.outerHTML.substring(0, 5000);
                    }
                    
                    var scripts = document.querySelectorAll('script');
                    for (var i = 0; i < scripts.length; i++) {
                        var content = scripts[i].textContent || scripts[i].innerHTML || '';
                        if (content.length > 0) {
                            var suspicious = false;
                            var suspiciousPatterns = ['onclick', 'window.location', 'location.href', 'location.replace', 
                                'window.open', 'document.write', 'eval(', 'setTimeout', 'setInterval',
                                'addEventListener', 'click', 'touchstart', 'touchend'];
                            var matchedPatterns = [];
                            for (var j = 0; j < suspiciousPatterns.length; j++) {
                                if (content.indexOf(suspiciousPatterns[j]) !== -1) {
                                    suspicious = true;
                                    matchedPatterns.push(suspiciousPatterns[j]);
                                }
                            }
                            if (suspicious) {
                                result.suspiciousScripts.push({
                                    src: scripts[i].src || 'inline',
                                    patterns: matchedPatterns,
                                    preview: content.substring(0, 500)
                                });
                            }
                        }
                    }
                    
                    var links = document.querySelectorAll('a[href]');
                    for (var i = 0; i < links.length; i++) {
                        var link = links[i];
                        try {
                            var style = window.getComputedStyle(link);
                            var rect = link.getBoundingClientRect();
                            if (style.display === 'none' || style.visibility === 'hidden' || 
                                parseFloat(style.opacity) === 0 || rect.width <= 1 || rect.height <= 1) {
                                result.hiddenLinks.push({
                                    href: link.href,
                                    text: (link.textContent || '').substring(0, 50),
                                    display: style.display,
                                    visibility: style.visibility,
                                    opacity: style.opacity,
                                    width: rect.width,
                                    height: rect.height
                                });
                            }
                        } catch(e) {}
                    }
                    
                    var onclickEls = document.querySelectorAll('[onclick]');
                    for (var i = 0; i < onclickEls.length; i++) {
                        var el = onclickEls[i];
                        result.onclickElements.push({
                            tag: el.tagName,
                            id: el.id || '',
                            className: el.className || '',
                            onclick: (el.getAttribute('onclick') || '').substring(0, 200)
                        });
                    }
                    
                    var viewportHeight = window.innerHeight;
                    var viewportWidth = window.innerWidth;
                    var allElements = document.querySelectorAll('*');
                    
                    for (var i = 0; i < allElements.length; i++) {
                        var el = allElements[i];
                        try {
                            var style = window.getComputedStyle(el);
                            var rect = el.getBoundingClientRect();
                            var position = style.position;
                            
                            if (position === 'fixed' || position === 'absolute') {
                                var zIndex = parseInt(style.zIndex) || 0;
                                var bottom = style.bottom;
                                var top = style.top;
                                
                                result.fixedPositionElements.push({
                                    tag: el.tagName,
                                    id: el.id || '',
                                    className: (el.className || '').toString().substring(0, 100),
                                    position: position,
                                    zIndex: zIndex,
                                    bottom: bottom,
                                    top: top,
                                    left: style.left,
                                    right: style.right,
                                    width: rect.width,
                                    height: rect.height,
                                    display: style.display,
                                    visibility: style.visibility,
                                    opacity: style.opacity,
                                    backgroundColor: style.backgroundColor,
                                    pointerEvents: style.pointerEvents,
                                    href: el.href || '',
                                    onclick: el.getAttribute('onclick') || ''
                                });
                            }
                            
                            if (rect.top >= viewportHeight - 200 && rect.top <= viewportHeight + 200) {
                                result.bottomElements.push({
                                    tag: el.tagName,
                                    id: el.id || '',
                                    className: (el.className || '').toString().substring(0, 100),
                                    position: style.position,
                                    zIndex: style.zIndex,
                                    width: rect.width,
                                    height: rect.height,
                                    top: rect.top,
                                    left: rect.left,
                                    display: style.display,
                                    visibility: style.visibility,
                                    opacity: style.opacity,
                                    backgroundColor: style.backgroundColor,
                                    href: el.href || '',
                                    onclick: el.getAttribute('onclick') || '',
                                    cursor: style.cursor,
                                    pointerEvents: style.pointerEvents
                                });
                            }
                        } catch(e) {}
                    }
                    
                    return JSON.stringify(result);
                } catch(e) {
                    return JSON.stringify({error: e.message, stack: e.stack});
                }
            })();
        """.trimIndent()
        
        webView.evaluateJavascript(script) { result ->
            try {
                var unescaped = result
                if (unescaped == "null") {
                    callback("JavaScript returned null - page may not be loaded")
                    return@evaluateJavascript
                }
                unescaped = unescaped
                    .replace("^\"".toRegex(), "")
                    .replace("\"$".toRegex(), "")
                    .replace("\\n", "\n")
                    .replace("\\t", "\t")
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")
                callback(unescaped)
            } catch (e: Exception) {
                callback("Error parsing result: ${e.message}\nRaw: $result")
            }
        }
    }

    fun cleanup() {
        DebugLog.d(LogTags.WEBVIEW) { "Cleaning up WebView" }
        webView.stopLoading()
        webView.settings.javaScriptEnabled = false
        webView.clearHistory()
        webView.clearCache(true)
        webView.loadUrl("about:blank")
        webView.onPause()
        webView.removeAllViews()
        webView.destroy()
    }

    private class EmptyJsObject
}
