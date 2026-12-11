<div align="center">

<img src="src/tvcore/res/mipmap-nodpi/ic_launcher_tv.png" width="240" alt="BBLL" />

# BBLL

面向 Android TV 与 RayNeo X3 Pro 的第三方哔哩哔哩客户端

基于纯源码构建与持续维护，兼顾电视大屏遥控操作与 AR 眼镜双目显示。

![Android](https://img.shields.io/badge/Android-5.0%2B-3DDC84?logo=android&logoColor=white)
![Platform](https://img.shields.io/badge/Platform-Android%20TV%20%7C%20RayNeo%20X3%20Pro-00BFEF)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Latest Release](https://img.shields.io/github/v/release/WayneShao/BBLL?label=Release)](https://github.com/WayneShao/BBLL/releases/latest)

[下载安装](#下载安装) · [功能特色](#功能特色) · [从源码构建](#从源码构建) · [崩溃日志](#偶发闪退取回崩溃日志) · [反馈问题](https://github.com/WayneShao/BBLL/issues)

</div>

> [!IMPORTANT]
> 本项目仅供个人学习、技术研究及**中国大陆以外（海外）地区**使用。
>
> **不可以在中国大陆地区内的智能电视上使用，如有相关使用需求请使用官方客户端 [云视听小电视](https://app.bilibili.com/)。**
>
> ~~**禁止**~~**在中国大陆境内传播、宣传、分发本项目及构建产物。**

本项目源于上游项目 [xiaye13579/BBLL](https://github.com/xiaye13579/BBLL)。在上游仓库删库停更后，本项目基于其最后一个公开 Release，通过 REA 逆向重建得出可独立编译的源码，并进行了系统性的**可读性工程**（去混淆重构、模块解耦、补齐单元测试与自动化构建审计）；后续全部维护、问题修复与功能演进均直接基于可读性工程之后的纯源码推进。

`main` 分支直接编译应用源码与 Android 资源，不依赖原 APK、smali 或重打包工具。本项目属于社区重建与持续维护工程，并非原作者原始源码的逐字还原，也不是哔哩哔哩官方客户端。普通电视版与 RayNeo X3 Pro 眼镜版共用取流、选轨、播放与账号逻辑，仅在包名、窗口渲染和输入交互上区分设备。

## 下载安装

请从 [GitHub Releases](https://github.com/WayneShao/BBLL/releases) 下载正式签名 APK 与 `SHA256SUMS.txt` 校验文件，或按后文自行从源码构建。请在符合上述使用范围的环境中安装与研究。

- **Android TV（普通电视版）**：[BBLL-tv-release.apk](https://github.com/WayneShao/BBLL/releases/latest/download/BBLL-tv-release.apk)（包名 `com.xx.blbl`）。单屏显示，跟随电视窗口尺寸和系统密度。
- **RayNeo X3 Pro（眼镜版）**：[BBLL-rayneo-release.apk](https://github.com/WayneShao/BBLL/releases/latest/download/BBLL-rayneo-release.apk)（包名 `com.wayneshao.bbll`）。单播放器解码，视频、弹幕和控件在左右眼同时显示，并提供眼镜端输入适配。

版本记录与校验值：[v1.5.14](docs/releases/v1.5.14.md) · [v1.5.13](docs/releases/v1.5.13.md) · [v1.5.12](docs/releases/v1.5.12.md) · [v1.5.11](docs/releases/v1.5.11.md) · [v1.5.10](docs/releases/v1.5.10.md) · [v1.5.9](docs/releases/v1.5.9.md) · [v1.5.8](docs/releases/v1.5.8.md) · [v1.5.7](docs/releases/v1.5.7.md) · [v1.5.6](docs/releases/v1.5.6.md) · [v1.5.5](docs/releases/v1.5.5.md) · [v1.5.4](docs/releases/v1.5.4.md) · [v1.5.3](docs/releases/v1.5.3.md) · [v1.5.2](docs/releases/v1.5.2.md) · [所有 Release](https://github.com/WayneShao/BBLL/releases)

播放改进与长播诊断说明另见 [docs/playback-ports.md](docs/playback-ports.md)。

### 安装说明

1. 根据设备类型下载对应变体的 APK，传输到电视、电视盒子或 RayNeo X3 Pro（不要混装 TV 版与眼镜版）。
2. 在设备上允许对应安装来源，打开 APK 完成安装。
3. 启动应用；需要使用动态、收藏、历史、稍后再看等账号功能时，按提示扫码登录。

> 覆盖安装要求包名与签名完全一致。若系统安装器提示签名不兼容，请勿为了升级而直接卸载，以免丢失本机登录态与设置数据。

## 功能特色

| 模块 | 说明 |
| --- | --- |
| 双端适配 | 同一套源码构建普通 Android TV 单屏版与 RayNeo X3 Pro 双目立体版，隔离窗口渲染与输入逻辑。 |
| 浏览与检索 | 首页推荐、热门、分区、动态、番剧/影视索引与时间表、UP 主空间及多类型搜索。 |
| 视频与直播 | Media3（ExoPlayer）播放，支持多 P / 合集选集、番剧、互动视频、直播浏览与画质切换。 |
| 播放增强 | 支持空降助手（SponsorBlock）、高能进度条、CDN 节点切换与容错、WBI 签名、长播稳定性优化。 |
| 弹幕与设置 | AkDanmaku 弹幕渲染，支持画质、编码、音轨（含杜比/无损）、倍速、画面比例、字幕及弹幕偏好。 |
| 账号与运维 | 扫码登录、历史记录、收藏夹、追番、稍后再看、应用内更新检查与隐私安全的本地崩溃日志。 |

可用内容、清晰度与音轨取决于账号权益、服务端返回及设备自身解码与输出能力。

## 兼容性

- 最低系统要求：**Android 5.0（API 21）**，`targetSdk 35`；低版本实际兼容情况仍以目标设备实测为准。
- 目标设备：Android TV、安卓智能电视、电视盒子，以及 RayNeo X3 Pro（专用 `rayneo` 变体）。
- 日常使用不需要 Root。

## 常见问题

**为什么会员内容、高画质或特定音轨无法播放？**

本项目仅使用当前登录账号在平台可获得的正常权限，不提供任何会员、付费或地区限制解锁。高分辨率、HDR、杜比和无损音轨同时依赖设备自身的硬件解码与音频输出能力。

**遇到风控提示或请求失败怎么办？**

此类提示通常来自平台的频率限制或安全校验。请先在官方客户端确认同一账号与内容是否正常，稍后重试或重新登录；反馈问题时请附上报错提示、设备型号与复现步骤。

**为什么覆盖安装提示签名冲突？**

不同构建者签名的 APK 无法互相覆盖安装。本仓库不公开正式发行签名私钥；自行编译的包与 GitHub Releases 发布的签名包默认不互通。

## 偶发闪退：取回崩溃日志

含此功能的版本（`v1.5.14` 及以上）会在 Java/Kotlin 未捕获异常到达应用默认异常处理器时，将堆栈同步保存到本机。无需提前打开播放日志，也不用再次触发闪退；取回前请勿卸载或清除应用数据。

- 普通电视：`/sdcard/Android/data/com.xx.blbl/files/crash-reports/`
- RayNeo X3 Pro：`/sdcard/Android/data/com.wayneshao.bbll/files/crash-reports/`

按闪退时间查找 `crash-*.log`。每份上限为 64 KiB，每个目录保留最近 4 份。可用如下命令直接拉取，无需启动应用：

```sh
adb -s <设备序列号> pull <上述目录> ./bbll-crash-reports
```

外部目录不可写时，日志会尝试保存到应用私有的 `files/crash-reports/`（普通发行版的 ADB 一般无法读取私有目录）。日志仅记录异常类型与调用栈，不记录异常消息、按键、页面切换或账号信息；写入后交回原有异常处理器，不尝试继续运行或自动重启。此功能不回溯旧版本，也不能捕获原生信号、ANR 或系统直接杀进程。

## 技术栈

- **界面与架构**：Java、Kotlin、AndroidX、RecyclerView、ViewPager / ViewPager2、ConstraintLayout、Material、Koin、EventBus、Coroutines。
- **视频与弹幕**：AndroidX Media3（ExoPlayer）、AkDanmaku。
- **网络与协议**：Retrofit、OkHttp、Gson、Protobuf Lite、Brotli。
- **图片与登录**：Glide、ZXing。

## 从源码构建

环境要求：**JDK 17、Gradle 8.14.3、Python 3、Android SDK Platform 35 与 Build Tools 35**。设置 `JAVA_HOME`、`ANDROID_HOME`，并确认 `gradle` 和 `python` 在 `PATH` 中。首次构建需要联网下载依赖。

```sh
gradle :app:assembleTvRelease :app:assembleRayneoRelease
gradle :app:testTvDebugUnitTest :app:testRayneoDebugUnitTest
gradle :tv-models:verifyModels :tv-playback:verifyPlayback :tv-api:check :tv-proto:check :tv-media3:testDebugUnitTest
```

未签名的发行 APK 位于 `app/build/outputs/apk/{tv,rayneo}/release/`。仓库不包含正式发行签名私钥。

### 源码入口

- `src/tvcore/{java,kotlin,res}`：共享应用、页面与资源；`com/xx/blbl/player/PlaybackController.java` 是播放控制器，`com/xx/blbl/ui/fragment/VideoPlayerFragment.java` 负责组装播放器。
- `tv-api`、`tv-models`、`tv-proto`、`tv-playback`、`tv-media3`：接口、数据模型、弹幕协议、选流策略与 Media3 播放支持。
- `src/tv/java`、`src/rayneo/java`（对应 `:tv-presentation` / `:rayneo-presentation`）：两种 `Presentation` 实现；RayNeo X3 Pro 的双目渲染与输入适配位于 `src/main/java/com/xx/blbl/rayneo`。

### GitHub Actions

- **CI（`.github/workflows/ci.yml`）**：在 `main` 推送、PR 及手动触发时运行全部子模块校验、TV/RayNeo 双变体单元测试、Release 构建（含 `lintVital` 与 R8 裁剪）、Python 边界测试及 `tools/verify_release_apks.py` 产物审计，并上传未签名 Release APK 与 `SHA256SUMS.txt`。
- **Release（`.github/workflows/release.yml`）**：在推送 `v*` 标签或手动触发时运行同款全量校验。若仓库已配置签名 Secrets（`RELEASE_KEYSTORE_BASE64`、`RELEASE_KEYSTORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`），则使用 Android SDK 35.0.1 执行 16 KB `zipalign` 与 `apksigner` 签名、二次校验产物，并在标签构建时创建 **Draft Release**（绝不覆盖已有 Release）；未配置 Secrets 时仅上传未签名产物。

旧补丁路线保留在原有 `rayneo/*` 分支，不参与 `main` 的构建。

## 反馈问题

欢迎通过 [Issues](https://github.com/WayneShao/BBLL/issues) 提交缺陷报告或建议。反馈时请尽量提供：

- 应用版本、设备变体（TV / RayNeo）、设备型号与 Android 版本。
- 复现步骤、预期行为与实际表现。
- 错误提示、错误码或 `crash-*.log` 崩溃日志；播放问题可附公开视频链接。
- 上传截图或日志前，请务必隐去账号凭据、Cookie、Token 与登录二维码。

## 致谢

- [xiaye13579/BBLL](https://github.com/xiaye13579/BBLL)：本项目的前身与设计来源，感谢原作者打造了广受喜爱的第三方大屏客户端与交互体验。
- [myBV](https://github.com/mytv-android/myBV)、[BBLLTV](https://github.com/leowang-evo/BBLLTV)、[BiliSail](https://github.com/CKopoer/BiliSail)、[PiliPlus](https://github.com/bggRGjQaUbCoE/PiliPlus) 等社区项目：在播放器优化、接口适配与大屏交互方面提供了宝贵参考与启发。
- AndroidX、Media3（ExoPlayer）、AkDanmaku、Glide、OkHttp、Retrofit、Gson、Protobuf Lite、Koin、EventBus、ZXing 等开源项目：具体依赖版本见 [app/build.gradle](app/build.gradle) 与各子模块构建脚本。

## 许可证、版权与免责声明

1. **开源许可与源码来源**：本项目基于 **[Apache License 2.0](LICENSE)** 协议开源。项目是在上游 [xiaye13579/BBLL](https://github.com/xiaye13579/BBLL) 删库后，基于其最后一个公开 Release 经 REA 逆向重建，并在完成可读性工程后的源码上持续维护的衍生工程。仓库中引入的第三方开源依赖与平台 SDK 继续遵循其各自许可证。
2. **平台版权与合规**：本项目与哔哩哔哩（Bilibili）及 BBLL 原作者无任何官方隶属、合作或授权关系。应用所访问的视频、音频、弹幕、封面、账号及互动数据等一切内容版权均归哔哩哔哩及原作者所有；使用本项目时请遵守哔哩哔哩服务协议及所在地区法律法规，不得用于任何商业用途、侵权行为或规避平台限制。
3. **使用范围与免责**：本项目仅面向个人学习研究及中国大陆以外地区环境提供，禁止在中国大陆境内用于智能电视或进行传播、宣传与分发。本项目按 Apache License 2.0 条款“按原样”提供，不附带任何明示或暗示的担保；因违反上述声明或不当使用本项目所产生的一切风险与法律责任，均由使用者自行承担。如存在版权或合规疑虑，请通过 [Issues](https://github.com/WayneShao/BBLL/issues) 联系处理。
