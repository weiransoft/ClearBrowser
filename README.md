# ClearBrowser | 清爽浏览器

[English](#english) | [中文](#中文)

---

<a name="english"></a>
## English

### 🛡️ A Secure Android Browser with Built-in Anti-Fraud Protection

ClearBrowser is a privacy-focused Android browser with comprehensive security features including ad blocking, tracker prevention, malicious link detection, and anti-fraud protection.

### ✨ Features

#### 🔒 Security & Privacy
- **Ad Blocking** - Block ads using EasyList-compatible filter rules
- **Tracker Prevention** - Block analytics scripts and social trackers
- **Malicious Link Detection** - Detect and block phishing and malware sites
- **Anti-Fraud Protection** - Identify scam websites and fraudulent links
- **Hidden Link Scanner** - Detect hidden redirects and clickjacking attempts

#### 🚀 Performance
- **Optimized Rule Matching** - Aho-Corasick algorithm for fast multi-pattern matching
- **Domain Trie** - Efficient domain-based rule lookup
- **Parallel Detection** - Concurrent threat analysis for faster response
- **Memory Efficient** - Optimized data structures for minimal memory footprint

#### 🎯 User Experience
- **Reading Mode** - Distraction-free reading experience
- **Element Selection** - Block specific page elements
- **Custom Rules** - Create your own blocking rules
- **Whitelist Support** - Allow specific sites when needed
- **Tab Management** - Multi-tab browsing support

### 📱 Screenshots

| Home Screen | Security Status | Settings |
|:-----------:|:---------------:|:--------:|
| ![Home](docs/screenshots/home.png) | ![Security](docs/screenshots/security.png) | ![Settings](docs/screenshots/settings.png) |

### 🏗️ Architecture

```
ClearBrowser/
├── app/
│   └── src/main/java/com/clearbrowser/
│       ├── config/           # Configuration management
│       ├── core/             # Core WebView components
│       │   └── webview/      # SecureWebView implementation
│       ├── data/             # Data layer (Room database)
│       │   ├── database/     # DAOs and entities
│       │   └── repository/   # Repository pattern
│       ├── di/               # Dependency injection (Hilt)
│       ├── network/          # API clients
│       ├── performance/      # Performance optimization
│       │   └── algorithm/    # Aho-Corasick, Domain Trie
│       ├── security/         # Security modules
│       │   ├── adblocker/    # Ad blocking engine
│       │   ├── detection/    # Threat detection
│       │   ├── fraud/        # Anti-fraud detection
│       │   ├── malicious/    # Malicious link detection
│       │   └── privacy/      # Tracking blocker
│       ├── sync/             # Data synchronization
│       ├── ui/               # UI components (Activities, ViewModels)
│       └── util/             # Utility classes
└── docs/                     # Documentation
```

### 🔧 Tech Stack

- **Language**: Kotlin
- **Architecture**: MVVM + Clean Architecture
- **DI**: Hilt (Dagger)
- **Database**: Room
- **Async**: Coroutines + Flow
- **UI**: Material Design 3
- **Networking**: Retrofit + OkHttp

### 🚀 Getting Started

#### Prerequisites
- Android Studio Hedgehog (2023.1.1) or later
- JDK 17+
- Android SDK 34

#### Build & Run

```bash
# Clone the repository
git clone https://github.com/weiransoft/ClearBrowser.git
cd ClearBrowser

# Build debug APK
./gradlew assembleDebug

# Install on connected device
./gradlew installDebug
```

#### Run Tests

```bash
# Run unit tests
./gradlew test

# Run instrumented tests
./gradlew connectedAndroidTest
```

### 📖 Documentation

- [Architecture Guide](docs/ARCHITECTURE.md)
- [API Documentation](docs/API.md)
- [Contributing Guide](CONTRIBUTING.md)
- [Changelog](CHANGELOG.md)

### 🤝 Contributing

We welcome contributions! Please see our [Contributing Guide](CONTRIBUTING.md) for details.

1. Fork the repository
2. Create your feature branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m 'Add amazing feature'`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

### 📄 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

### 🙏 Acknowledgments

- [EasyList](https://easylist.to/) - Ad blocking filter lists
- [Aho-Corasick Algorithm](https://en.wikipedia.org/wiki/Aho%E2%80%93Corasick_algorithm) - Multi-pattern string matching
- Material Design Icons by Google

---

<a name="中文"></a>
## 中文

### 🛡️ 一款内置反诈防护的安全安卓浏览器

ClearBrowser 是一款注重隐私保护的安卓浏览器，可能是第一款完全大模型写的安卓浏览器，提供广告拦截、追踪器防护、恶意链接检测和反诈防护等全面的安全功能，同时还提供了隐藏链接扫描等额外功能，帮助用户保护个人隐私和防止网络诈骗，同时还提供了阅读模式、元素选择、自定义规则、白名单支持和标签页管理等额外功能，帮助用户更好地管理和保护自己的隐私。

### ✨ 功能特性

#### 🔒 安全与隐私
- **广告拦截** - 使用 EasyList 兼容的过滤规则拦截广告
- **追踪器防护** - 拦截分析脚本和社交媒体追踪器
- **恶意链接检测** - 检测并拦截钓鱼网站和恶意站点
- **反诈防护** - 识别诈骗网站和欺诈链接
- **隐藏链接扫描** - 检测隐藏重定向和点击劫持

#### 🚀 性能优化
- **优化的规则匹配** - Aho-Corasick 算法实现快速多模式匹配
- **域名 Trie 树** - 高效的域名规则查找
- **并行检测** - 并发威胁分析，响应更快
- **内存高效** - 优化的数据结构，最小化内存占用

#### 🎯 用户体验
- **阅读模式** - 无干扰的阅读体验
- **元素选择** - 拦截特定页面元素
- **自定义规则** - 创建您自己的拦截规则
- **白名单支持** - 需要时允许特定网站
- **标签页管理** - 多标签页浏览支持

### 🏗️ 项目结构

```
ClearBrowser/
├── app/
│   └── src/main/java/com/clearbrowser/
│       ├── config/           # 配置管理
│       ├── core/             # 核心 WebView 组件
│       │   └── webview/      # SecureWebView 实现
│       ├── data/             # 数据层 (Room 数据库)
│       │   ├── database/     # DAO 和实体类
│       │   └── repository/   # 仓库模式
│       ├── di/               # 依赖注入 (Hilt)
│       ├── network/          # API 客户端
│       ├── performance/      # 性能优化
│       │   └── algorithm/    # Aho-Corasick, 域名 Trie
│       ├── security/         # 安全模块
│       │   ├── adblocker/    # 广告拦截引擎
│       │   ├── detection/    # 威胁检测
│       │   ├── fraud/        # 反诈检测
│       │   ├── malicious/    # 恶意链接检测
│       │   └── privacy/      # 追踪器拦截
│       ├── sync/             # 数据同步
│       ├── ui/               # UI 组件 (Activities, ViewModels)
│       └── util/             # 工具类
└── docs/                     # 文档
```

### 🔧 技术栈

- **语言**: Kotlin
- **架构**: MVVM + Clean Architecture
- **依赖注入**: Hilt (Dagger)
- **数据库**: Room
- **异步处理**: Coroutines + Flow
- **UI**: Material Design 3
- **网络**: Retrofit + OkHttp

### 🚀 快速开始

#### 环境要求
- Android Studio Hedgehog (2023.1.1) 或更高版本
- JDK 17+
- Android SDK 34

#### 构建与运行

```bash
# 克隆仓库
git clone https://github.com/weiransoft/ClearBrowser.git
cd ClearBrowser

# 构建 Debug APK
./gradlew assembleDebug

# 安装到已连接设备
./gradlew installDebug
```

#### 运行测试

```bash
# 运行单元测试
./gradlew test

# 运行安卓测试
./gradlew connectedAndroidTest
```

### 📖 文档

- [架构指南](docs/ARCHITECTURE.md)
- [API 文档](docs/API.md)
- [贡献指南](CONTRIBUTING.md)
- [更新日志](CHANGELOG.md)

### 🤝 参与贡献

欢迎参与贡献！请查看 [贡献指南](CONTRIBUTING.md) 了解详情。

1. Fork 本仓库
2. 创建功能分支 (`git checkout -b feature/amazing-feature`)
3. 提交更改 (`git commit -m 'Add amazing feature'`)
4. 推送到分支 (`git push origin feature/amazing-feature`)
5. 创建 Pull Request

### 📄 许可证

本项目采用 MIT 许可证 - 详情请查看 [LICENSE](LICENSE) 文件。

### 🙏 致谢

- [EasyList](https://easylist.to/) - 广告过滤规则列表
- [Aho-Corasick 算法](https://en.wikipedia.org/wiki/Aho%E2%80%93Corasick_algorithm) - 多模式字符串匹配
- Google Material Design 图标

---

<div align="center">

**[⬆ Back to Top](#clearbrowser--清爽浏览器)**

Made with ❤️ by [weiransoft](https://github.com/weiransoft)

</div>
