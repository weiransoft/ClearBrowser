# Architecture Guide | 架构指南

[English](#english) | [中文](#中文)

---

<a name="english"></a>
## English

### Overview

ClearBrowser follows MVVM (Model-View-ViewModel) architecture combined with Clean Architecture principles to ensure separation of concerns, testability, and maintainability.

### Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                              UI Layer                                        │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐        │
│  │ Activities  │  │ ViewModels  │  │  Adapters   │  │  Dialogs    │        │
│  └──────┬──────┘  └──────┬──────┘  └─────────────┘  └─────────────┘        │
└─────────┼────────────────┼──────────────────────────────────────────────────┘
          │                │
          ▼                ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                           Domain Layer                                       │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐        │
│  │  Use Cases  │  │  Entities   │  │ Repositories│  │   Models    │        │
│  └──────┬──────┘  └─────────────┘  └──────┬──────┘  └─────────────┘        │
└─────────┼───────────────────────────────────┼──────────────────────────────┘
          │                                   │
          ▼                                   ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                              Data Layer                                      │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐        │
│  │   Room DB   │  │   Network   │  │ Preferences │  │   Assets    │        │
│  │    DAOs     │  │    APIs     │  │   Prefs     │  │   Config    │        │
│  └─────────────┘  └─────────────┘  └─────────────┘  └─────────────┘        │
└─────────────────────────────────────────────────────────────────────────────┘
```

### Core Modules

#### 1. Security Module (`security/`)

The heart of ClearBrowser's protection system.

```
security/
├── adblocker/              # Ad blocking engine
│   ├── AdBlockerEngine.kt      # Main ad blocker
│   └── AdBlockerConfig.kt      # Configuration
├── detection/              # Threat detection
│   ├── ThreatDetectionEngine.kt    # Central detection engine
│   ├── UrlFeatureDetector.kt       # URL feature analysis
│   ├── BehaviorFeatureDetector.kt  # Behavior analysis
│   └── rules/
│       └── RuleFeatureExtractor.kt # Rule-based detection
├── fraud/                  # Anti-fraud detection
│   └── FraudContentDetector.kt     # Fraud content detection
├── malicious/              # Malicious link detection
│   └── MaliciousLinkDetector.kt    # Malicious URL detector
├── privacy/                # Privacy protection
│   └── TrackingBlocker.kt          # Tracker blocker
├── hiddenlink/             # Hidden link scanner
│   └── HiddenLinkScanner.kt        # Hidden link detection
└── whitelist/              # Whitelist management
    └── SiteWhitelistManager.kt     # Site whitelist
```

**Threat Detection Pipeline:**

```
URL Request
    │
    ▼
┌──────────────────┐
│ Whitelist Check  │ ──► Allow if whitelisted
└────────┬─────────┘
         │
         ▼
┌──────────────────┐
│ URL Feature      │ ──► Extract URL features
│ Detection        │     (domain, path, params)
└────────┬─────────┘
         │
         ▼
┌──────────────────┐
│ Rule Matching    │ ──► Match against rule database
│ (Aho-Corasick)   │     O(n + m) complexity
└────────┬─────────┘
         │
         ▼
┌──────────────────┐
│ Ad Blocker       │ ──► Check ad blocking rules
│ Engine           │     (URL + CSS + Script)
└────────┬─────────┘
         │
         ▼
┌──────────────────┐
│ Tracker Blocker  │ ──► Check tracker rules
│                  │     (Analytics, Social, Ad)
└────────┬─────────┘
         │
         ▼
┌──────────────────┐
│ Malicious Link   │ ──► Check malicious domain DB
│ Detector         │     + Heuristic analysis
└────────┬─────────┘
         │
         ▼
┌──────────────────┐
│ Risk Score       │ ──► Calculate final risk
│ Calculation      │     (0-100 scale)
└────────┬─────────┘
         │
         ▼
   Block / Warn / Allow
```

#### 2. Performance Module (`performance/`)

Optimized algorithms for fast threat detection.

```
performance/
├── algorithm/
│   ├── AhoCorasick.kt              # Multi-pattern matching
│   │                               # Time: O(n + m), Space: O(m × k)
│   ├── DomainTrie.kt               # Domain trie structure
│   │                               # Time: O(k), k = domain parts
│   ├── OptimizedRuleMatcher.kt     # Combined matcher
│   └── OptimizedAdRuleMatcher.kt   # Ad-specific matcher
├── PerformanceMonitor.kt           # Performance metrics
├── PerformanceOptimizations.kt     # Utility optimizations
│                                   # - URL parsing cache
│                                   # - Regex cache
│                                   # - ThreadLocal MessageDigest
└── PerformanceTestSuite.kt         # Benchmarking
```

**Aho-Corasick Algorithm:**

Used for efficient multi-pattern string matching. Time complexity: O(n + m) where n is text length and m is total pattern matches.

```
Patterns: ["ads", "track", "pixel"]
         │
         ▼
    Build Trie + Failure Links
         │
         ▼
    Single Pass Search
         │
         ▼
    All Matches Found
```

**Domain Trie Structure:**

```
Domain: "ads.example.com"
Stored as: ["com", "example", "ads"] (reversed)

    Root
     │
     └── com
          │
          └── example
               │
               ├── ads (value: true)
               └── www (value: true)

Query: "sub.ads.example.com"
→ Matches "ads.example.com" ✓
```

#### 3. Core WebView Module (`core/webview/`)

Secure WebView implementation with built-in security.

```
core/webview/
├── SecureWebView.kt            # Custom WebView with security
│                               # - Safe settings configuration
│                               # - Security interceptors
│                               # - JS bridge setup
├── SecurityInterceptor.kt      # Request interception
│                               # - URL filtering
│                               # - Header modification
├── JavaScriptInjector.kt       # Script injection
│                               # - Ad removal scripts
│                               # - Tracker blocking
│                               # - Clickjacking protection
├── PageLoadOptimizer.kt        # Performance optimization
│                               # - Resource preloading
│                               # - Lazy loading
└── SmartAdDetector.kt          # Intelligent ad detection
                                # - DOM analysis
                                # - Pattern recognition
```

#### 4. Data Module (`data/`)

Data persistence and network operations.

```
data/
├── database/
│   ├── AppDatabase.kt          # Room database
│   ├── dao/
│   │   ├── FilterRuleDao.kt    # Filter rules DAO
│   │   ├── UserRuleDao.kt      # User rules DAO
│   │   ├── MaliciousDomainDao.kt
│   │   ├── WhitelistDao.kt
│   │   ├── HistoryDao.kt
│   │   └── BookmarkDao.kt
│   └── entity/
│       ├── FilterRuleEntity.kt
│       ├── UserRuleEntity.kt
│       ├── MaliciousDomainEntity.kt
│       ├── WhitelistEntity.kt
│       ├── HistoryEntity.kt
│       └── BookmarkEntity.kt
├── repository/
│   ├── RuleRepository.kt       # Rule data repository
│   └── SecurityRepository.kt   # Security data repository
└── preferences/
    └── UserPreferences.kt      # DataStore preferences
```

### Dependency Injection

Using Hilt for dependency injection:

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "clearbrowser.db"
        )
        .addMigrations(*AppDatabase.migrations)
        .build()
    }
    
    @Provides
    @Singleton
    fun provideAdBlockerEngine(
        @ApplicationContext context: Context
    ): AdBlockerEngine {
        return AdBlockerEngine.getInstance(context)
    }
    
    @Provides
    @Singleton
    fun provideThreatDetectionEngine(): ThreatDetectionEngine {
        return ThreatDetectionEngine.getInstance()
    }
}
```

### Data Flow

```
User Action
    │
    ▼
Activity/Fragment
    │
    ▼
ViewModel
    │
    ▼
Repository
    │
    ├─► Room Database (Local)
    │   │
    │   └─► DAOs → Entities
    │
    └─► Retrofit API (Remote)
        │
        └─► DTOs → Models
    │
    ▼
LiveData/Flow
    │
    ▼
UI Update
```

### Security Features

#### Anti-Fraud Protection

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                          Anti-Fraud Detection                                │
└─────────────────────────────────────────────────────────────────────────────┘

┌─────────────────┐     ┌─────────────────┐     ┌─────────────────┐
│ Phishing        │     │ Scam Link       │     │ Risk Website    │
│ Detection       │     │ Detection       │     │ Warning         │
└────────┬────────┘     └────────┬────────┘     └────────┬────────┘
         │                       │                       │
         └───────────────────────┴───────────────────────┘
                                 │
                                 ▼
                    ┌────────────────────────┐
                    │  ThreatDetectionEngine │
                    │  - Risk Score: 0-100   │
                    │  - Confidence: 0-1     │
                    │  - Action: Block/Warn  │
                    └────────────────────────┘
```

#### Ad Blocking

| Rule Type | Format | Example |
|-----------|--------|---------|
| URL Rule | `\|\|domain.com^` | `\|\|doubleclick.net^` |
| CSS Rule | `domain.com##.class` | `example.com##.banner` |
| Script Rule | `##+js(script)` | `##+js(no-xhr-if, analytics)` |
| Exception | `@@\|\|domain.com` | `@@\|\|example.com/ads` |

---

<a name="中文"></a>
## 中文

### 概述

ClearBrowser 采用 MVVM（Model-View-ViewModel）架构，结合 Clean Architecture 原则，确保关注点分离、可测试性和可维护性。

### 核心模块

#### 1. 安全模块 (`security/`)

ClearBrowser 保护系统的核心。

**威胁检测流程：**

```
URL 请求
    │
    ▼
白名单检查 ──► 在白名单中则放行
    │
    ▼
URL 特征检测 ──► 提取 URL 特征
    │
    ▼
规则匹配 (Aho-Corasick) ──► 匹配规则数据库
    │
    ▼
广告拦截引擎 ──► 检查广告拦截规则
    │
    ▼
追踪器拦截器 ──► 检查追踪器规则
    │
    ▼
恶意链接检测器 ──► 检查恶意域名数据库
    │
    ▼
风险评分计算 ──► 计算最终风险 (0-100)
    │
    ▼
   拦截 / 警告 / 放行
```

#### 2. 性能模块 (`performance/`)

用于快速威胁检测的优化算法。

**Aho-Corasick 算法：**
- 时间复杂度：O(n + m)
- 空间复杂度：O(m × k)
- 用于多模式字符串匹配

**Domain Trie 结构：**
- 时间复杂度：O(k)，k 为域名部分数
- 支持子域名匹配
- 高效的域名规则查找

#### 3. 核心 WebView 模块 (`core/webview/`)

内置安全功能的 WebView 实现。

#### 4. 数据模块 (`data/`)

数据持久化和网络操作。

### 依赖注入

使用 Hilt 进行依赖注入。

### 数据流

用户操作 → Activity/Fragment → ViewModel → Repository → 数据源 → UI 更新

### 安全特性

#### 反诈防护

- 钓鱼网站检测
- 诈骗链接识别
- 风险网站预警
- 本地规则检测

#### 广告拦截

| 规则类型 | 格式 | 示例 |
|---------|------|------|
| URL 规则 | `\|\|domain.com^` | `\|\|doubleclick.net^` |
| CSS 规则 | `domain.com##.class` | `example.com##.banner` |
| 脚本规则 | `##+js(script)` | `##+js(no-xhr-if, analytics)` |
| 例外规则 | `@@\|\|domain.com` | `@@\|\|example.com/ads` |

---

<div align="center">

**[⬆ Back to Top](#architecture-guide--架构指南)**

</div>
