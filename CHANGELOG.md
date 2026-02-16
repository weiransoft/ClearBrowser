# Changelog | 更新日志

All notable changes to this project will be documented in this file.

本项目的所有重要更改都将记录在此文件中。

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [1.1.0] - 2025-02-16

### Fixed | 修复
- **High-frequency div ad creation blocking** - Block rapid div element creation by ad scripts
  - Added `document.createElement` interceptor for div/section/aside elements
  - Added `appendChild` and `insertBefore` interceptors
  - Added `innerHTML` and `insertAdjacentHTML` interceptors
  - Rate limit: 50 divs per second triggers blocking
- **Batch ad element detection** - Improved detection and removal of batch-created ad elements
  - Lowered detection threshold from 20 to 10 elements
  - More aggressive removal of suspicious elements
  - Enhanced MutationObserver for immediate removal
- **Random class name detection** - Improved detection of randomly generated class names
  - Vowel ratio analysis (< 35% indicates random)
  - Consonant cluster detection (4+ consecutive consonants)

### Changed | 更改
- **App name** - Changed from "清净浏览器" to "清爽浏览器"
- **Risk data source initialization** - Improved initialization logic for better reliability

### Technical Details | 技术细节
- Added element creation rate limiting in JavaScript layer
- Enhanced clickjacking detection with position-based filtering
- Improved batch pattern scanning with semantic class name filtering

---

## [1.0.0] - 2024-01-15

### Added | 新增

#### Security Features | 安全功能
- **Anti-Fraud Protection** - Comprehensive fraud detection system
  - Phishing website detection
  - Scam link identification
  - Risk website warning
- **Ad Blocker** - EasyList-compatible ad blocking engine
- **Tracker Blocker** - Block analytics and social trackers
- **Malicious Link Detector** - Detect malware and phishing sites
- **Hidden Link Scanner** - Detect hidden redirects and clickjacking

#### Performance Optimizations | 性能优化
- **Aho-Corasick Algorithm** - Fast multi-pattern string matching for keyword detection
- **Domain Trie** - Efficient domain-based rule lookup
- **Parallel Detection** - Concurrent threat analysis
- **ThreadLocal MessageDigest** - Reusable hash computation
- **URL Parsing Cache** - Cached URL components for faster processing

#### User Interface | 用户界面
- **Reading Mode** - Distraction-free reading experience
- **Element Selection** - Block specific page elements
- **Custom Rules** - User-defined blocking rules
- **Whitelist Management** - Allow specific sites
- **Tab Management** - Multi-tab browsing support
- **Bookmarks** - Save and manage favorite sites
- **History** - Browsing history management

#### Settings | 设置
- **Anti-Fraud Configuration** - Enable/disable fraud protection features
- **API Configuration** - Configure third-party threat intelligence APIs
- **Protection Statistics** - View security protection stats
- **Data Sync** - Automatic risk data synchronization
- **Privacy Controls** - Clear browsing data options

### Technical Details | 技术细节

#### Architecture | 架构
- MVVM + Clean Architecture
- Hilt dependency injection
- Room database with Flow
- Kotlin Coroutines for async operations

#### Performance Metrics | 性能指标
- URL detection: 50-200% improvement
- Ad blocking: 100-500% improvement
- Threat detection: 30-50% improvement (parallel mode)
- Memory efficiency: 20-30% reduction

---

## [0.9.0] - 2024-01-01

### Added | 新增
- Initial beta release
- Basic ad blocking functionality
- Simple tracker blocking
- Core WebView implementation
- Basic UI components

### Changed | 更改
- Improved rule matching performance
- Enhanced UI responsiveness

### Fixed | 修复
- Memory leaks in WebView
- Crash on low-memory devices

---

## Version History | 版本历史

| Version | Date | Description |
|---------|------|-------------|
| 1.1.0 | 2025-02-16 | High-frequency ad creation blocking |
| 1.0.0 | 2024-01-15 | First stable release |
| 0.9.0 | 2024-01-01 | Beta release |

---

## Roadmap | 路线图

### Planned Features | 计划功能
- [ ] Cloud sync for rules and settings
- [ ] Custom filter list support
- [ ] DNS-level blocking option
- [ ] VPN integration
- [ ] Desktop browser extension sync
- [ ] Machine learning-based threat detection

### Under Consideration | 考虑中
- [ ] iOS version
- [ ] Desktop application
- [ ] Enterprise features

---

[1.0.0]: https://github.com/weiransoft/ClearBrowser/releases/tag/v1.0.0
[0.9.0]: https://github.com/weiransoft/ClearBrowser/releases/tag/v0.9.0
