# 桌球辅助 · Billiard Assist (Xposed)

Soul App 内「桌球」小游戏的**击球轨迹辅助线**，独立 Xposed 模块，只做数学预测，不含自动击球。

作者：**liancan** · <https://github.com/yunyu614>
项目主页：<https://github.com/yunyu614/billiard-assist>

> 本项目与 Soul 官方无任何关联。仅供学习 Android 逆向与 Xposed 框架开发使用。

---

## 功能

- 瞄准时在球桌上叠加**母球主轨迹**、**目标球分支**、**库边反弹段**
- 按球型自动区分**己方 / 对方 / 母球摔袋**，落袋点画圈并标注
- 只给自己的回合出线、显示/隐藏反弹段、落袋标注、线宽 4 档
- 开关热生效，不用重启 Soul
- 运行日志可在 App 内导出（`Android/data/com.liancan.billiardx/files/logs/`）

## 兼容性

| 项 | 说明 |
|---|---|
| 系统 | Android 8.0+（minSdk 26 / targetSdk 34） |
| 框架 | LSPosed（经典 Xposed API 与 libxposed API 102 **双入口**，认哪个走哪个） |
| 作用域 | `cn.soulapp.android` |
| 权限 | **无**（不申请网络、存储、悬浮窗，全都不需要） |

## 安装

1. 安装 `release/桌球辅助-v1.1.0.apk`
2. LSPosed → 模块 → 启用「桌球辅助」
3. 作用域勾选 **Soul**
4. 强制停止 Soul 后重新打开，进入桌球对局

> 注意：本项目是 **LSPosed 模块**，不是 LSPatch 补丁。LSPatch 那种免 root 方案不会把独立模块加载进 Soul。

## 工作原理

```
WebView.loadUrl / loadDataWithBaseURL  ──命中 http://127.0.0.1:*/index.html──┐
Activity.onResumed（类名含 SoulHouse）──扫 View 树找 WebView──────────────────┤
                                                                              ▼
                                              反射 evaluateJavascript 注入三段 JS
                              ┌────────────────────────────────────────────────┐
                              │ game-probe.js       读 Cocos 场景图拿球/瞄准/几何 │
                              │ billiards-path.js   事件驱动台球物理预测          │
                              │ billiards-overlay.js 页面内 canvas 画线           │
                              └────────────────────────────────────────────────┘
```

预测器每 50ms 跑一次，球静止 3 帧后才出线；球一动立即隐藏。

## 目录

```
app/
├─ build.sh                      # 无 Gradle，javac + d8 + aapt + apksigner
└─ src/main/
   ├─ AndroidManifest.xml
   ├─ assets/
   │  ├─ js/{game-probe,billiards-path,billiards-overlay}.js
   │  ├─ xposed/{java_init.list,module.prop,scope.list}   # libxposed 入口
   │  └─ xposed_init                                      # 经典 Xposed 入口
   ├─ res/
   └─ java/com/liancan/billiardx/
      ├─ BilliardsModule.java   # libxposed 入口
      ├─ LegacyEntry.java       # 经典 API 入口
      ├─ HookApi.java           # 框架适配层
      ├─ Injector.java          # 定位 WebView + 注入/拆除
      ├─ Prefs.java / GameLog.java / AppInfo.java
      └─ ui: MainActivity / Theme / SwitchView
lib/   预编译的 API jar（libxposed 102 + 经典 Xposed API）
docs/  SPEC.md（设计与里程碑）
```

## 自行构建

环境：JDK 8+、Android SDK 的 `android.jar`、`r8.jar`、`aapt`、`zipalign`、`apksigner`。

```bash
export ANDROID_JAR=/path/to/android.jar
export D8_JAR=/path/to/r8.jar
cd app && bash build.sh
# 产物：app/out/桌球辅助-xposed.apk
```

`build.sh` 里的 `$ANDROID_JAR` / `$D8_JAR` 默认从 `/tmp/omnix-toolchain/env.sh` 读取，改掉这两行即可用于任意环境。

## 声明 / Disclaimer

本模块仅用于学习 Android 逆向与 Xposed 框架开发，只做击球轨迹的数学预测，
不含自动瞄准、自动击球或任何修改对局数据的逻辑。
请在遵守《Soul 用户协议》的前提下自行决定是否使用，
因使用本模块产生的账号风险与后果由使用者自行承担。
项目与 Soul 官方无任何关联，代码按 MIT 协议开源。

This module is for studying Android reverse engineering and Xposed development only.
It performs mathematical trajectory prediction and contains **no** auto-aim,
auto-shot or game-data modification. Use it at your own risk; the author is not
responsible for any account penalty. Not affiliated with Soul.

## 许可

[MIT](LICENSE) © 2026 liancan

## 维护状态

本项目为个人自用工具，低频维护；已发布版本见 [Releases](https://github.com/yunyu614/billiard-assist/releases)，问题可在 Issues 反馈，不保证及时修复。
