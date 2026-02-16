# Contributing to ClearBrowser | 贡献指南

[English](#english) | [中文](#中文)

---

<a name="english"></a>
## English

### Welcome!

Thank you for your interest in contributing to ClearBrowser! This document provides guidelines and instructions for contributing.

### Code of Conduct

By participating in this project, you agree to maintain a respectful and inclusive environment for all contributors.

### How to Contribute

#### Reporting Bugs

1. Check if the bug has already been reported in [Issues](https://github.com/weiransoft/ClearBrowser/issues)
2. If not, create a new issue with:
   - Clear, descriptive title
   - Steps to reproduce
   - Expected behavior
   - Actual behavior
   - Device/Android version
   - Screenshots (if applicable)

#### Suggesting Features

1. Check existing issues for similar suggestions
2. Create a new issue with the `enhancement` label
3. Describe the feature and its benefits

#### Pull Requests

1. **Fork & Clone**
   ```bash
   git clone https://github.com/weiransoft/ClearBrowser.git
   cd ClearBrowser
   ```

2. **Create a Branch**
   ```bash
   git checkout -b feature/your-feature-name
   # or
   git checkout -b fix/your-bug-fix
   ```

3. **Make Changes**
   - Follow the code style guidelines
   - Add tests for new functionality
   - Update documentation

4. **Test Your Changes**
   ```bash
   ./gradlew test
   ./gradlew connectedAndroidTest
   ./gradlew lint
   ```

5. **Commit Changes**
   ```bash
   git commit -m "type: description"
   ```
   
   Commit types:
   - `feat:` New feature
   - `fix:` Bug fix
   - `docs:` Documentation
   - `style:` Code style (formatting)
   - `refactor:` Code refactoring
   - `test:` Adding tests
   - `chore:` Maintenance

6. **Push & Create PR**
   ```bash
   git push origin feature/your-feature-name
   ```

### Code Style

#### Kotlin
- Follow [Kotlin Coding Conventions](https://kotlinlang.org/docs/coding-conventions.html)
- Use meaningful variable and function names
- Add KDoc comments for public APIs
- Maximum line length: 120 characters

#### Example
```kotlin
/**
 * Analyzes a URL for potential security threats.
 *
 * @param url The URL to analyze
 * @param pageUrl The parent page URL for context
 * @return ThreatAnalysis containing risk score and detected threats
 */
fun analyzeUrl(url: String, pageUrl: String): ThreatAnalysis {
    // Implementation
}
```

### Project Structure

```
app/src/main/java/com/clearbrowser/
├── config/          # Configuration classes
├── core/            # Core functionality
├── data/            # Data layer (database, network)
├── di/              # Dependency injection modules
├── performance/     # Performance optimization
├── security/        # Security features
├── sync/            # Data synchronization
├── ui/              # UI components
└── util/            # Utility classes
```

### Testing

- Write unit tests for business logic
- Write instrumented tests for UI components
- Aim for >80% code coverage on new code

---

<a name="中文"></a>
## 中文

### 欢迎！

感谢您有兴趣为 ClearBrowser 做出贡献！本文档提供了贡献的指南和说明。

### 行为准则

通过参与本项目，您同意为所有贡献者维护一个尊重和包容的环境。

### 如何贡献

#### 报告 Bug

1. 检查 [Issues](https://github.com/weiransoft/ClearBrowser/issues) 中是否已有相同问题
2. 如果没有，创建新 Issue 并包含：
   - 清晰、描述性的标题
   - 复现步骤
   - 预期行为
   - 实际行为
   - 设备/Android 版本
   - 截图（如适用）

#### 功能建议

1. 检查是否有类似建议
2. 创建带有 `enhancement` 标签的新 Issue
3. 描述功能及其好处

#### Pull Request 流程

1. **Fork & Clone**
   ```bash
   git clone https://github.com/weiransoft/ClearBrowser.git
   cd ClearBrowser
   ```

2. **创建分支**
   ```bash
   git checkout -b feature/your-feature-name
   # 或
   git checkout -b fix/your-bug-fix
   ```

3. **进行更改**
   - 遵循代码风格指南
   - 为新功能添加测试
   - 更新文档

4. **测试更改**
   ```bash
   ./gradlew test
   ./gradlew connectedAndroidTest
   ./gradlew lint
   ```

5. **提交更改**
   ```bash
   git commit -m "type: description"
   ```
   
   提交类型：
   - `feat:` 新功能
   - `fix:` Bug 修复
   - `docs:` 文档
   - `style:` 代码风格（格式化）
   - `refactor:` 代码重构
   - `test:` 添加测试
   - `chore:` 维护

6. **推送并创建 PR**
   ```bash
   git push origin feature/your-feature-name
   ```

### 代码风格

#### Kotlin
- 遵循 [Kotlin 编码规范](https://kotlinlang.org/docs/coding-conventions.html)
- 使用有意义的变量和函数名
- 为公共 API 添加 KDoc 注释
- 最大行长度：120 字符

#### 示例
```kotlin
/**
 * 分析 URL 的潜在安全威胁。
 *
 * @param url 要分析的 URL
 * @param pageUrl 父页面 URL，用于上下文
 * @return ThreatAnalysis 包含风险评分和检测到的威胁
 */
fun analyzeUrl(url: String, pageUrl: String): ThreatAnalysis {
    // 实现
}
```

### 项目结构

```
app/src/main/java/com/clearbrowser/
├── config/          # 配置类
├── core/            # 核心功能
├── data/            # 数据层（数据库、网络）
├── di/              # 依赖注入模块
├── performance/     # 性能优化
├── security/        # 安全功能
├── sync/            # 数据同步
├── ui/              # UI 组件
└── util/            # 工具类
```

### 测试

- 为业务逻辑编写单元测试
- 为 UI 组件编写仪器测试
- 新代码覆盖率目标 >80%

---

<div align="center">

Thank you for contributing! | 感谢您的贡献！

</div>
