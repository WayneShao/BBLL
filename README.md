# BBLL for TV & RayNeo X3 Pro

BBLL 第三方电视客户端的源码维护版。`main` 直接编译应用代码和 Android 资源，不需要旧 APK、smali 或重打包工具。普通版和眼镜版共用取流、选轨、播放与账号逻辑，只在窗口显示和输入处理上区分设备。

## 下载

- **Android 电视**：[BBLL-tv-release.apk](https://github.com/WayneShao/BBLL-RayNeo/releases/download/v1.5.6/BBLL-tv-release.apk)（`com.xx.blbl`）。单屏显示，跟随电视窗口尺寸和系统密度。
- **RayNeo X3 Pro**：[BBLL-rayneo-release.apk](https://github.com/WayneShao/BBLL-RayNeo/releases/download/v1.5.6/BBLL-rayneo-release.apk)（`com.wayneshao.bbll`）。单播放器解码，视频、弹幕和控件在左右眼同时显示。

[v1.5.6 实测与文件校验值](docs/releases/v1.5.6.md) · [v1.5.5](docs/releases/v1.5.5.md) · [v1.5.4](docs/releases/v1.5.4.md) · [v1.5.3](docs/releases/v1.5.3.md) · [v1.5.2](docs/releases/v1.5.2.md) · [所有 Release](https://github.com/WayneShao/BBLL-RayNeo/releases)

本次 `v1.5.3` 的播放改进与长播诊断操作见[功能验收清单与长播诊断操作](docs/playback-ports.md)。

覆盖安装需包名和签名均相同。安装器若提示签名不兼容，不要为了更新而卸载并丢失本机数据。

## 偶发闪退：取回崩溃日志

含此功能的版本会在 Java/Kotlin 未捕获异常到达应用的默认异常处理器时，将堆栈同步保存到本机。无需打开播放日志，也不用再次触发闪退。先不要卸载或清除应用数据。

- 普通电视：`/sdcard/Android/data/com.xx.blbl/files/crash-reports/`
- RayNeo X3 Pro：`/sdcard/Android/data/com.wayneshao.bbll/files/crash-reports/`

按闪退时间找 `crash-*.log`。每份上限为 64 KiB，每个目录保留最近 4 份。用 `adb -s <设备序列号> pull <上述目录> ./bbll-crash-reports` 可从允许读取该目录的设备复制日志，无需启动应用。外部目录不可写时，日志会尝试保存到应用私有的 `files/crash-reports/`，普通发行版的 ADB 一般不能读取该私有目录。

日志记录异常类型和调用栈，不记录异常消息、按键、页面切换或账号信息。写入后交回原有异常处理器，不尝试继续运行或自动重启。此功能不回溯旧版本，也不能捕获原生信号、ANR 或系统直接杀进程。

## 从源码构建

使用 JDK 17、Gradle 8.14.3、Python 3 和 Android SDK Platform 35 / Build Tools 35。设置 `JAVA_HOME`、`ANDROID_HOME`，并确认 `gradle` 和 `python` 在 PATH 中。首次构建需要联网下载声明的依赖。

```sh
gradle :app:assembleTvRelease :app:assembleRayneoRelease
gradle :app:testTvDebugUnitTest :app:testRayneoDebugUnitTest
gradle :tv-models:verifyModels :tv-playback:verifyPlayback :tv-api:check :tv-proto:check :tv-media3:testDebugUnitTest
```

未签名的发行 APK 位于 `app/build/outputs/apk/{tv,rayneo}/release/`。仓库不提供发行签名私钥。

## 源码入口

- `src/tvcore/{java,kotlin,res}`：共享应用、页面和资源；`com/xx/blbl/player/PlaybackController.java` 是播放控制器，`com/xx/blbl/ui/fragment/VideoPlayerFragment.java` 负责组装播放器。
- `tv-api`、`tv-models`、`tv-proto`、`tv-playback`、`tv-media3`：接口、模型、弹幕协议、选流和 Media3 播放支持。
- `src/tv/java`、`src/rayneo/java`：两种 `Presentation` 实现；X3 Pro 的双目渲染和输入适配位于 `src/main/java/com/xx/blbl/rayneo`。

## GitHub Actions

- **CI（`.github/workflows/ci.yml`）**：在 `main` 推送、PR 及手动触发时运行全部子模块校验、TV/RayNeo 双变体单元测试、Release 构建（含 `lintVital` 与 R8 裁剪）、Python 边界测试及 `tools/verify_release_apks.py` 产物审计，并上传未签名 Release APK 与 `SHA256SUMS.txt`。
- **Release（`.github/workflows/release.yml`）**：在推送 `v*` 标签或手动触发时运行同款全量校验。若仓库已配置签名 Secrets（`RELEASE_KEYSTORE_BASE64`、`RELEASE_KEYSTORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`），则使用 Android SDK 35.0.1 执行 16 KB `zipalign` 与 `apksigner` 签名、二次校验产物，并在标签构建时创建 **Draft Release**（绝不覆盖已有 Release）；未配置 Secrets 时仅上传未签名产物。

旧补丁路线保留在原有 `rayneo/*` 分支，不参与 `main` 的构建。
