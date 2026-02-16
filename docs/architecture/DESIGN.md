# ClearBrowser 清爽浏览器设计文档

## 一、项目概述

### 1.1 项目背景
随着移动互联网的发展，网页广告和恶意链接已成为影响用户体验和网络安全的主要威胁。恶意广告不仅干扰阅读，还可能包含追踪器、钓鱼链接、恶意脚本等，威胁用户隐私和安全。特别是页面中隐藏的不可见链接，容易导致误触跳转到恶意网站。

### 1.2 项目目标
开发一款Android安全浏览器，具备以下核心能力：
- **广告拦截**：有效拦截各类广告（横幅、弹窗、视频广告等）
- **恶意链接检测**：识别并阻止恶意、钓鱼网站
- **隐藏链接扫描**：检测并移除页面中的隐藏链接
- **隐私保护**：阻止追踪器，保护用户隐私
- **安全浏览**：HTTPS强制、下载扫描等安全特性

### 1.3 技术参考
本项目参考了以下成熟的去广告技术和产品：
- **Adblock Plus**：基于过滤规则的广告拦截技术
- **uBlock Origin**：高效的广告拦截引擎
- **EasyList/EasyPrivacy**：社区维护的过滤规则列表
- **Google Safe Browsing**：恶意网站检测API
- **Brave Browser**：内置隐私保护的浏览器设计

---

## 二、系统架构设计

### 2.1 整体架构

```
┌─────────────────────────────────────────────────────────────────┐
│                      用户界面层 (UI Layer)                        │
│  BrowserActivity │ SettingsActivity │ BookmarkActivity │ ...    │
├─────────────────────────────────────────────────────────────────┤
│                      核心功能层 (Core Layer)                      │
│  SecureWebView │ TabManager │ NavigationController │ JsBridge   │
├─────────────────────────────────────────────────────────────────┤
│                    安全防护层 (Security Layer)                    │
│  AdBlocker │ MaliciousDetector │ PopupBlocker │ TrackingBlocker │
│  HiddenLinkScanner │ UrlValidator │ ContentFilter │ ...         │
├─────────────────────────────────────────────────────────────────┤
│                      数据层 (Data Layer)                         │
│  FilterRulesDB │ MaliciousUrlDB │ UserPreferences │ CacheManager │
├─────────────────────────────────────────────────────────────────┤
│                    网络服务层 (Network Layer)                     │
│  OkHttpClient │ DNSFilter │ RulesUpdater │ SafeBrowsingAPI       │
└─────────────────────────────────────────────────────────────────┘
```

### 2.2 技术栈选型

| 层级 | 技术选型 | 说明 |
|------|----------|------|
| UI层 | Jetpack Compose / XML | 现代Android UI框架 |
| 核心层 | WebView + Kotlin | 基于Android WebView封装 |
| 安全层 | 自研引擎 + 规则库 | 高性能过滤引擎 |
| 数据层 | Room + DataStore | 本地数据持久化 |
| 网络层 | OkHttp + Retrofit | 网络请求与规则更新 |

---

## 三、核心模块设计

### 3.1 广告拦截模块 (AdBlocker)

#### 3.1.1 拦截原理

广告拦截采用**多层过滤机制**：

1. **网络层拦截**：在请求发出前，根据URL过滤规则判断是否拦截
2. **内容层过滤**：页面加载后，通过CSS选择器隐藏广告元素
3. **脚本层注入**：注入JavaScript移除动态加载的广告

#### 3.1.2 过滤规则系统

```
过滤规则类型：
├── URL过滤规则
│   ├── 基本规则: ||ads.example.com^
│   ├── 通配符: */ads/*
│   └── 正则表达式: /ads\.[a-z]+\.com/
├── 元素隐藏规则
│   ├── ID选择器: ###ad-banner
│   ├── 类选择器: ##.ad-container
│   └── 属性选择器: ##div[class*="ad-"]
├── 脚本注入规则
│   └── ##+js(no-xhr-if, ads)
└── 例外规则
    └── @@||example.com/whitelist^
```

#### 3.1.3 规则来源

| 规则列表 | 用途 | 更新频率 |
|----------|------|----------|
| EasyList | 通用广告过滤 | 每日 |
| EasyPrivacy | 隐私追踪器 | 每日 |
| Fanboy's Annoyance | 弹窗/社交插件 | 每日 |
| Malware Domains | 恶意域名 | 每周 |
| Anti-Adblock Killer | 反检测规则 | 每周 |
| 用户自定义规则 | 用户添加 | 实时 |

#### 3.1.4 核心类设计

```kotlin
class AdBlockerEngine(
    private val ruleMatcher: RuleMatcher,
    private val requestBlocker: RequestBlocker,
    private val cosmeticFilter: CosmeticFilter,
    private val scriptInjector: ScriptInjector
) {
    fun shouldBlockRequest(url: String, sourceUrl: String, resourceType: ResourceType): Boolean
    fun getCosmeticFilters(domain: String): List<CosmeticRule>
    fun getInjectionScripts(domain: String): List<String>
}

class RuleMatcher(
    private val filterRules: List<FilterRule>,
    private val exceptionRules: List<ExceptionRule>
) {
    fun match(url: String, domain: String): MatchResult
}
```

### 3.2 恶意链接检测模块 (MaliciousLinkDetector)

#### 3.2.1 检测策略

采用**多维度检测机制**：

```
检测流程：
┌──────────┐    ┌──────────┐    ┌──────────┐    ┌──────────┐
│ URL提取  │ -> │ 黑名单   │ -> │ 特征分析 │ -> │ 风险评分 │
│ 解析页面 │    │ 快速匹配 │    │ 启发检测 │    │ 综合判断 │
└──────────┘    └──────────┘    └──────────┘    └──────────┘
```

#### 3.2.2 检测维度

| 维度 | 检测内容 | 权重 |
|------|----------|------|
| 黑名单匹配 | 已知恶意域名/URL | 高 |
| 域名特征 | 拼写欺骗、子域名滥用 | 中 |
| URL结构 | 过长URL、特殊字符、可疑参数 | 中 |
| 重定向链 | 多重跳转、隐藏目标 | 高 |
| 证书验证 | SSL证书有效性 | 高 |
| 行为特征 | 自动弹窗、表单劫持 | 中 |

#### 3.2.3 隐藏链接扫描

检测页面中不可见的恶意链接：

```javascript
// 隐藏链接检测脚本
function detectHiddenLinks() {
    const links = document.querySelectorAll('a[href]');
    const hiddenLinks = [];
    
    links.forEach(link => {
        const style = window.getComputedStyle(link);
        const rect = link.getBoundingClientRect();
        
        // 检测各种隐藏方式
        if (style.display === 'none' ||
            style.visibility === 'hidden' ||
            parseFloat(style.opacity) === 0 ||
            rect.width < 5 || rect.height < 5 ||
            rect.top < -1000 || rect.left < -1000 ||
            parseInt(style.zIndex) < -1000) {
            hiddenLinks.push({
                href: link.href,
                hiddenBy: detectHiddenMethod(link, style, rect)
            });
            link.remove(); // 移除隐藏链接
        }
    });
    
    return hiddenLinks;
}
```

#### 3.2.4 数据源

- **Google Safe Browsing API**：Google官方恶意网站数据库
- **PhishTank**：社区维护的钓鱼网站数据库
- **URLhaus**：恶意URL数据库
- **Malware Domain List**：恶意域名列表
- **本地黑名单**：离线快速匹配数据库

### 3.3 隐私保护模块 (PrivacyProtection)

#### 3.3.1 追踪器拦截

| 追踪器类型 | 拦截方式 | 示例 |
|------------|----------|------|
| 分析工具 | URL拦截 | Google Analytics, Adobe Analytics |
| 社交追踪 | URL拦截 | Facebook Pixel, Twitter Pixel |
| 广告追踪 | URL拦截 | DoubleClick, Google Ads |
| 指纹追踪 | JS注入防护 | Canvas Fingerprint, WebGL |
| 追踪像素 | 图片请求拦截 | 1x1透明图片 |

#### 3.3.2 指纹防护

```javascript
// Canvas指纹防护
const originalToDataURL = HTMLCanvasElement.prototype.toDataURL;
HTMLCanvasElement.prototype.toDataURL = function() {
    // 添加随机噪声
    const context = this.getContext('2d');
    if (context) {
        const imageData = context.getImageData(0, 0, this.width, this.height);
        addNoise(imageData.data);
        context.putImageData(imageData, 0, 0);
    }
    return originalToDataURL.apply(this, arguments);
};
```

#### 3.3.3 隐私保护等级

| 等级 | Cookie策略 | 追踪器拦截 | 第三方请求 |
|------|------------|------------|------------|
| 严格 | 全部阻止 | 全部拦截 | 全部阻止 |
| 平衡 | 限制第三方 | 已知追踪器 | 限制阻止 |
| 基础 | 允许所有 | 仅恶意 | 允许所有 |

### 3.4 安全浏览特性

#### 3.4.1 HTTPS强制

```kotlin
class HttpsEnforcer : WebViewClient() {
    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        val url = request.url.toString()
        if (url.startsWith("http://")) {
            val httpsUrl = url.replace("http://", "https://")
            // 尝试HTTPS连接
            if (testHttpsConnection(httpsUrl)) {
                return loadUrl(httpsUrl)
            }
        }
        return super.shouldInterceptRequest(view, request)
    }
}
```

#### 3.4.2 下载安全扫描

- 文件类型验证
- MIME类型检查
- 恶意软件特征扫描
- 安全来源验证

### 3.5 手动选择与规则添加模块 (UserRuleManager)

#### 3.5.1 功能概述

用户可以通过以下两种方式手动添加拦截规则：
1. **页面元素选择模式**：进入选择模式后，点击页面上的广告元素，自动生成拦截规则
2. **触发拦截模式**：当用户触发某个跳转或弹窗时，提供快速添加拦截规则的选项

#### 3.5.2 页面元素选择模式

**交互流程**：
```
┌─────────────┐    ┌─────────────┐    ┌─────────────┐    ┌─────────────┐
│ 用户点击    │ -> │ 进入选择    │ -> │ 点击页面    │ -> │ 显示规则    │
│ 选择按钮    │    │ 模式        │    │ 广告元素    │    │ 预览确认    │
└─────────────┘    └─────────────┘    └─────────────┘    └─────────────┘
                                                              │
                                                              ▼
                                                       ┌─────────────┐
                                                       │ 保存规则    │
                                                       │ 立即生效    │
                                                       └─────────────┘
```

**技术实现**：

```javascript
// 注入元素选择脚本
const ElementSelector = {
    active: false,
    highlightedElement: null,
    overlay: null,
    
    start: function() {
        this.active = true;
        this.createOverlay();
        document.addEventListener('mouseover', this.onMouseOver);
        document.addEventListener('mouseout', this.onMouseOut);
        document.addEventListener('click', this.onElementClick, true);
    },
    
    stop: function() {
        this.active = false;
        this.removeOverlay();
        document.removeEventListener('mouseover', this.onMouseOver);
        document.removeEventListener('mouseout', this.onMouseOut);
        document.removeEventListener('click', this.onElementClick, true);
        if (this.highlightedElement) {
            this.highlightedElement.style.outline = '';
        }
    },
    
    createOverlay: function() {
        this.overlay = document.createElement('div');
        this.overlay.id = 'clearbrowser-selector-overlay';
        this.overlay.style.cssText = `
            position: fixed; top: 0; left: 0; right: 0;
            background: rgba(0,0,0,0.7); color: white;
            padding: 10px; z-index: 2147483647;
            font-size: 14px; text-align: center;
        `;
        this.overlay.innerHTML = '点击要屏蔽的广告元素 | <a href="#" onclick="ElementSelector.cancel()">取消</a>';
        document.body.appendChild(this.overlay);
    },
    
    onMouseOver: function(e) {
        if (!ElementSelector.active) return;
        if (e.target === ElementSelector.overlay) return;
        if (ElementSelector.highlightedElement) {
            ElementSelector.highlightedElement.style.outline = '';
        }
        ElementSelector.highlightedElement = e.target;
        e.target.style.outline = '3px solid #ff0000';
    },
    
    onMouseOut: function(e) {
        if (!ElementSelector.active) return;
    },
    
    onElementClick: function(e) {
        if (!ElementSelector.active) return;
        e.preventDefault();
        e.stopPropagation();
        
        const element = e.target;
        const ruleInfo = ElementSelector.generateRule(element);
        
        // 发送到Android端
        window.SecureBrowser.onElementSelected(
            JSON.stringify(ruleInfo)
        );
        
        ElementSelector.stop();
    },
    
    generateRule: function(element) {
        const rules = [];
        const tagName = element.tagName.toLowerCase();
        
        // 生成CSS选择器规则
        if (element.id) {
            rules.push({
                type: 'css',
                rule: `##${tagName}#${element.id}`,
                description: `屏蔽ID为 "${element.id}" 的元素`
            });
        }
        
        if (element.className && typeof element.className === 'string') {
            const classes = element.className.trim().split(/\s+/);
            if (classes.length > 0 && classes[0]) {
                rules.push({
                    type: 'css',
                    rule: `##${tagName}.${classes.join('.')}`,
                    description: `屏蔽类名为 "${classes.join('.')}" 的元素`
                });
            }
        }
        
        // 检查是否包含图片/iframe广告
        const images = element.querySelectorAll('img[src]');
        const iframes = element.querySelectorAll('iframe[src]');
        const links = element.querySelectorAll('a[href]');
        
        images.forEach(img => {
            const src = img.src;
            if (src && !src.startsWith('data:')) {
                rules.push({
                    type: 'url',
                    rule: `||${new URL(src).hostname}^`,
                    description: `屏蔽来自 "${new URL(src).hostname}" 的图片`
                });
            }
        });
        
        iframes.forEach(iframe => {
            try {
                const src = iframe.src;
                if (src) {
                    rules.push({
                        type: 'url',
                        rule: `||${new URL(src).hostname}^`,
                        description: `屏蔽来自 "${new URL(src).hostname}" 的iframe`
                    });
                }
            } catch(e) {}
        });
        
        // 获取元素信息
        const rect = element.getBoundingClientRect();
        
        return {
            tagName: tagName,
            id: element.id || null,
            className: element.className || null,
            width: rect.width,
            height: rect.height,
            innerText: element.innerText?.substring(0, 100),
            suggestedRules: rules,
            pageUrl: window.location.href,
            domain: window.location.hostname
        };
    },
    
    cancel: function() {
        this.stop();
        window.SecureBrowser.onSelectionCancelled();
    }
};
```

**Android端处理**：

```kotlin
class ElementSelectionBridge {
    
    @JavascriptInterface
    fun onElementSelected(ruleInfoJson: String) {
        val ruleInfo = gson.fromJson(ruleInfoJson, ElementRuleInfo::class.java)
        
        // 显示规则预览对话框
        showRulePreviewDialog(ruleInfo)
    }
    
    @JavascriptInterface
    fun onSelectionCancelled() {
        // 退出选择模式
        exitSelectionMode()
    }
    
    private fun showRulePreviewDialog(ruleInfo: ElementRuleInfo) {
        RulePreviewDialog(
            context = context,
            ruleInfo = ruleInfo,
            onConfirm = { selectedRules ->
                saveUserRules(selectedRules)
                applyRulesImmediately(selectedRules)
                showToast("已添加 ${selectedRules.size} 条拦截规则")
            },
            onEdit = { rule ->
                showRuleEditor(rule)
            }
        ).show()
    }
}

data class ElementRuleInfo(
    val tagName: String,
    val id: String?,
    val className: String?,
    val width: Int,
    val height: Int,
    val innerText: String?,
    val suggestedRules: List<SuggestedRule>,
    val pageUrl: String,
    val domain: String
)

data class SuggestedRule(
    val type: String,  // "css" or "url"
    val rule: String,
    val description: String
)
```

#### 3.5.3 触发拦截模式

**触发场景**：

| 触发场景 | 拦截选项 | 说明 |
|----------|----------|------|
| 弹窗被拦截 | 添加到拦截规则 | 拦截该弹窗的触发脚本 |
| 重定向被拦截 | 添加域名规则 | 拦截该重定向域名 |
| 恶意链接被检测 | 添加到黑名单 | 加入恶意URL黑名单 |
| 广告请求被拦截 | 添加URL规则 | 拦截该广告源 |

**实现代码**：

```kotlin
class TriggeredRuleHandler(
    private val context: Context,
    private val ruleRepository: RuleRepository
) {
    
    fun handleBlockedPopup(url: String, triggerScript: String?) {
        showQuickActionSnackbar(
            message = "已拦截弹窗: ${url.toShortUrl()}",
            actionText = "添加规则",
            action = {
                showAddRuleDialog(
                    RuleSuggestion(
                        type = RuleType.POPUP,
                        suggestedUrlRule = "||${url.getDomain()}^",
                        suggestedScriptRule = triggerScript?.let { 
                            "##+js(no-window-open-if, ${it})" 
                        }
                    )
                )
            }
        )
    }
    
    fun handleBlockedRedirect(fromUrl: String, toUrl: String) {
        showQuickActionSnackbar(
            message = "已拦截重定向至: ${toUrl.toShortUrl()}",
            actionText = "添加规则",
            action = {
                showAddRuleDialog(
                    RuleSuggestion(
                        type = RuleType.REDIRECT,
                        suggestedUrlRule = "||${toUrl.getDomain()}^",
                        description = "屏蔽重定向到 ${toUrl.getDomain()}"
                    )
                )
            }
        )
    }
    
    fun handleBlockedAd(adUrl: String, sourceDomain: String) {
        showQuickActionSnackbar(
            message = "已拦截广告",
            actionText = "添加规则",
            action = {
                showAddRuleDialog(
                    RuleSuggestion(
                        type = RuleType.AD,
                        suggestedUrlRule = "||${adUrl.getDomain()}^",
                        description = "屏蔽来自 ${adUrl.getDomain()} 的广告"
                    )
                )
            }
        )
    }
    
    private fun showAddRuleDialog(suggestion: RuleSuggestion) {
        AddRuleDialog(
            context = context,
            suggestion = suggestion,
            onSave = { rule ->
                ruleRepository.addUserRule(rule)
                applyRuleImmediately(rule)
            }
        ).show()
    }
}
```

**快速添加规则对话框**：

```kotlin
class AddRuleDialog(
    context: Context,
    private val suggestion: RuleSuggestion,
    private val onSave: (UserRule) -> Unit
) : Dialog(context) {
    
    override fun onCreate(savedInstanceState: Bundle?) {
        setContentView(R.layout.dialog_add_rule)
        
        // 显示建议规则
        findViewById<TextView>(R.id.tv_suggested_rule).text = suggestion.suggestedUrlRule
        findViewById<TextView>(R.id.tv_description).text = suggestion.description
        
        // 规则类型选择
        findViewById<RadioGroup>(R.id.rg_rule_type).apply {
            when (suggestion.type) {
                RuleType.AD -> check(R.id.rb_ad_rule)
                RuleType.POPUP -> check(R.id.rb_popup_rule)
                RuleType.REDIRECT -> check(R.id.rb_redirect_rule)
                RuleType.TRACKER -> check(R.id.rb_tracker_rule)
            }
        }
        
        // 自定义规则输入
        findViewById<EditText>(R.id.et_custom_rule).hint = "或输入自定义规则"
        
        // 保存按钮
        findViewById<Button>(R.id.btn_save).setOnClickListener {
            val customRule = findViewById<EditText>(R.id.et_custom_rule).text.toString()
            val rule = if (customRule.isNotEmpty()) {
                UserRule(
                    ruleText = customRule,
                    type = getSelectedRuleType(),
                    source = RuleSource.USER
                )
            } else {
                UserRule(
                    ruleText = suggestion.suggestedUrlRule,
                    type = suggestion.type,
                    source = RuleSource.USER
                )
            }
            onSave(rule)
            dismiss()
        }
    }
}
```

#### 3.5.4 规则管理界面

```kotlin
class UserRulesActivity : AppCompatActivity() {
    
    private lateinit var viewModel: UserRulesViewModel
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_user_rules)
        
        viewModel = ViewModelProvider(this)[UserRulesViewModel::class.java]
        
        setupRecyclerView()
        setupFab()
    }
    
    private fun setupRecyclerView() {
        val adapter = UserRulesAdapter(
            onEdit = { rule -> showEditDialog(rule) },
            onDelete = { rule -> viewModel.deleteRule(rule) },
            onToggle = { rule -> viewModel.toggleRule(rule) }
        )
        
        findViewById<RecyclerView>(R.id.rv_rules).apply {
            this.adapter = adapter
            layoutManager = LinearLayoutManager(this@UserRulesActivity)
        }
        
        viewModel.rules.observe(this) { rules ->
            adapter.submitList(rules)
        }
    }
    
    private fun showEditDialog(rule: UserRule) {
        EditRuleDialog(
            context = this,
            rule = rule,
            onSave = { updatedRule -> viewModel.updateRule(updatedRule) }
        ).show()
    }
}
```

#### 3.5.5 数据结构

```sql
-- 用户自定义规则表
CREATE TABLE user_rules (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    rule_text TEXT NOT NULL,
    rule_type INTEGER NOT NULL,  -- 0:URL, 1:CSS, 2:SCRIPT
    category INTEGER NOT NULL,   -- 0:AD, 1:POPUP, 2:REDIRECT, 3:TRACKER
    domain TEXT,                 -- 规则应用的域名(可选)
    is_enabled INTEGER DEFAULT 1,
    created_at INTEGER NOT NULL,
    updated_at INTEGER,
    hit_count INTEGER DEFAULT 0, -- 命中次数
    last_hit_at INTEGER          -- 最后命中时间
);

-- 触发记录表(用于快速添加规则)
CREATE TABLE trigger_history (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    trigger_type INTEGER NOT NULL,
    url TEXT,
    domain TEXT,
    trigger_time INTEGER NOT NULL,
    is_handled INTEGER DEFAULT 0  -- 是否已处理(添加规则)
);
```

#### 3.5.6 规则生成策略

```kotlin
class RuleGenerator {
    
    fun generateFromElement(element: ElementRuleInfo): List<UserRule> {
        val rules = mutableListOf<UserRule>()
        
        // 1. 基于ID的CSS规则
        element.id?.let { id ->
            if (isValidId(id)) {
                rules.add(UserRule(
                    ruleText = "###${id}",
                    ruleType = RuleType.CSS,
                    category = RuleCategory.AD,
                    domain = element.domain
                ))
            }
        }
        
        // 2. 基于类名的CSS规则
        element.className?.let { className ->
            val classes = className.split(" ").filter { isValidClass(it) }
            if (classes.isNotEmpty()) {
                val selector = classes.joinToString(".") { ".$it" }
                rules.add(UserRule(
                    ruleText = "##${element.tagName}$selector",
                    ruleType = RuleType.CSS,
                    category = RuleCategory.AD,
                    domain = element.domain
                ))
            }
        }
        
        // 3. 基于广告特征的智能规则
        if (isLikelyAd(element)) {
            rules.addAll(generateAdSpecificRules(element))
        }
        
        return rules
    }
    
    private fun isLikelyAd(element: ElementRuleInfo): Boolean {
        // 检查广告特征
        val adKeywords = listOf("ad", "ads", "advert", "banner", "promo", "sponsor")
        val idLower = element.id?.lowercase() ?: ""
        val classLower = element.className?.lowercase() ?: ""
        
        return adKeywords.any { keyword ->
            idLower.contains(keyword) || classLower.contains(keyword)
        }
    }
    
    fun generateFromUrl(url: String, category: RuleCategory): UserRule {
        val domain = try {
            URI(url).host
        } catch (e: Exception) {
            url
        }
        
        return UserRule(
            ruleText = "||$domain^",
            ruleType = RuleType.URL,
            category = category
        )
    }
}
```

---

## 四、技术实现方案

### 4.1 WebView安全封装

```kotlin
class SecureWebView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : WebView(context, attrs) {
    
    private val adBlocker: AdBlockerEngine
    private val maliciousDetector: MaliciousLinkDetector
    private val trackingBlocker: TrackingBlocker
    
    init {
        configureSafeSettings()
        setupSecurityInterceptors()
    }
    
    private fun configureSafeSettings() {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            // 禁用不安全功能
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            // 启用安全特性
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
    }
    
    private fun setupSecurityInterceptors() {
        webViewClient = SecureWebViewClient(
            adBlocker, maliciousDetector, trackingBlocker
        )
        webChromeClient = SecureWebChromeClient()
        addJavascriptInterface(SecurityJsBridge(), "SecureBrowser")
    }
}
```

### 4.2 请求拦截实现

```kotlin
class SecureWebViewClient(
    private val adBlocker: AdBlockerEngine,
    private val maliciousDetector: MaliciousLinkDetector,
    private val trackingBlocker: TrackingBlocker
) : WebViewClient() {
    
    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest
    ): WebResourceResponse? {
        val url = request.url.toString()
        
        // 1. 广告拦截
        if (adBlocker.shouldBlock(url, request.requestHeaders)) {
            return createEmptyResponse()
        }
        
        // 2. 追踪器拦截
        if (trackingBlocker.shouldBlock(url)) {
            return createEmptyResponse()
        }
        
        // 3. 恶意链接检测
        if (maliciousDetector.isMalicious(url)) {
            showWarningPage(view, url)
            return createEmptyResponse()
        }
        
        return super.shouldInterceptRequest(view, request)
    }
    
    override fun onPageFinished(view: WebView, url: String) {
        // 注入内容过滤脚本
        val scripts = buildFilterScripts(url)
        view.evaluateJavascript(scripts, null)
        
        // 扫描隐藏链接
        view.evaluateJavascript(detectHiddenLinksScript(), { result ->
            handleHiddenLinks(result)
        })
    }
}
```

### 4.3 规则更新服务

```kotlin
class RulesUpdateService : Service() {
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        CoroutineScope(Dispatchers.IO).launch {
            updateAllRules()
        }
        return START_STICKY
    }
    
    private suspend fun updateAllRules() {
        val ruleSources = listOf(
            RuleSource("easylist", "https://easylist-downloads.adblockplus.org/easylist.txt"),
            RuleSource("easyprivacy", "https://easylist-downloads.adblockplus.org/easyprivacy.txt"),
            RuleSource("malwaredomains", "https://mirror1.malwaredomains.com/files/justdomains")
        )
        
        ruleSources.forEach { source ->
            try {
                val rules = downloadRules(source.url)
                parseAndSaveRules(source.name, rules)
            } catch (e: Exception) {
                Log.e("RulesUpdate", "Failed to update ${source.name}", e)
            }
        }
    }
}
```

---

## 五、用户界面设计

### 5.1 主界面布局

```
┌─────────────────────────────────────────┐
│  [←] [→] [🔒 example.com] [⋮]          │  <- 工具栏
├─────────────────────────────────────────┤
│                                         │
│                                         │
│           网页内容区域                   │
│                                         │
│                                         │
├─────────────────────────────────────────┤
│  [🏠]  [🔍]  [➕]  [⭐]  [⚙️]           │  <- 底部导航
└─────────────────────────────────────────┘
```

### 5.2 安全状态指示器

| 状态 | 图标 | 颜色 | 说明 |
|------|------|------|------|
| 安全 | 🔒 | 绿色 | HTTPS + 无威胁 |
| 警告 | ⚠️ | 黄色 | 存在风险项 |
| 危险 | 🚫 | 红色 | 恶意网站 |

### 5.3 安全报告界面

点击安全图标显示：
- 今日拦截广告数量
- 今日拦截追踪器数量
- 当前网站安全评分
- 发现的威胁详情
- 各保护模块状态

---

## 六、数据存储设计

### 6.1 数据库结构

```sql
-- 过滤规则表
CREATE TABLE filter_rules (
    id INTEGER PRIMARY KEY,
    rule_text TEXT NOT NULL,
    rule_type INTEGER NOT NULL,
    list_name TEXT,
    is_enabled INTEGER DEFAULT 1,
    created_at INTEGER
);

-- 恶意URL缓存表
CREATE TABLE malicious_url_cache (
    id INTEGER PRIMARY KEY,
    url_hash TEXT NOT NULL UNIQUE,
    url TEXT NOT NULL,
    threat_type INTEGER,
    risk_score INTEGER,
    last_checked INTEGER
);

-- 拦截统计表
CREATE TABLE block_statistics (
    id INTEGER PRIMARY KEY,
    date TEXT NOT NULL,
    ads_blocked INTEGER DEFAULT 0,
    trackers_blocked INTEGER DEFAULT 0,
    threats_blocked INTEGER DEFAULT 0
);

-- 用户白名单表
CREATE TABLE whitelist (
    id INTEGER PRIMARY KEY,
    domain TEXT NOT NULL UNIQUE,
    whitelist_type INTEGER,
    created_at INTEGER
);
```

### 6.2 性能优化

- **规则索引**：使用Trie树和Hash索引加速规则匹配
- **结果缓存**：缓存URL检测结果，减少重复检测
- **增量更新**：只更新变化的规则，减少网络传输
- **后台加载**：规则解析在后台线程进行

---

## 七、项目结构

```
ClearBrowser/
├── app/
│   ├── src/main/java/com/clearbrowser/
│   │   ├── ui/                          # 用户界面
│   │   │   ├── browser/                 # 浏览器主界面
│   │   │   ├── settings/                # 设置界面
│   │   │   └── components/              # UI组件
│   │   ├── core/                        # 核心功能
│   │   │   ├── webview/                 # WebView封装
│   │   │   ├── navigation/              # 导航控制
│   │   │   └── download/                # 下载管理
│   │   ├── security/                    # 安全模块
│   │   │   ├── adblocker/               # 广告拦截
│   │   │   ├── malicious/               # 恶意链接检测
│   │   │   ├── privacy/                 # 隐私保护
│   │   │   └── hiddenlink/              # 隐藏链接扫描
│   │   ├── data/                        # 数据层
│   │   │   ├── database/                # 数据库
│   │   │   ├── preferences/             # 偏好设置
│   │   │   └── repository/              # 数据仓库
│   │   ├── network/                     # 网络层
│   │   │   ├── api/                     # API接口
│   │   │   └── interceptor/             # 网络拦截器
│   │   └── util/                        # 工具类
│   └── src/main/assets/
│       ├── filters/                     # 默认过滤规则
│       └── scripts/                     # 注入脚本
├── docs/                                # 文档
│   └── architecture/                    # 架构设计
└── README.md
```

---

## 八、开发计划

### Phase 1: 基础框架 (2周)
- 项目初始化与架构搭建
- WebView基础封装
- 基础UI界面开发

### Phase 2: 广告拦截 (2周)
- 过滤规则解析引擎
- URL拦截实现
- 元素隐藏实现

### Phase 3: 安全检测 (2周)
- 恶意链接检测引擎
- 隐藏链接扫描
- 安全状态指示

### Phase 4: 隐私保护 (1周)
- 追踪器拦截
- Cookie管理
- 数据清理

### Phase 5: 完善优化 (1周)
- 性能优化
- 用户体验优化
- 测试与修复

---

## 九、参考资料

1. [Adblock Plus 过滤规则](https://adblockplus.org/filter-cheatsheet)
2. [EasyList 规则列表](https://easylist.to/)
3. [Google Safe Browsing API](https://developers.google.com/safe-browsing)
4. [PhishTank 开放钓鱼数据库](https://www.phishtank.com/)
5. [Brave Browser 源码](https://github.com/brave/brave-browser)
6. [uBlock Origin 源码](https://github.com/gorhill/uBlock)
