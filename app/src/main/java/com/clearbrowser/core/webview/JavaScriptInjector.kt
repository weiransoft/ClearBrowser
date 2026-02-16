package com.clearbrowser.core.webview

import android.content.Context
import android.webkit.WebView
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags

class JavaScriptInjector(private val context: Context) {

    fun injectAdBlockerScript(webView: WebView, pageUrl: String) {
        val script = buildAdBlockerScript(pageUrl)
        executeScript(webView, script, "AdBlocker")
    }

    fun injectHiddenLinkBlockerScript(webView: WebView) {
        val script = buildHiddenLinkBlockerScript()
        executeScript(webView, script, "HiddenLinkBlocker")
    }

    fun injectReadingModeScript(webView: WebView) {
        val script = buildReadingModeScript()
        executeScript(webView, script, "ReadingMode")
    }

    fun injectContentExtractorScript(webView: WebView, callbackName: String) {
        val script = buildContentExtractorScript(callbackName)
        executeScript(webView, script, "ContentExtractor")
    }

    fun injectElementSelectorScript(webView: WebView) {
        val script = buildElementSelectorScript()
        executeScript(webView, script, "ElementSelector")
    }

    private fun executeScript(webView: WebView, script: String, tag: String) {
        try {
            webView.evaluateJavascript(script) { result ->
                DebugLog.d(LogTags.WEBVIEW) { "$tag script executed: ${result.take(100)}" }
            }
        } catch (e: Exception) {
            DebugLog.e(LogTags.WEBVIEW, "Failed to inject $tag script", e)
        }
    }

    private fun buildAdBlockerScript(pageUrl: String): String {
        return """
            (function() {
                'use strict';
                
                var whitelistPatterns = [
                    'content', 'article', 'main', 'post', 'entry', 'text', 'body',
                    'chapter', 'novel', 'story', 'read', 'page-content', 'main-content',
                    'nav', 'menu', 'header', 'footer', 'sidebar', 'widget',
                    'button', 'btn', 'link', 'item', 'list', 'dropdown',
                    'modal', 'dialog', 'popup-menu', 'context-menu', 'toolbar',
                    'search', 'form', 'input', 'select', 'option'
                ];
                
                var adKeywords = [
                    'ad-', 'ads-', 'adv-', 'advert-', 'advertisement-',
                    'banner', 'promo', 'sponsor', 'commercial',
                    'doubleclick', 'googlesyndication', 'googleadservices',
                    'adserver', 'advertising', 'affiliate'
                ];
                
                function isWhitelisted(element) {
                    var className = (element.className || '').toString().toLowerCase();
                    var id = (element.id || '').toLowerCase();
                    var allClasses = className.split(/\s+/);
                    
                    for (var i = 0; i < whitelistPatterns.length; i++) {
                        var pattern = whitelistPatterns[i];
                        if (className.indexOf(pattern) !== -1 || id.indexOf(pattern) !== -1) {
                            return true;
                        }
                        for (var j = 0; j < allClasses.length; j++) {
                            if (allClasses[j].indexOf(pattern) !== -1) {
                                return true;
                            }
                        }
                    }
                    return false;
                }
                
                function isAdElement(element) {
                    var className = (element.className || '').toString().toLowerCase();
                    var id = (element.id || '').toLowerCase();
                    
                    for (var i = 0; i < adKeywords.length; i++) {
                        var keyword = adKeywords[i];
                        if (className.indexOf(keyword) !== -1 || id.indexOf(keyword) !== -1) {
                            return !isWhitelisted(element);
                        }
                    }
                    
                    var style = window.getComputedStyle(element);
                    if (style.position === 'fixed' || style.position === 'sticky') {
                        var rect = element.getBoundingClientRect();
                        if (rect.height < 150 && rect.width > window.innerWidth * 0.7) {
                            var textContent = element.textContent || '';
                            if (textContent.length < 50) {
                                return !isWhitelisted(element);
                            }
                        }
                    }
                    
                    return false;
                }
                
                function hideAdElements() {
                    var elements = document.querySelectorAll('*');
                    var hiddenCount = 0;
                    
                    for (var i = 0; i < elements.length; i++) {
                        var el = elements[i];
                        if (isAdElement(el)) {
                            el.style.setProperty('display', 'none', 'important');
                            el.style.setProperty('visibility', 'hidden', 'important');
                            el.setAttribute('data-adblock-hidden', 'true');
                            hiddenCount++;
                        }
                    }
                    
                    return hiddenCount;
                }
                
                function removeEmptyContainers() {
                    var containers = document.querySelectorAll('div, section, aside, article');
                    var removedCount = 0;
                    
                    for (var i = 0; i < containers.length; i++) {
                        var container = containers[i];
                        if (container.getAttribute('data-adblock-hidden') === 'true') continue;
                        
                        var children = container.children;
                        var hasVisibleContent = false;
                        
                        for (var j = 0; j < children.length; j++) {
                            var child = children[j];
                            if (child.getAttribute('data-adblock-hidden') !== 'true') {
                                hasVisibleContent = true;
                                break;
                            }
                        }
                        
                        var textContent = (container.textContent || '').trim();
                        if (!hasVisibleContent && textContent.length < 10) {
                            var style = window.getComputedStyle(container);
                            if (parseInt(style.height) > 100 || parseInt(style.minHeight) > 100) {
                                container.style.setProperty('display', 'none', 'important');
                                removedCount++;
                            }
                        }
                    }
                    
                    return removedCount;
                }
                
                function blockPopups() {
                    var originalOpen = window.open;
                    window.open = function(url, name, specs) {
                        var blockedKeywords = ['ad', 'promo', 'sponsor', 'popup'];
                        var urlLower = (url || '').toLowerCase();
                        
                        for (var i = 0; i < blockedKeywords.length; i++) {
                            if (urlLower.indexOf(blockedKeywords[i]) !== -1) {
                                console.log('[AdBlocker] Blocked popup:', url);
                                return null;
                            }
                        }
                        
                        return originalOpen.call(window, url, name, specs);
                    };
                }
                
                var hiddenAds = hideAdElements();
                var removedContainers = removeEmptyContainers();
                blockPopups();
                
                console.log('[AdBlocker] Hidden ' + hiddenAds + ' ad elements, removed ' + removedContainers + ' empty containers');
                
                var observer = new MutationObserver(function(mutations) {
                    mutations.forEach(function(mutation) {
                        if (mutation.addedNodes) {
                            mutation.addedNodes.forEach(function(node) {
                                if (node.nodeType === 1 && isAdElement(node)) {
                                    node.style.setProperty('display', 'none', 'important');
                                    node.setAttribute('data-adblock-hidden', 'true');
                                }
                            });
                        }
                    });
                });
                
                observer.observe(document.body || document.documentElement, {
                    childList: true,
                    subtree: true
                });
                
                return 'AdBlocker initialized: ' + hiddenAds + ' ads hidden';
            })();
        """.trimIndent()
    }

    private fun buildHiddenLinkBlockerScript(): String {
        return """
            (function() {
                'use strict';
                
                var suspiciousPatterns = [
                    'casino', 'gambl', 'betting', 'poker', 'slot',
                    'porn', 'xxx', 'adult', 'sex', 'nude',
                    'viagra', 'cialis', 'pharmacy', 'meds',
                    'loan', 'credit', 'debt', 'mortgage',
                    'weight', 'diet', 'slim', 'lose',
                    'crypto', 'bitcoin', 'forex', 'trading',
                    'hack', 'crack', 'keygen', 'warez', 'torrent',
                    'essay', 'dissertation', 'homework', 'writing-service'
                ];
                
                var suspiciousDomains = [
                    'nsykxwf', 'kjtzwde', 'qxyz', 'abcxyz',
                    'click', 'go.', 'jump.', 'redirect.', 'trk.',
                    'aff.', 'affiliate.', 'promo.', 'offer.'
                ];
                
                function isSuspiciousUrl(url) {
                    if (!url) return false;
                    var urlLower = url.toLowerCase();
                    
                    for (var i = 0; i < suspiciousPatterns.length; i++) {
                        if (urlLower.indexOf(suspiciousPatterns[i]) !== -1) {
                            return true;
                        }
                    }
                    
                    for (var i = 0; i < suspiciousDomains.length; i++) {
                        if (urlLower.indexOf(suspiciousDomains[i]) !== -1) {
                            return true;
                        }
                    }
                    
                    return false;
                }
                
                function processLinks() {
                    var links = document.querySelectorAll('a[href]');
                    var hiddenCount = 0;
                    
                    links.forEach(function(link) {
                        var href = link.getAttribute('href') || '';
                        var style = link.getAttribute('style') || '';
                        var className = (link.className || '').toString().toLowerCase();
                        
                        var isHidden = style.indexOf('display:none') !== -1 ||
                                       style.indexOf('display: none') !== -1 ||
                                       style.indexOf('visibility:hidden') !== -1 ||
                                       style.indexOf('visibility: hidden') !== -1 ||
                                       style.indexOf('opacity:0') !== -1 ||
                                       style.indexOf('opacity: 0') !== -1 ||
                                       className.indexOf('hidden') !== -1;
                        
                        if (isHidden && isSuspiciousUrl(href)) {
                            link.removeAttribute('href');
                            link.setAttribute('data-hidden-link-blocked', 'true');
                            hiddenCount++;
                        }
                        
                        if (!isHidden && isSuspiciousUrl(href)) {
                            var rect = link.getBoundingClientRect();
                            if (rect.width < 5 || rect.height < 5) {
                                link.removeAttribute('href');
                                link.setAttribute('data-hidden-link-blocked', 'true');
                                hiddenCount++;
                            }
                        }
                    });
                    
                    return hiddenCount;
                }
                
                function removeInvisibleIframes() {
                    var iframes = document.querySelectorAll('iframe');
                    var removedCount = 0;
                    
                    iframes.forEach(function(iframe) {
                        var style = window.getComputedStyle(iframe);
                        var rect = iframe.getBoundingClientRect();
                        
                        if (style.display === 'none' || 
                            style.visibility === 'hidden' ||
                            style.opacity === '0' ||
                            rect.width < 5 || rect.height < 5) {
                            
                            var src = iframe.src || '';
                            if (isSuspiciousUrl(src)) {
                                iframe.parentNode.removeChild(iframe);
                                removedCount++;
                            }
                        }
                    });
                    
                    return removedCount;
                }
                
                var hiddenLinks = processLinks();
                var removedIframes = removeInvisibleIframes();
                
                console.log('[HiddenLinkBlocker] Blocked ' + hiddenLinks + ' hidden links, removed ' + removedIframes + ' suspicious iframes');
                
                return 'HiddenLinkBlocker initialized: ' + hiddenLinks + ' links blocked';
            })();
        """.trimIndent()
    }

    private fun buildReadingModeScript(): String {
        return """
            (function() {
                'use strict';
                
                function extractMainContent() {
                    var candidates = document.querySelectorAll('article, .article, .content, .post, .entry, main, #main, .main');
                    var bestCandidate = null;
                    var bestScore = 0;
                    
                    candidates.forEach(function(candidate) {
                        var textLength = (candidate.textContent || '').length;
                        var paragraphCount = candidate.querySelectorAll('p').length;
                        var score = textLength + paragraphCount * 100;
                        
                        if (score > bestScore) {
                            bestScore = score;
                            bestCandidate = candidate;
                        }
                    });
                    
                    return bestCandidate;
                }
                
                function enableReadingMode() {
                    var mainContent = extractMainContent();
                    if (!mainContent) return 'No main content found';
                    
                    document.body.innerHTML = '';
                    
                    var container = document.createElement('div');
                    container.style.cssText = 'max-width:800px;margin:0 auto;padding:20px;font-family:Georgia,serif;font-size:18px;line-height:1.8;color:#333;background:#fff;';
                    
                    var title = document.createElement('h1');
                    title.textContent = document.title;
                    title.style.cssText = 'font-size:28px;margin-bottom:20px;color:#222;';
                    container.appendChild(title);
                    
                    var content = mainContent.cloneNode(true);
                    container.appendChild(content);
                    
                    document.body.appendChild(container);
                    document.body.style.background = '#f5f5f5';
                    
                    return 'Reading mode enabled';
                }
                
                return enableReadingMode();
            })();
        """.trimIndent()
    }

    private fun buildContentExtractorScript(callbackName: String): String {
        return """
            (function() {
                'use strict';
                
                function extractChapterLinks() {
                    var links = [];
                    var patterns = [
                        /第[零一二三四五六七八九十百千万0-9]+[章节回集]/,
                        /Chapter\s*\d+/i,
                        /\d+[\.\、]\s*.+/,
                        /[0-9]+\.txt/
                    ];
                    
                    var allLinks = document.querySelectorAll('a[href]');
                    
                    allLinks.forEach(function(link) {
                        var text = (link.textContent || '').trim();
                        var href = link.getAttribute('href') || '';
                        
                        for (var i = 0; i < patterns.length; i++) {
                            if (patterns[i].test(text) || patterns[i].test(href)) {
                                links.push({
                                    title: text,
                                    url: href
                                });
                                break;
                            }
                        }
                    });
                    
                    return links;
                }
                
                function extractArticleContent() {
                    var article = document.querySelector('article') || 
                                  document.querySelector('.article') ||
                                  document.querySelector('.content') ||
                                  document.querySelector('main');
                    
                    if (!article) return null;
                    
                    return {
                        title: document.title,
                        content: article.textContent,
                        html: article.innerHTML
                    };
                }
                
                var chapters = extractChapterLinks();
                var article = extractArticleContent();
                
                var result = {
                    chapters: chapters,
                    article: article,
                    url: window.location.href,
                    title: document.title
                };
                
                if (window.$callbackName) {
                    window.$callbackName(JSON.stringify(result));
                }
                
                return JSON.stringify(result);
            })();
        """.trimIndent()
    }

    private fun buildElementSelectorScript(): String {
        return """
            (function() {
                'use strict';
                
                var selectedElement = null;
                var overlay = null;
                
                function createOverlay() {
                    overlay = document.createElement('div');
                    overlay.id = 'element-selector-overlay';
                    overlay.style.cssText = 'position:fixed;top:0;left:0;right:0;bottom:0;background:rgba(0,0,0,0.3);pointer-events:none;z-index:999999;';
                    document.body.appendChild(overlay);
                }
                
                function highlightElement(element) {
                    if (!overlay) createOverlay();
                    
                    var rect = element.getBoundingClientRect();
                    overlay.style.left = rect.left + 'px';
                    overlay.style.top = rect.top + 'px';
                    overlay.style.width = rect.width + 'px';
                    overlay.style.height = rect.height + 'px';
                    overlay.style.background = 'rgba(0,123,255,0.3)';
                    overlay.style.border = '2px solid #007bff';
                }
                
                function getSelector(element) {
                    if (element.id) {
                        return '#' + CSS.escape(element.id);
                    }
                    
                    var path = [];
                    var current = element;
                    
                    while (current && current !== document.body) {
                        var selector = current.tagName.toLowerCase();
                        
                        if (current.id) {
                            selector = '#' + CSS.escape(current.id);
                            path.unshift(selector);
                            break;
                        }
                        
                        if (current.className && typeof current.className === 'string') {
                            var classes = current.className.split(/\s+/).filter(function(c) {
                                return c && !c.match(/^[0-9]/) && c.length < 30;
                            });
                            if (classes.length > 0) {
                                selector += '.' + classes.slice(0, 2).map(function(c) {
                                    return CSS.escape(c);
                                }).join('.');
                            }
                        }
                        
                        var siblings = current.parentNode ? current.parentNode.children : [];
                        var index = 0;
                        for (var i = 0; i < siblings.length; i++) {
                            if (siblings[i] === current) break;
                            if (siblings[i].tagName === current.tagName) index++;
                        }
                        
                        if (siblings.length > 1) {
                            selector += ':nth-of-type(' + (index + 1) + ')';
                        }
                        
                        path.unshift(selector);
                        current = current.parentNode;
                    }
                    
                    return path.join(' > ');
                }
                
                function generateSuggestedRules(element, selector) {
                    var rules = [];
                    var tagName = element.tagName.toLowerCase();
                    var id = element.id || null;
                    var className = (typeof element.className === 'string') ? element.className : null;
                    var src = element.src || element.getAttribute('src') || '';
                    var href = element.href || element.getAttribute('href') || '';
                    var dataSrc = element.getAttribute('data-src') || '';
                    
                    if (id) {
                        rules.push({
                            type: 'css',
                            rule: tagName + '#' + CSS.escape(id),
                            description: '通过ID隐藏此元素'
                        });
                    }
                    
                    if (className && typeof className === 'string') {
                        var classes = className.split(/\s+/).filter(function(c) {
                            return c && c.length > 2 && c.length < 30 && !c.match(/^[0-9]/);
                        });
                        
                        classes.slice(0, 3).forEach(function(cls) {
                            rules.push({
                                type: 'css',
                                rule: tagName + '.' + CSS.escape(cls),
                                description: '通过类名 .' + cls + ' 隐藏此类元素'
                            });
                        });
                    }
                    
                    if (src || dataSrc) {
                        var imgUrl = src || dataSrc;
                        try {
                            var url = new URL(imgUrl, window.location.href);
                            var domain = url.hostname;
                            
                            if (domain && domain !== window.location.hostname) {
                                rules.push({
                                    type: 'url',
                                    rule: '||' + domain + '^',
                                    description: '拦截来自 ' + domain + ' 的资源'
                                });
                                
                                var pathname = url.pathname;
                                if (pathname && pathname.length > 5) {
                                    var pathParts = pathname.split('/').filter(function(p) {
                                        return p && p.length > 3 && !p.match(/^[0-9]+$/);
                                    });
                                    if (pathParts.length > 0) {
                                        rules.push({
                                            type: 'url',
                                            rule: '||' + domain + pathname.substring(0, Math.min(pathname.length, 50)) + '^',
                                            description: '拦截特定路径资源'
                                        });
                                    }
                                }
                            }
                        } catch(e) {}
                    }
                    
                    if (href && tagName === 'a') {
                        try {
                            var linkUrl = new URL(href, window.location.href);
                            var linkDomain = linkUrl.hostname;
                            
                            if (linkDomain && linkDomain !== window.location.hostname) {
                                rules.push({
                                    type: 'url',
                                    rule: '||' + linkDomain + '^',
                                    description: '拦截链接域名 ' + linkDomain
                                });
                            }
                        } catch(e) {}
                    }
                    
                    var parent = element.parentElement;
                    if (parent && parent !== document.body) {
                        var parentId = parent.id;
                        var parentClass = (typeof parent.className === 'string') ? parent.className : '';
                        
                        if (parentId) {
                            rules.push({
                                type: 'css',
                                rule: '#' + CSS.escape(parentId) + ' > ' + tagName,
                                description: '隐藏父容器下的此类元素'
                            });
                        }
                        
                        if (parentClass) {
                            var parentClasses = parentClass.split(/\s+/).filter(function(c) {
                                return c && c.length > 2 && !c.match(/^[0-9]/);
                            });
                            if (parentClasses.length > 0) {
                                rules.push({
                                    type: 'css',
                                    rule: '.' + CSS.escape(parentClasses[0]) + ' > ' + tagName,
                                    description: '隐藏父容器下的此类元素'
                                });
                            }
                        }
                    }
                    
                    rules.push({
                        type: 'css',
                        rule: selector,
                        description: '使用完整选择器隐藏此元素'
                    });
                    
                    var uniqueRules = [];
                    var seenRules = {};
                    rules.forEach(function(r) {
                        if (!seenRules[r.rule]) {
                            seenRules[r.rule] = true;
                            uniqueRules.push(r);
                        }
                    });
                    
                    return uniqueRules;
                }
                
                function getElementInfo(element) {
                    var selector = getSelector(element);
                    var rect = element.getBoundingClientRect();
                    
                    return {
                        tagName: element.tagName.toLowerCase(),
                        id: element.id || null,
                        className: (typeof element.className === 'string') ? element.className : null,
                        width: Math.round(rect.width),
                        height: Math.round(rect.height),
                        innerText: (element.textContent || '').trim().substring(0, 200),
                        suggestedRules: generateSuggestedRules(element, selector),
                        pageUrl: window.location.href,
                        domain: window.location.hostname
                    };
                }
                
                document.addEventListener('mouseover', function(e) {
                    if (selectedElement) return;
                    highlightElement(e.target);
                });
                
                document.addEventListener('click', function(e) {
                    if (selectedElement) return;
                    
                    e.preventDefault();
                    e.stopPropagation();
                    
                    selectedElement = e.target;
                    var elementInfo = getElementInfo(selectedElement);
                    var jsonStr = JSON.stringify(elementInfo);
                    
                    console.log('[ElementSelector] Selected:', jsonStr);
                    
                    if (window.AndroidElementSelector) {
                        window.AndroidElementSelector.onElementSelected(jsonStr);
                    }
                    
                    return false;
                }, true);
                
                return 'Element selector activated';
            })();
        """.trimIndent()
    }

    companion object {
        @Volatile
        private var instance: JavaScriptInjector? = null
        
        fun getInstance(context: Context): JavaScriptInjector {
            return instance ?: synchronized(this) {
                instance ?: JavaScriptInjector(context.applicationContext).also { instance = it }
            }
        }
    }
}
