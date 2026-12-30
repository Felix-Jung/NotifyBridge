# NotifyBridge（通知流转）

<p>
  <strong>一款轻量、开源、支持收发一体的 Android 实时通知流转工具。</strong><br />
  将 Android 手机收到的通知实时、低延迟、端到端加密地流转到 <strong>iPhone（Bark）</strong>、<strong>另一台 Android 手机（跨网加密直连）</strong>，或 <strong>飞书 / 钉钉 / 企业微信 / ntfy / 自定义 Webhook</strong>。
</p>

<p>
  <img alt="Android API 26+" src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white" />
  <a href="https://github.com/Felix-Jung/NotifyBridge/actions/workflows/build-apk.yml"><img alt="Android CI" src="https://github.com/Felix-Jung/NotifyBridge/actions/workflows/build-apk.yml/badge.svg" /></a>
  <img alt="Kotlin 2.3" src="https://img.shields.io/badge/Kotlin-2.3.10-7F52FF?logo=kotlin&logoColor=white" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Liquid%20Glass-4285F4?logo=jetpackcompose&logoColor=white" />
  <img alt="License MIT" src="https://img.shields.io/badge/License-MIT-blue" />
</p>

---

## 核心特性

- **多端实时流转（插件化通道架构）**
  - **iPhone（Bark 官方 / 自建）**：支持 Bark v2 JSON 推送、端到端 AES（CBC/GCM）加密与每条消息随机 IV、推送级别（`active` / `timeSensitive` / `passive` / `critical`）、自定义铃声与图标。
  - **安卓跨网互传（收发一体，免自建服务器）**：两台安卓都只需安装本 App。接收机开启「本机接收」直接展示**配对二维码**（内含本机名称、随机频道与 AES-256-GCM 密钥），发件机点「**扫码配对安卓**」扫一下即**一步自动绑定并验证连通**（亦支持从相册识别二维码或复制 `NB1:...` 口令）；中继（默认 `ntfy.sh`，支持自建/镜像）全程只看得到密文，接收机本地解密后直接弹出系统原生通知并附带**验证码一键复制**按钮。
  - **飞书 / 钉钉 / 企业微信 / ntfy / 通用 Webhook**：通道编辑页内置一键模板，支持 `POST`/`PUT`、自定义 JSON Headers、JSON 安全转义模板渲染，并自动识别飞书/钉钉/企业微信 HTTP 200 下的业务拒绝错误码。
- **多设备同绑轻松区分**
  - 支持在「设置 → 本机标识」自定义本机名称（留空自动读取设备型号/系统名）。
  - 推送标题自动添加 `[设备名]` 前缀，Bark 通知分组 `group` 默认按**设备名**归类（支持按设备 / 按应用 / 不分组三档切换），Webhook 同步提供 `{{device}}` 变量。
- **智能验证码提取与国产 ROM 防打码**
  - 自动识别中英文短信/App 通知中的一次性验证码（支持 `【123456】`、`G-482910`、括号备注、英文 `code is ...` 等常见格式，过滤金额/日期/尾号误判）。
  - 针对国产定制安卓将验证码通知打码成 `******` 的问题，提供可选的 **「短信直读补全（防星号）」** 开关（直接读取原始未打码短信全文并自动抑制重复打码通知），内置分品牌 ROM 防打码排查指引。
  - Bark 端自动突出标题、写入 `copy` / `autoCopy` 并可选自动提升为 `timeSensitive`；安卓接收端自动挂载「复制验证码」通知操作按钮。
- **现代液态玻璃 UI（双主题）**
  - 集成官方 [`Kyant0/AndroidLiquidGlass`](https://github.com/Kyant0/AndroidLiquidGlass) 底部可拖拽折射液态玻璃 Dock 栏 + 浅色极简瓷白 / 深色曜石暗夜双主题。
  - 应用筛选弹窗展示真实应用图标并带内存缓存；支持隐藏后台保活常驻通知图标。
- **可靠送达、场景控制与自动更新**
  - 支持 **「仅息屏时流转」** 开关（亮屏用手机时不推送，息屏后自动转发）。
  - 对接 GitHub Releases 自动检测更新，支持应用内带进度条下载 APK 并一键调起系统安装器。
  - 有界异步队列 + 多通道并发投递 + 指数退避重试 + `PARTIAL_WAKE_LOCK` 息屏投递保护 + 滑动窗口去重 + 关键词黑名单。
  - 全局禁用系统云备份（`android:allowBackup="false"`），支持本地导出/导入 JSON 配置迁移。

---

## 快速下载与使用

前往本仓库的 [**Releases**](https://github.com/Felix-Jung/NotifyBridge/releases) 页面下载最新 Release APK 直接安装（R8 压缩优化）。

### 1. Android → iPhone（Bark）
1. 在 iPhone 安装 [Bark](https://apps.apple.com/app/bark-customed-notifications/id1403753865) 并复制 **Device Key**。
2. 在安卓端打开「通知流转」→ 授予 **通知使用权** →「**通道**」→「**新增 Bark**」，填入 Device Key（支持官方 `https://api.day.app` 或自建 `bark-server`）。
3. 如有多台安卓手机共用一个 Bark，在「**设置 → 本机标识**」填好设备别名即可按 `[设备名]` 标题与设备名分组区分。

### 2. Android → Android（收发一体，扫码一步直连）
1. **收通知的安卓机**：打开「**设置 → 本机接收（收发一体）**」开关，屏幕上会直接出现**配对二维码**（点击可放大），并允许通知权限与忽略电池优化。
2. **发通知的安卓机**：进入「**通道**」→ 点「**扫码配对安卓**」→ 对准接收机二维码扫一下（或从相册选对方发来的二维码截图），App 会**自动识别设备名、建立加密通道并立刻发送验证通知**，接收机通知栏马上弹窗。
3. *说明*：默认使用免费公共中继 `ntfy.sh`（全程本地 AES-256-GCM 加密，中继无法解密内容）。如国内直连遇波动，可换填自建/镜像地址，或在「新增 Webhook」里一键套用 **飞书 / 钉钉 / 企业微信机器人**（走手机厂商系统推送，后台划掉也不掉线）。

---

## 架构总览

```text
Android 系统通知栏
      │
      ▼
NotifyListenerService          (忽略本应用通知、分组摘要、空白通知)
      │  NotificationEvent (含自动提取的 OTP 与本机设备名)
      ▼
PushDispatcher                 (有界队列 + 并发分发 + 指数退避重试 + WakeLock 保护)
      │
      ├── NotificationFilter   (总开关 / 常驻忽略 / 过期丢弃 / 包名筛选 / 关键词黑名单 / 去重)
      │
      ├── PushChannelRegistry  (插件化通道注册表)
      │     ├── BarkPushChannel          ──▶ Bark 官方 / 自建 (明文或 AES-CBC/GCM 端到端加密)
      │     ├── AndroidRelayPushChannel  ──▶ 云中继 (AES-256-GCM 端到端加密信封)
      │     └── WebhookPushChannel       ──▶ 飞书 / 钉钉 / 企微 / ntfy / 通用 HTTP Webhook
      │
      ▼
RelayReceiverManager (接收端)  ──▶ WebSocket 长连接监听 + 自动重连/去重 ──▶ 本地解密弹出系统原生通知
```

---

## Webhook 模板变量

所有字符串变量会自动执行 JSON 安全转义，避免换行/引号破坏请求体：

| 变量 | 说明 | JSON 类型 |
| :--- | :--- | :--- |
| `{{device}}` | 来源设备名称（在「设置 → 本机标识」配置） | 字符串 |
| `{{app}}` | 来源应用显示名称（如 `微信`） | 字符串 |
| `{{package}}` | 来源应用包名（如 `com.tencent.mm`） | 字符串 |
| `{{title}}` | 通知标题 | 字符串 |
| `{{body}}` | 通知正文 | 字符串 |
| `{{code}}` | 自动提取的验证码，未命中时为空字符串 | 字符串 |
| `{{timestamp}}` | 通知时间戳（毫秒） | 数值（无需加引号） |
| `{{timestampIso}}` | ISO-8601 格式时间字符串 | 字符串 |
| `{{eventId}}` | 唯一事件 UUID | 字符串 |

---

## 从源码构建

- **环境要求**：JDK 17（Temurin）、Android SDK（`compileSdk 36` / `targetSdk 35` / `minSdk 26`）、Gradle `9.3.0`（AGP `9.0.0` / Kotlin `2.3.10`）。
- **本地运行测试与打包**：
  ```bash
  gradle :app:testDebugUnitTest :app:assembleRelease
  ```
  输出路径：`app/build/outputs/apk/release/app-release.apk`。
- **GitHub Actions 自动构建与发版**：
  - **日常 CI（[`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml)）**：每次推送到 `main`、提 PR 或手动触发时，自动执行单元测试、`lintVitalRelease`、构建 Release + Debug APK、生成 SHA-256 校验值并在 Actions Summary 展示，产物保留 14 天。
  - **Tag 自动发版（[`.github/workflows/release.yml`](.github/workflows/release.yml)）**：推送 `v*` 标签（例如 `git tag v1.2.0 && git push origin v1.2.0`）或在 Actions 页手动输入版本号运行，自动测试打包并创建 GitHub Release，附带 `NotifyBridge-<tag>-release.apk` 与 `.sha256` 校验文件。
  - **可选正式签名**：默认使用 debug keystore（开箱即用）；如需在 CI 中使用正式签名证书，只需在仓库 **Settings → Secrets and variables → Actions** 中配置以下 4 个 Secret，工作流会自动启用正式签名：
    - `RELEASE_KEYSTORE_BASE64`（`base64 -i your.jks | tr -d '\n'`）
    - `RELEASE_KEYSTORE_PASSWORD`
    - `RELEASE_KEY_ALIAS`
    - `RELEASE_KEY_PASSWORD`

---

## 国产 ROM 保活建议

为保证息屏后仍能实时转发或接收通知，请在应用内按引导完成：
1. 开启 **通知使用权** 与 **通知展示权限（Android 13+）**；
2. 将电池优化设为 **无限制 / 不优化**；
3. 按系统开启自启动与后台锁定（小米/HyperOS 省电无限制 + 多任务加锁；华为/荣耀手动管理三项全开；OPPO/一加允许完全后台行为；vivo 允许高耗电后台运行）。

如不想在状态栏看到「通知流转正在运行」，可在「**设置 → 保活与系统适配**」开启 **隐藏常驻通知**（切至最低优先级静默渠道，并支持一键跳转关闭该系统渠道而不影响后台运行）。

---

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
