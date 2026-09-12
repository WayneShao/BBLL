# 单内容树 GPU 双目输出

**状态：支线封存，设备已恢复954a原版。用户自行试用994a包，点击播放即整机重启；没有助手测试同时运行。收到用户重启完成通知后，仅执行一次原版覆盖安装和哈希核对便结束。以下仅为故障版本的实现档案，不得直接用于myDV。** 最新状态见 [事故记录](rendernode-incident-2026-09-13.md)。

此分支验证完整内容复制，不拆分视频与弹幕。生产播放器仍是原 Media3/ExoPlayer 和 TextureView；没有 OES 接管或第二个解码器。原鼠标、光标导航、按窗口分发和系统方向处理保持原实现。

## SurfaceControl 普通应用探查

在 ARGF20 / MercuryLiteXR Android 12、API 32、2BAU 固件，普通非 debuggable 应用 UID 10084、target SDK 35 下：

- `DecorView.getRootSurfaceControl()` 可取得 `AttachedSurfaceControl`，实际对象为 `ViewRootImpl`。
- `SurfaceControl.mirrorSurface(SurfaceControl)` 和 `ViewRootImpl.getSurfaceControl()` 的反射查找都抛 `NoSuchMethodException`；同期 ART 日志明确为 `blocked, reflection, denied`。
- `ACCESS_SURFACE_FLINGER` 检查为未授予。

这确认了当前 Java 入口被隐藏 API 策略阻止，不能解释为系统没有该方法。测试没有创建镜像，尚未进入 native 合成器权限检查，也未验证层级包含范围、挂载、裁剪、递归规避或恢复。没有调整 target SDK、全局隐藏 API 策略、系统组件或显示配置。其他 native / 系统侧路线没有验收结论。

普通 UID 探查仅在 `--diagnostic-keys` 构建中包含：`PlainSurfaceProbe.java`，由 `am start` 的 `bbll.rayneo.surface_probe=true` 触发。不要用 instrumentation 的权限环境代替该探查。原始证据留在本机 `_local/hardware-mirror-20260912/surface-probe.log` 和 `surface-hidden-api.log`。

## RenderNode 接入

```text
原业务 View 树（实际单眼布局 640×480）
  原 TextureView 视频 + AkDanmaku View + 字幕 + 控制界面
                         │ 一次内容遍历
                  RenderNode / HWUI 合成层
                         │ 同一节点重放
               左 640×480        右 640×480
```

`patches/apply.py` 在固定 `MirrorLayout.dispatchDraw(Canvas)` 入口调用 `HardwareMirror.draw`。新增 `rayneoDrawContent` 只调用一次原父类 `FrameLayout.dispatchDraw`。没有重建业务根、复制播放器、搬移焦点，也没有再次复制旧双眼画面。

`StereoDraw` 在公开 API 29+ 的 `RecordingCanvas` 中记录内容，然后向两个眼区绘制同一 `RenderNode`。`setUseCompositingLayer(true, null)` 请求 HWUI 合成层；这是应用 GPU 渲染路径，不能称为已经验证的 SurfaceFlinger/HWC 硬件镜像，也不保证任意界面都获益。

启用新路径时，旧 `MirrorController.start / ensureBitmap / drawDebugFrame` 直接返回，旧右眼 Bitmap View 隐藏。旧 PixelCopy、TextureView.getBitmap 等复制函数仍保留为回退，但不启动持续复制循环。原鼠标移动及延迟隐藏继续由已有输入与 Handler 处理，布局变化时核对视频可见状态。

已接入的 Dialog、Popup 使用同一个 `StereoDraw`，仍各自拥有真实窗口、输入状态和释放边界。节点在 detach 时丢弃，重新显示重新记录。HWUI 可以只更新子节点而复用父节点；不能以父 `dispatchDraw` 次数判断实际画面是否停滞。

## 覆盖边界与回退

- TextureView 在硬件 Canvas 中属于 HWUI 内容，保留原画面、字幕和弹幕层级。其实际动态视频结果须查对应验证记录。
- 独立 SurfaceView、GLSurfaceView、受保护视频、系统窗口、其他 App 窗口不属于本方案已验证范围。
- 显式软件 Canvas 使用单次绘制到复用 Bitmap 后复制两眼，仅用于软件绘制兼容；不声称能捕获 TextureView 或独立 Surface 的视频内容。
- `rayneo_adaptation/hardware_mirror` 在启动前设置为 false，可测试旧主窗口复制路径。生产界面没有新增渲染开关或诊断弹窗。运行中变更此键不是支持的切换方式，应停止后重新启动。
- 完整回退使用同包同签名的 `BBLL-RayNeo-com.wayneshao.bbll-1.5.2.apk`，SHA-256 `954a355f31d0a9f4350845d860ab9670be29925902a3257b3c59956142e863bc`，覆盖安装保留数据。原 `com.xx.blbl` 的 cursor-v4 是构建输入，不是当前包的数据保留回退包。

## 有界组件验证

`HardwareMirrorTests` 通过真实 MainActivity、原 MirrorLayout、原 MyPlayerView 与真实 AkDanmaku 引擎验证组合内容。测试层的素材和控制由测试提供，不替代 B 站网络播放、真实字幕时间同步或物理镜腿验收。测试偏好在 finally 恢复，不修改协议与登录状态。

`scripts/run_hardware_probe.py` 固定目标设备身份、记录安装 APK 哈希、实际时钟频率和同 PID CPU 差值。每轮两个时点截图，保存原始 gfxinfo 与播放器日志，结束立即 force-stop 并检查 PID 消失。日志、截图和 APK 留在 `_local`，不提交用户数据。

比较时使用相同素材、首帧条件、预热时间、采样时长，并明确探针开关。CPU 是单核百分比，不是整机利用率。短样本不证明长时间温度、功耗或佩戴舒适度；Thermal Status 0 不作为温度趋势。

## 移植到 myDV 前

可以迁移的候选核心是 `StereoDraw` 的单次记录/两眼重放边界。myDV 既有 TextureView + StereoLayout 已经使用硬件加速，不能直接套用 BBLL 去掉 PixelCopy 后的收益。应先确认它的实际根绘制、Compose/HWUI 更新和独立窗口入口，保留原业务与输入，再做自身对照。

更新 BBLL 输入 APK 后，除现有入口，还必须重新定位 `MirrorLayout.dispatchDraw`、其单眼布局、`MirrorController.install/start/ensureBitmap/drawDebugFrame` 和鼠标隐藏/布局链。所有目标哈希、方法签名、匹配次数及未修改的媒体后端需重新校验。
