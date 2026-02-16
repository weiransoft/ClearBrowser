# ClearBrowser 详细设计文档

## 1. 系统概述

ClearBrowser 是一款安全浏览器应用，提供广告拦截、追踪器拦截、恶意链接检测、隐藏链接扫描、反诈防护等安全功能。

### 1.1 核心功能

| 功能模块 | 说明 | 技术实现 |
|---------|------|---------|
| 广告拦截 | URL规则 + CSS隐藏 + 脚本注入 | AdBlockerEngine |
| 追踪器拦截 | 分析/社交/广告追踪器 | TrackingBlocker |
| 恶意链接检测 | 黑名单 + 启发式检测 | MaliciousLinkDetector |
| 隐藏链接扫描 | DOM扫描 + 不可见元素检测 | HiddenLinkScanner |
| 反诈防护 | 钓鱼/诈骗/风险网站 | ThreatDetectionEngine |
| 白名单管理 | 域名匹配 + 子域名支持 | SiteWhitelistManager |

## 2. 系统架构

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                              ClearBrowser                                    │
├─────────────────────────────────────────────────────────────────────────────┤
│  UI Layer                                                                    │
│  ┌─────────────┐ ┌─────────────┐ ┌─────────────┐ ┌─────────────┐           │
│  │ Browser     │ │ Settings    │ │ UserRules   │ │ Whitelist   │           │
│  │ Activity    │ │ Activity    │ │ Activity    │ │ Activity    │           │
│  └──────┬──────┘ └─────────────┘ └─────────────┘ └─────────────┘           │
│         │                                                                    │
├─────────┼───────────────────────────────────────────────────────────────────┤
│  Core   │                                                                    │
│  Layer  │    ┌─────────────────────────────────────────────────────┐        │
│         └───►│              SecureWebView                           │        │
│              │  ┌─────────────┐ ┌─────────────┐ ┌─────────────┐    │        │
│              │  │ Security    │ │ JavaScript  │ │ PageLoad    │    │        │
│              │  │ Interceptor │ │ Injector    │ │ Optimizer   │    │        │
│              │  └─────────────┘ └─────────────┘ └─────────────┘    │        │
│              └──────────────────────────┬──────────────────────────┘        │
│                                         │                                    │
├─────────────────────────────────────────┼───────────────────────────────────┤
│  Security Layer                         │                                    │
│  ┌──────────────────────────────────────┼───────────────────────────────┐   │
│  │                                      ▼                               │   │
│  │  ┌─────────────┐ ┌─────────────┐ ┌─────────────┐ ┌─────────────┐    │   │
│  │  │ AdBlocker   │ │ Tracking    │ │ Malicious   │ │ HiddenLink  │    │   │
│  │  │ Engine      │ │ Blocker     │ │ Detector    │ │ Scanner     │    │   │
│  │  └──────┬──────┘ └──────┬──────┘ └──────┬──────┘ └──────┬──────┘    │   │
│  │         │               │               │               │           │   │
│  │         └───────────────┴───────────────┴───────────────┘           │   │
│  │                                 │                                   │   │
│  │  ┌──────────────────────────────┴──────────────────────────────┐   │   │
│  │  │                    ThreatDetectionEngine                     │   │   │
│  │  │  ┌─────────────┐ ┌─────────────┐ ┌─────────────┐            │   │   │
│  │  │  │ UrlFeature  │ │ Behavior    │ │ RuleFeature │            │   │   │
│  │  │  │ Detector    │ │ Detector    │ │ Extractor   │            │   │   │
│  │  │  └─────────────┘ └─────────────┘ └─────────────┘            │   │   │
│  │  └─────────────────────────────────────────────────────────────┘   │   │
│  │                                                                     │   │
│  │  ┌─────────────────────────────────────────────────────────────┐   │   │
│  │  │                    SiteWhitelistManager                      │   │   │
│  │  └─────────────────────────────────────────────────────────────┘   │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                                                             │
├─────────────────────────────────────────────────────────────────────────────┤
│  Performance Layer                                                          │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │                    Optimized Algorithms                              │   │
│  │  ┌──────────────┐ ┌──────────────┐ ┌──────────────┐                │   │
│  │  │ AhoCorasick  │ │ DomainTrie   │ │ RuleMatcher  │                │   │
│  │  │ O(n+m)       │ │ O(k)         │ │ Optimized    │                │   │
│  │  └──────────────┘ └──────────────┘ └──────────────┘                │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                                                             │
├─────────────────────────────────────────────────────────────────────────────┤
│  Data Layer                                                                 │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │                          AppDatabase (Room)                          │   │
│  │  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐  │   │
│  │  │ Filter   │ │ User     │ │ Malicious│ │ Whitelist│ │ History  │  │   │
│  │  │ RuleDao  │ │ RuleDao  │ │ UrlDao   │ │ Dao      │ │ Dao      │  │   │
│  │  └──────────┘ └──────────┘ └──────────┘ └──────────┘ └──────────┘  │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                                                             │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │                       UserPreferences (DataStore)                    │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────────────────┘
```

## 3. 模块详细设计

### 3.1 核心模块

#### 3.1.1 SecureWebView

**职责**: 安全 WebView 封装，集成所有安全模块

**关键属性**:
| 属性 | 类型 | 说明 |
|------|------|------|
| adBlockerEngine | AdBlockerEngine? | 广告拦截引擎 |
| maliciousLinkDetector | MaliciousLinkDetector? | 恶意链接检测器 |
| trackingBlocker | TrackingBlocker? | 追踪器拦截器 |
| isCurrentPageWhitelisted | Boolean | 当前页面是否在白名单中 |

**关键流程**:
```
onPageStarted(url)
    │
    ├─► isCurrentPageWhitelisted = false
    │
    └─► scope.launch {
            val whitelisted = SiteWhitelistManager.isAdBlockerDisabled(url)
            isCurrentPageWhitelisted = whitelisted
            if (!whitelisted) {
                injectBehaviorProtection()
            }
        }

onPageFinished(url)
    │
    └─► scope.launch {
            val whitelisted = SiteWhitelistManager.isAdBlockerDisabled(url)
            if (!whitelisted) {
                injectFilterScripts(url)
                scanAndRemoveClickjacking()
            }
        }
```

### 3.2 安全模块

#### 3.2.1 AdBlockerEngine

**职责**: 广告拦截引擎，支持 URL 规则、CSS 选择器、脚本注入

**数据结构**:
```kotlin
data class UrlRule(val pattern: String) {
    val regex: Pattern?  // 编译后的正则表达式
    fun matches(url: String): Boolean
}

data class CosmeticRule(
    val domains: List<String>,  // 适用的域名
    val selector: String,       // CSS 选择器
    val sourceDomain: String?   // 来源域名
)

data class ExceptionRule(val pattern: String) {
    fun matches(url: String): Boolean
}
```

**规则解析**:
| 规则类型 | 格式 | 示例 |
|---------|------|------|
| URL 规则 | `\|\|domain.com^` | `\|\|doubleclick.net^` |
| CSS 规则 | `domain.com##.ad-class` | `example.com##.banner` |
| 脚本规则 | `domain.com##+js(script)` | `example.com##+js(no-xhr-if, analytics)` |
| 例外规则 | `@@\|\|domain.com` | `@@\|\|example.com/ads` |

#### 3.2.2 TrackingBlocker

**职责**: 追踪器拦截，支持分析、社交、广告追踪器

**追踪器类型**:
| 类型 | 说明 | 示例域名 |
|------|------|---------|
| ANALYTICS | 分析追踪 | google-analytics.com, mixpanel.com |
| SOCIAL | 社交追踪 | facebook.com, twitter.com |
| ADVERTISING | 广告追踪 | doubleclick.net, googlesyndication.com |
| FINGERPRINTING | 指纹追踪 | canvas, webgl 指纹脚本 |

#### 3.2.3 MaliciousLinkDetector

**职责**: 恶意链接检测，支持黑名单、启发式检测

**检测机制**:
| 机制 | 风险分数 | 说明 |
|------|---------|------|
| 域名黑名单 | 100 | 数据库中的恶意域名 |
| Typosquatting | 30 | 域名仿冒检测 |
| 可疑 TLD | 40 | .tk, .ml, .ga 等 |
| 钓鱼关键词 | 50 | login, verify, secure 等 |
| IP 地址 | 50 | 直接使用 IP 地址 |
| 重定向参数 | 40 | redirect=, goto= 等 |

#### 3.2.4 ThreatDetectionEngine

**职责**: 威胁检测引擎，整合所有检测器

**威胁类型**:
```kotlin
enum class ThreatType {
    UNKNOWN,          // 未知
    AD,               // 广告
    TRACKER,          // 追踪器
    MALICIOUS_LINK,   // 恶意链接
    PHISHING,         // 钓鱼
    SUSPICIOUS_SCRIPT,// 可疑脚本
    HIDDEN_REDIRECT   // 隐藏重定向
}
```

**威胁动作**:
```kotlin
enum class ThreatAction {
    ALLOW,  // 允许
    WARN,   // 警告
    BLOCK   // 拦截
}
```

**风险阈值**:
| 阈值 | 动作 |
|------|------|
| >= 70 | BLOCK (拦截) |
| >= 40 | WARN (警告) |
| < 40 | ALLOW (允许) |

### 3.3 性能优化模块

#### 3.3.1 AhoCorasick 算法

**用途**: 多模式字符串匹配，用于关键词检测

**复杂度**:
- 时间: O(n + m)，n 为文本长度，m 为匹配总数
- 空间: O(m × k)，m 为模式总长度，k 为字符集大小

**示例**:
```kotlin
val ac = AhoCorasick<String>()
ac.addPattern("ads", "ad_keyword")
ac.addPattern("track", "tracker_keyword")
ac.build()

val matches = ac.search("https://ads.example.com/track")
// 返回: [(9, "ad_keyword"), (21, "tracker_keyword")]
```

#### 3.3.2 DomainTrie 结构

**用途**: 域名匹配，支持子域名

**复杂度**:
- 时间: O(k)，k 为域名部分数
- 空间: O(n × k)

**示例**:
```kotlin
val trie = DomainTrie<Boolean>()
trie.insert("example.com", true)
trie.insert("ads.example.com", true)

trie.matches("sub.ads.example.com") // true (匹配 ads.example.com)
trie.matches("other.example.com")   // true (匹配 example.com)
```

### 3.4 白名单模块

#### 3.4.1 SiteWhitelistManager

**职责**: 网站白名单管理，支持域名匹配和子域名匹配

**白名单类型**:
| 类型值 | 说明 |
|--------|------|
| 0 | TYPE_AD - 广告白名单 |
| 1 | TYPE_TRACKER - 追踪器白名单 |
| 2 | TYPE_ALL - 全部白名单 |
| 10 | TYPE_AD_BLOCKER_DISABLED - 禁用广告拦截 |

**域名匹配逻辑**:
```
isAdBlockerDisabled(url)
    │
    ├─► 精确匹配: dao.isWhitelisted(domain, type)
    │
    └─► 父域名匹配: www.bing.com → bing.com
        dao.isWhitelisted(parentDomain, type)
```

### 3.5 数据层

#### 3.5.1 AppDatabase

**实体表**:
| 表名 | 说明 |
|------|------|
| filter_rules | 过滤规则 |
| user_rules | 用户自定义规则 |
| malicious_urls | 恶意 URL |
| malicious_domains | 恶意域名 |
| whitelist | 白名单 |
| bookmarks | 书签 |
| history | 浏览历史 |
| risk_data_sources | 风险数据源 |
| block_statistics | 拦截统计 |
| config_entries | 配置项 |

## 4. 安全注入脚本架构

### 4.1 注入时机

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                          脚本注入时机                                        │
└─────────────────────────────────────────────────────────────────────────────┘

onPageStarted (白名单检查后)
    │
    └─► injectBehaviorProtection()
        │
        ├─► addEventListener 拦截
        ├─► DOM 操作监控
        ├─► 导航拦截
        └─► Clickjacking 检测

onPageFinished (白名单检查后)
    │
    ├─► injectFilterScripts()
    │   │
    │   ├─► CSS 隐藏规则注入
    │   ├─► MutationObserver 广告扫描
    │   └─► 隐藏链接拦截
    │
    └─► scanAndRemoveClickjacking()
        │
        ├─► DOM 特征检测
        └─► 可疑元素移除
```

### 4.2 白名单检查流程

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                          白名单检查流程                                      │
└─────────────────────────────────────────────────────────────────────────────┘

URL 请求
    │
    ▼
┌─────────────────┐
│ 提取域名         │ ──失败──► 返回 false
└────────┬────────┘
         │成功
         ▼
┌─────────────────┐
│ 标准化域名       │ ── www.bing.com → bing.com
└────────┬────────┘
         │
         ▼
┌─────────────────┐
│ 精确匹配检查     │ ──匹配──► 返回 true
└────────┬────────┘
         │不匹配
         ▼
┌─────────────────┐
│ 父域名匹配检查   │ ──匹配──► 返回 true
└────────┬────────┘
         │不匹配
         ▼
    返回 false
```

## 5. 依赖注入

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun provideAdBlockerEngine(context: Context): AdBlockerEngine
    
    @Provides @Singleton
    fun provideMaliciousLinkDetector(context: Context): MaliciousLinkDetector
    
    @Provides @Singleton
    fun provideTrackingBlocker(context: Context): TrackingBlocker
    
    @Provides @Singleton
    fun provideAppDatabase(context: Context): AppDatabase
    
    @Provides @Singleton
    fun provideThreatDetectionEngine(): ThreatDetectionEngine
}
```

## 6. 配置管理

### 6.1 AdBlockerConfig

```json
{
  "thresholds": {
    "adConfidence": 0.7,
    "blockRiskScore": 70
  },
  "behaviorDetection": {
    "minOpacityThreshold": 0.3,
    "minZindexForOverlay": 1000,
    "maxZindexForLegitimate": 2147483647,
    "maxBatchCount": 5,
    "rapidNavThreshold": 500,
    "suspiciousPorts": [8007, 8008, 8080, 8888],
    "suspiciousTlds": [".tk", ".ml", ".ga", ".cf", ".gq"]
  }
}
```

## 7. 性能优化

### 7.1 规则缓存
- 规则解析结果缓存到文件
- 哈希校验避免重复加载
- 内存中使用 ConcurrentHashMap

### 7.2 异步加载
- 安全模块在 IO 线程初始化
- 白名单检查使用协程
- 脚本注入在主线程执行

### 7.3 算法优化

| 算法 | 用途 | 复杂度 | 提升 |
|------|------|--------|------|
| Aho-Corasick | 关键词匹配 | O(n+m) | 10-100x |
| Domain Trie | 域名匹配 | O(k) | 5-50x |
| 并行检测 | 威胁检测 | 并发 | 30-50% |

## 8. 错误处理

- 所有 URL 解析使用 try-catch
- 数据库操作使用协程异常处理
- 脚本注入失败静默处理

## 9. 测试覆盖

### 9.1 单元测试

| 模块 | 测试文件 | 测试数量 |
|------|----------|----------|
| 算法 | AhoCorasickTest | 30+ |
| 算法 | DomainTrieTest | 30+ |
| 安全 | ThreatDetectionEngineTest | 20+ |
| 安全 | UrlFeatureDetectorTest | 20+ |
| 数据 | EntitiesTest | 20+ |
| 工具 | UrlUtilsExtendedTest | 40+ |

### 9.2 运行测试

```bash
# 运行所有单元测试
./gradlew testDebugUnitTest

# 运行特定模块测试
./gradlew testDebugUnitTest --tests "com.clearbrowser.performance.algorithm.*"
```

## 10. 参考资料

1. [Adblock Plus 过滤规则](https://adblockplus.org/filter-cheatsheet)
2. [EasyList 规则列表](https://easylist.to/)
3. [Google Safe Browsing API](https://developers.google.com/safe-browsing)
4. [PhishTank 开放钓鱼数据库](https://www.phishtank.com/)
5. [Aho-Corasick 算法](https://en.wikipedia.org/wiki/Aho%E2%80%93Corasick_algorithm)
