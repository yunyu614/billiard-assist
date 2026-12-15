# 更新日志

## v1.1.0

- 包名改为 `com.liancan.billiardx`，加入作者 **liancan** 与 GitHub 链接
- 设置页整体重构：渐变头部、状态胶囊、卡片式分组、可点击链接、声明区
- 修复 **安装被拒 / 被要求用 Shizuku 安装**：补上 `uses-sdk`（此前被识别成 targetSdkVersion < 4 的老包）
- 新增**经典 Xposed API 入口**（`assets/xposed_init`），与 libxposed 102 双入口共存，兼容更多 LSPosed 分支
- JS 侧新增 4 个配置钩子：`myTurnOnly` / `showBounce` / `showPot` / `lineWidth`
- 资源读取改为 classloader 直读模块 APK，去掉对 `getModuleApplicationInfo()` 的依赖

## v1.0.0

- 首个可用版本：WebView 注入 + 三段 JS + 基础设置页
