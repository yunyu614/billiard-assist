# 项目归档 · Billiard Assist

> 归档时间：2026-12-15 · 版本：v1.1.0 · 作者：liancan
> 仓库：<https://github.com/yunyu614/billiard-assist>
> 发布：<https://github.com/yunyu614/billiard-assist/releases/tag/v1.1.0>

---

## 1. 一句话结论

把 VSoul 模块里的「台球辅助线」拆成独立 **LSPosed 模块**（双 API 入口），在 Soul 的 Cocos H5 桌球页里注入三段 JS 做轨迹预测：**已发布 v1.1.0，源码与 APK 均公开**。

## 2. 交付物

| 产物 | 位置 |
|---|---|
| 源码仓库 | `yunyu614/billiard-assist`（MIT） |
| 发布包 | Release `v1.1.0` → `billiard-assist-v1.1.0.apk`（91 KB） |
| 模块包名 | `com.liancan.billiardx`（versionCode 2 / versionName 1.1.0） |
| 设计文档 | `docs/SPEC.md`（v0.2，Xposed 方案） |
| 物理常量 | 工作区 `docs/PHYSICS.md` + `probe/cx/constants.json`（解混淆产出） |
| 实测记录 | 工作区 `docs/PROBE.md`（M0 四项探测） |
| 酷安文案 | 会话内已给（标题 + 正文 + 一句话简介） |

## 3. 技术要点

### 注入链路
```
WebView.loadUrl / loadDataWithBaseURL  命中 http://127.0.0.1:*/index.html
Activity.onResumed（类名含 SoulHouse） 扫 View 树兜底找 WebView
        ↓ 反射 evaluateJavascript（系统 WebView + 腾讯 X5 两套都试）
1.5s 节拍：未注入 → 灌 __bxCfg + game-probe.js + billiards-path.js + billiards-overlay.js
           开关关闭 → 注入 cleanup（stop + 移除 canvas + 清全局）
```

### 双入口（兼容不同框架）
| 入口 | 文件 | 适用 |
|---|---|---|
| 经典 Xposed API | `assets/xposed_init` → `LegacyEntry` | LSPosed 各分支 / EdXposed |
| libxposed 102 | `assets/xposed/java_init.list` → `BilliardsModule` | 新版 LSPosed |

两者共用 `HookApi` 适配层（hook loadUrl / hook onResumed / 读远程偏好）。

### JS 侧（源自样本，仅加 4 个配置钩子）
`window.__bxCfg = {myTurnOnly, showBounce, showPot, lineWidth}`。

## 4. 走过的弯路（都已订正，勿重犯）

1. **最早想走非 root**：截屏 + CV + 悬浮窗。实测可行（台球页无 `FLAG_SECURE`、球杆方向可测、几何 2.006:1 自检通过），但精确度天然不如进程内取数；root + LSPosed 可用后整条搁置。
2. **误判"游戏自绘瞄准线"**：把一条浅青线当成原生瞄准线，实际是 VSoul 自己的叠加——它用 `globalAlpha ∈ [0.25, 0.95]` + `shadowBlur` 渲染，`#63F5FF` 会漂到 `#A6EDF3` 甚至更淡。**颜色不能作为"线是谁画的"判据**。
3. **WebView DevTools 不存在**：`/proc/net/unix` 里只有本机其它 App 的 `webview_devtools_remote_<pid>`，Soul 没开调试 → CDP 注入方案作废。
4. **APK 装不上、被要求用 Shizuku 装**：漏写 `<uses-sdk>`，aapt 按 `targetSdkVersion < 4` 处理，现代安装器直接拒绝。补 `minSdk 26 / targetSdk 34` 解决。
5. **LSPosed 认不到模块**：只给 libxposed 入口时部分框架不认 → 加经典 API 双入口。

## 5. 关键实测数据（1200×2608 竖屏）

| 项 | 值 |
|---|---|
| 台呢内框 | 738 × 1427 px（x 230–968，y 516–1943） |
| 袋口中心跨度 | 686 × 1376 px → **2.006 : 1**（标准台面，自检通过） |
| 球半径 / 直径 | 32 px / 64 px |
| 角袋 / 中袋视觉半径 | 51 px / 34 px |
| 球杆轴向（两帧） | 90.0° / 93.0°（HoughLinesP，±0.2°） |
| 物理常量（解混淆所得） | `timeStep 1/60`、`drag 5`、`dragScale 0.979`、`dragAcc (5/60)/1.35`、`maxPower 2200`、球半径 20 局部单位、力度 1:1 |
| 局部单位 → 像素 | **1.6 px/unit**（球半径 20↔32、球直径 40↔64 双向验证） |

## 6. 已知限制 / 待办

- Soul 大版本更新若改掉游戏页 URL 或场景节点名，注入会失效；日志里能看到卡在哪个 `status`，改匹配规则即可。
- 与 VSoul 同时启用会有两个 canvas 打架，建议二者择一。
- 当前签名是自签名 debug keystore，后续升级必须用同一个 keystore 覆盖安装。
- LSPatch（免 root 补丁）加载不了独立模块，只能走 root 的 LSPosed。
- 可选增强：开关状态改成 hook 内热读（现为 1.5s 节拍轮询）。

## 7. 本地残留清理记录（2026-12-15）

| 目录 | 清理前 | 清理后 | 说明 |
|---|---|---|---|
| `vsoul/` | 12 MB | 7.5 KB | 删反编译产物、重复 APK、日志 |
| `probe/` | 15 MB | 23 KB | 删游戏构建副本、几何原图、解混淆中间产物；保留 `deobf.py` + `constants.json` |
| `docs/img` | 5.2 MB | 0.5 MB | 标注图 PNG → JPG（266 KB + 252 KB） |
| `billiard-assist/` | 236 KB | 83 KB | 删构建输出（非 root 骨架的源码保留作降级参考） |
| `/sdcard/Download/DSH-Go/` | 含 13 MB 游戏副本与多版 APK | 仅留 `桌球辅助-v1.1.0.apk` | — |
