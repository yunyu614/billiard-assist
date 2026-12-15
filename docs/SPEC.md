# 桌球辅助 · 独立 Xposed 模块设计（复刻 VSoul 台球辅助）

> 状态：draft v0.2（2026-12-15）·**取代 v0.1 的非 root 方案**
> 前提变更：**root 可用、LSPosed 可用** → 直接在 Soul 进程内取真实状态，不再需要截屏+CV 猜。
> 样本：`/storage/emulated/0/Download/ModRepo/VSoul-304-0.5.25.apk`（`io.github.vhukze.vsoul` 0.5.25 / VC304，libxposed 模块，scope `cn.soulapp.android`）
> 目标产物：**单个 APK**，只做桌球辅助线这一件事，装进 LSPosed 勾选 Soul 即用。

---

## 1. 目标与非目标

### 1.1 目标

| # | 目标 | 验收 |
|---|---|---|
| G1 | 独立 APK，LSPosed 加载后只对 `cn.soulapp.android` 生效 | 装好后勾选 Soul，进对局即出线 |
| G2 | 对局中在母球瞄准时叠加：母球主轨迹、目标球分支、库边反弹段、落袋预测 | 与 VSoul 同帧对照，线段端点差 < 2px |
| G3 | 己方/对方/摔袋用不同颜色区分，落袋点带文字标注 | 视觉与样本一致（§5.4） |
| G4 | 一个开关控制开关，开关状态热生效（不用重启 Soul） | 关→线消失；开→下一帧出线 |
| G5 | 不影响 Soul 其它功能，不做任何"自动击球" | 无触摸注入、无输入法/聊天相关 hook |

### 1.2 非目标（与样本刻意切割）

- 不移植：BeanShell 插件引擎（`bsh/`）、设置中心（`un.java` 的 60+ 开关）、聊天/广场/匹配相关 hook、远程权益校验（`oi.J()`）、云配置。
- 不做自动瞄准/自动击球/触摸注入。
- 不做账号、网络、上传；模块**不需要网络权限**。
- 不依赖 Soul 版本固定：页面协议按"特征匹配 + 失败静默"设计。

---

## 2. 样本实现还原（要复刻的东西）

### 2.1 注入链路（`m9.java`）

```
hook WebView.loadUrl / loadDataWithBaseURL
   └─ 参数命中 "http://127.0.0.1:" 且含 "/index.html" → 记为游戏页
hook WebMessagePort.postMessage（旁路观察，可省）
Activity.onResumed → 若是 SoulHouse* → 递归扫 View 树找 WebView（getUrl/getOriginalUrl 兜底）
   └─ 命中同一 URL → 记为游戏页
每 1.5s：反射 evaluateJavascript("window.__vsAimOverlay ? __vsAimOverlay.stats.status : null")
   ├─ 返回 null  → 注入三段 JS（probe + math + overlay）
   └─ 返回字符串 → 记日志（drawn / balls-moving / no-aim …）
关闭开关 → 注入拆除脚本（stop() + remove canvas + delete 全局）
```

要点：**判断"是否已注入"靠页面全局变量的存在性**，不靠 Java 侧状态；页面刷新后自动重注入。

### 2.2 三段 JS 资产

| 资产 | 作用 | 大小 |
|---|---|---|
| `game-probe.js` | 遍历 Cocos 场景（深 ≤40、节点 ≤6000），产出球/瞄准/力度/几何快照；`shotState()` 用 `physics.turnStart`、`serverData.process == GPT_AIM`、`aimLineOpacity` 判定瞄准相位；`nativeTable()` 打包原生物理参数 | 9.6 KB |
| `billiards-path.js` | 纯数学：`circle` / `capsule` / `predict` / `ballSide` | 8.5 KB |
| `billiards-overlay.js` | 页面内全屏 canvas（`z-index:2147483647`、`pointer-events:none`），50ms 节流、稳定 3 帧才画、配色与中文标注 | 10.4 KB |

三段一次性拼成单个 `evaluateJavascript` 调用注入（样本即如此），版本号 `probe-5` / `aim-6-ready` 用于幂等判断。

### 2.3 预测器行为（复刻要点）

- 事件驱动模拟，`horizon 15s`、`events ≤100`、`segments ≤180`；
- 每 tick（1/60s）：`speed > drag` → `v *= dragScale`，否则 `|v| -= dragAcc`；
- 球-球：法向冲量交换（等质量、restitution=1）；库边：镜像反射（带 `normal`，兜底模型再乘 `sqrt(0.8)`）；
- 袋口：圆命中即 `pocket` 事件，回溯 `parents` 打 `potPath / opponentPath / scratchPath / neutralPath` 标记；
- 绘制：母球链 `#63F5FF` 实线、目标球链 `#FFD45A` 虚线、己方落袋 `#69FF48`、摔袋/对方 `#FF5263`，透明度 `max(0.25, min(0.95, energy))`。

---

## 3. 前提与可行性（M0 实测支撑）

| 事实 | 结论 |
|---|---|
| Soul 前台 Activity = `cn.soulapp.android/cn.soulapp.cpnt_voiceparty.soulhouse.SoulHouseActivity` | 与样本按 `SoulHouse` 匹配的逻辑一致，扫描目标明确 |
| 游戏页由 Soul 本地服务提供：`127.0.0.1:43471/index.html`，标题「桌球 - 鸿运互动（LUKSDK）」，Cocos Creator 3.4.2 | 页面特征稳定，`startsWith("http://127.0.0.1:") && contains("/index.html")` 命中即可（已有实测） |
| 台球页**无 `FLAG_SECURE`** | 与模块无关了（不再截屏），但留作调试手段 |
| Soul 未开 WebView 调试（无 `webview_devtools_remote` socket） | 与模块无关：Xposed 走 `evaluateJavascript` 反射，不需要 devtools |
| 物理常量已解出（`docs/PHYSICS.md`）：`timeStep 1/60`、`drag 5`、`dragScale 0.979`、`dragAcc 0.0617284`、`maxPower 2200`、球半径 20 局部单位、力度 1:1 映射 | 页面内 JS 直接用局部单位，**不需要**像素换算；C′ 的常量可作为 Java 侧自检与离线回归基准 |

> v0.1 的"截屏 + CV + 悬浮窗"方案**搁置**（记录在 `docs/PROBE.md`、`probe/geom/`）。它仅在这些情况下才有意义：LSPosed 不可用、或 Soul 把游戏搬进 native 渲染。

---

## 4. 目标架构

```
┌──────────────────── <PKG> (单 APK) ────────────────────┐
│ :app 进程（设置页）                                     │
│  MainActivity：开关 + 状态 + 版本 + 跳转 LSPosed        │
│  Settings（SharedPreferences）→ 供 hook 侧远程读取      │
├────────────────────────────────────────────────────────┤
│ Soul 进程（被注入，libxposed API 102）                  │
│  BilliardsModule extends XposedModule                   │
│   ├─ onPackageLoaded / onPackageReady：只对 Soul 生效   │
│   ├─ WebViewInjector：hook loadUrl/loadDataWithBaseURL  │
│   ├─ ViewTreeScanner：Activity resumed 时兜底找 WebView │
│   ├─ InjectScheduler：1.5s 节拍，读状态 → 注入/拆除     │
│   └─ GameLog：环形日志，导出到 /sdcard/Download/DSH-Go  │
├────────────────────────────────────────────────────────┤
│ assets/  game-probe.js · billiards-path.js ·            │
│          billiards-overlay.js（取自样本，原样保留）      │
└────────────────────────────────────────────────────────┘
```

### 4.1 模块元数据（LSPosed 必需）

```
META-INF/xposed/java_init.list   →  com.<pkg>.BilliardsModule
META-INF/xposed/module.prop      →  minApiVersion=101 / targetApiVersion=102 / staticScope=true
META-INF/xposed/scope.list       →  cn.soulapp.android
AndroidManifest.xml              →  meta-data xposedmodule/xposeddescription/xposedminversion
```

### 4.2 hook 清单（只保留必要）

| 目标 | 用途 | 失败处理 |
|---|---|---|
| `android.webkit.WebView.loadUrl(String)` | 命中游戏页 URL | 忽略 |
| `com.tencent.smtt.sdk.WebView.loadUrl(String)` | X5 内核兜底 | 类不存在则跳过 |
| `WebView.loadDataWithBaseURL(...)` | 少数内嵌加载路径 | 忽略 |
| `Activity.onResumed`（`Application.ActivityLifecycleCallbacks`） | 扫 View 树兜底定位 WebView | 忽略 |

其余（`postMessage`、dex 扫描、`attach` hook、`loadUnknownDex`）**不移植**——那是样本为了注入自定义插件引擎才需要的。

### 4.3 注入状态机

```
IDLE ──命中游戏页──> PROBING ──1.5s 轮询取 stats.status──> INJECTED
                        │  null（未注入）
                        └──> 注入三段 JS ──> PROBING
INJECTED ──开关关闭 / WebView detach / Activity 销毁──> 注入 cleanup ──> IDLE
```

- 轮询值语义沿用样本：`null`（无全局）、`waiting-for-game`、`waiting-for-aim`、`balls-moving`、`no-aim`、`cue-not-aligned`、`missing-pockets`、`drawn`；
- 页面切换（URL 变）时先 cleanup 再重新注入，避免残留第二个 canvas。

---

## 5. 配置与交互

### 5.1 设置页（极简）

| 项 | 默认 | 说明 |
|---|---|---|
| 启用辅助 | 开 | 总开关，热生效 |
| 只给自己的回合出线 | 关 | 映射到 JS 的 `myTurn` 判定 |
| 显示反弹段 | 开 | 关掉只画第一段 |
| 预测落袋标注 | 开 | 关掉只画线不标注 |
| 线宽 / 透明度下限 | 2 / 0.25 | 对齐样本默认 |
| 日志级别 | 简 | 简/详细，详细含每次轮询的 status |

### 5.2 配置同步方式

模块设置页写自己进程的 `SharedPreferences`；hook 侧用 libxposed 的**远程偏好**读取（样本即 `getRemotePreferences("soul-agent")` 同一机制）。写入后下一次 1.5s 节拍生效，不重启。

### 5.3 视觉规格（照抄样本）

| 元素 | 颜色 | 线宽 | 其他 |
|---|---|---|---|
| 母球链 | `#63F5FF` | 2 | 实线 |
| 目标球链 | `#FFD45A` | 2 | 虚线 `[7,4]` |
| 己方落袋路径 | `#69FF48` | 4 | 实线 + `shadowBlur 8` |
| 摔袋 / 对方落袋 | `#FF5263` | 4 | 实线 |
| 事件点 | 同色 | 3–4 | 画圆 |
| 落袋圈 | 同色 | 3 | r=13，落点上方 18px 写字 |
| 文案 | — | — | `预测落袋` / `预测对方球落袋` / `预测母球落袋` |

---

## 6. 目录结构与构建

```
billiard-xposed/
├─ app/src/main/
│  ├─ AndroidManifest.xml
│  ├─ assets/{game-probe.js,billiards-path.js,billiards-overlay.js}
│  ├─ assets/xposed/{java_init.list,module.prop,scope.list}
│  ├─ res/values/strings.xml
│  └─ java/com/<pkg>/
│     ├─ BilliardsModule.java     // XposedModule 入口
│     ├─ WebViewInjector.java     // hook + 反射 evaluateJavascript
│     ├─ ViewTreeScanner.java     // View 树兜底
│     ├─ InjectScheduler.java     // 1.5s 节拍 + 状态机
│     ├─ Prefs.java               // 远程偏好读取
│     ├─ GameLog.java             // 环形日志 + 导出
│     └─ MainActivity.java        // 开关页
└─ build.sh
```

构建（本机已验证可行，无 Gradle）：

```bash
source /tmp/omnix-toolchain/env.sh          # android.jar (API 34) + r8/d8
javac -source 8 -target 8 -classpath "$ANDROID_JAR:lib/libxposed-api-102.0.0.jar" -d out/classes $(find src -name '*.java')
java -cp "$D8_JAR" com.android.tools.r8.D8 --min-api 26 --output out/dex $(find out/classes -name '*.class')
aapt package -f -M src/main/AndroidManifest.xml -S src/main/res -A src/main/assets -I "$ANDROID_JAR" -F out/base.apk
(cd out/dex && zip -q ../base.apk classes.dex)
zipalign -f 4 out/base.apk out/aligned.apk
apksigner sign --ks debug.keystore --out out/桌球辅助-xposed.apk out/aligned.apk
```

- `libxposed-api-102.0.0.jar` 从 `io.github.libxposed:api:102.0.0` 取（maven 可用，已实测）；
- 复用工作区已有的 `/root/workspace/dqzb/mod/lib/xposed-api.jar` 只是**旧 de.robv Xposed API**，不适用本模块，勿混用。

---

## 7. 里程碑

| 里程碑 | 交付物 | 验收 |
|---|---|---|
| **M1 注入链路（0.5d）** | 模块骨架 + hook + 命中日志，注入一句 `window.__probeAlive=1` | LSPosed 勾选后进对局，日志出现「命中游戏页」与注入成功 |
| **M2 复刻功能（1d）** | 三段 JS 原样注入 + 状态机 + 开关 | 对局中出线，与 VSoul 同帧对照端点差 < 2px |
| **M3 稳定性（1d）** | 页面切换 cleanup、多 WebView、前后台、热开关、异常兜底（JS 报错不影响 Soul） | 连续 30 分钟：不崩、不重复 canvas、开关即时生效 |
| **M4 打包（0.5d）** | 签名 APK + 安装说明 + 自测清单 | 干净机器：装模块 → LSPosed 勾选 → 进对局即用 |

---

## 8. 风险与对策

| 风险 | 影响 | 对策 |
|---|---|---|
| Soul 换页面路径（不再 `127.0.0.1/index.html`） | 注入不命中 | 兜底：View 树扫描 + URL 特征放宽到"含 index.html 且为本地地址"；日志打出实际 URL 便于快速适配 |
| X5 内核 WebView 不认 `evaluateJavascript` 反射 | 注入失败 | 同时尝试 `com.tencent.smtt.sdk.WebView` 的 `evaluateJavascript`（样本覆盖两种）；失败写日志不抛 |
| 游戏改版导致场景节点名变化 | 探针取不到数 | `sample()` 已按多特征匹配 + `System.get('chunks:///_virtual/Physics.ts')` 兜底；日志显示卡在哪个 status |
| `evaluateJavascript` 回调在非主线程 | 反射异常 | 统一 `Handler(Looper.getMainLooper())` 投递（样本同做法） |
| 注入 JS 报错影响游戏 | 用户掉线/卡顿 | 全部用 IIFE 包裹 + try/catch，覆盖 `window.onerror` 前不抛；出线前有 `stableFrames` 静默期 |
| 与其它模块（含 VSoul 本身）同时注入 | 两个 canvas 打架 | 检测 `window.__vsAimOverlay` 已存在时让位并日志提示"检测到 VSoul，二者择一" |
| LSPosed 版本/API 不匹配 | 模块不加载 | `minApiVersion=101/targetApiVersion=102`；不满足时设置页给出明确提示 |

---

## 9. 附录

### 9.1 与样本的字段对照

| 样本 | 本模块 |
|---|---|
| `__vsProbe.sample()`（probe-5） | 原样保留，版本号不改 |
| `__vsBilliardsMath.predict()` | 原样保留 |
| `__vsAimOverlay.stats` | 原样保留 + 增加 `config` 字段读开关 |
| `getRemotePreferences("soul-agent")` | 换成 `<pkg>_prefs`，键名精简（§5.1） |
| `VSoulModule` 的 dex 扫描/插件引擎 | 不移植 |

### 9.2 已解出的物理常量（用于自检与离线回归）

见 `docs/PHYSICS.md` 与 `probe/cx/constants.json`：`timeStep 1/60`、`drag 5`、`dragScale 0.979`、`dragAcc (5/60)/1.35`、`maxPower 2200`、力度 1:1、球半径 20 局部单位；换算到 1200×2608 屏幕为 1.6 px/单位（球 r=32px 实测验证）。页面内计时直接用局部单位，Java 侧只在日志里做展示。

### 9.3 旧方案（非 root）的去向

`docs/PROBE.md` 与 `probe/geom/`（台面几何实测、Hough 参数、CV 参数初值）保留存档；M1 的 CV 骨架代码在 `billiard-assist/`，作为"LSPosed 不可用时的降级路径"留着，不进主线。
