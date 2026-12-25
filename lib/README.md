# lib/ 第三方 jar 来源说明

| 文件 | 来源 | 版本/说明 |
|---|---|---|
| `libxposed-api-102.jar` | libxposed API（Xposed 现代 API） | API 102，编译期依赖，运行时由 LSPosed 等框架提供 |
| `xposed-api-legacy.jar` | Xposed Framework 旧版 API（de.robv.android.xposed） | legacy API，编译期依赖 |
| `api-src.jar` | 上述 API 的源码包 | 仅供查阅接口定义，不参与打包 |

以上 jar 仅作编译期 stub 使用，APK 运行时不打包框架实现；升级时请同步更新本表版本号。
