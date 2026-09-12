# BBLL X3 Pro 维护边界

当前构建从固定 cursor-v4 重建，输出 `com.wayneshao.bbll`，保留鼠标和光标导航两种模式及已有选择。2026-09-13 的复制层更新见 [hardware-mirror.md](docs/hardware-mirror.md) 和 [实际验证](docs/validation-2026-09-13.md)。不能用单一区域的焦点移动证明列表、侧栏、分页、弹窗之间都能正确导航。

## APK 与架构恢复

原始 `BBLL1.5.2.apk` 与输入 `com.xx.blbl` 适配包同为 1.5.2 / 126，但签名不同。网友 `BBLL_x3_mod.apk` 则是 `com.V2.blb5` / 129。用户随后指定维护包名为 `com.wayneshao.bbll` 并完成旧包清理，当前所有覆盖更新及回退都使用此新包身份和同一维护签名。过去的首次提示清数据验证见历史记录，本次复制层测试未清除应用数据。

| 位置 | 当前用途 |
|---|---|
| `classes.dex` | 原业务、MainActivity、Fragment、AppCompat Dialog、播放器控件与分页容器 |
| `classes2.dex` | 在 MirrorLayout 绘制入口接入单次记录；原依赖和 InAppToast 保留 |
| `classes3.dex` | 既有 RayneoMirrorHelper / Bridge，以及本轮独立辅助代码 |
| `src/main/java/com/xx/blbl/rayneo/` | 窗口包装、输入状态、按键队列、模式选择 |
| `patches/apply.py` | 版本绑定的 Smali 入口修正 |
| `tests/diagnostic/` | 仅诊断构建包含的普通进程探查代码 |

实际 MainActivity 保留了 `userAgree` 检查及同意/拒绝分支。没有沿用旧文档中“自动同意”的描述，也没有新加入协议、网络或登录修改。jadx 输出只用于理解调用链。

## 显示与窗口

当前设备实测 ARGF20 / MercuryLiteXR，Android 12/API 32，1280×480，density 160。新增适配入口限定这一模式。它没有建立真正的 640×480 Android display。

主界面沿用一份原业务树和现有 `MirrorLayout`，在其绘制入口用 `StereoDraw` 记录一个 RenderNode 后输出两眼。原 MyPlayerView 继续创建 TextureView；没有接管播放器或引入 OES。新路径停掉 RayneoMirrorHelper 的持续 PixelCopy/位图复制，旧函数仍受保护并保留作重启后选择的对照。一次双眼视频画面不证明所有编码、网络字幕、全屏恢复或长时性能。

独立普通 Dialog 在 `androidx.appcompat.app.B.show()` 接入公开的 DecorView 内容包装。保留真实 DecorView 与 WindowManager 的关系，只搬移其公开子内容；内容只记录一次，再重放到两眼。后续 `Window.setLayout()` 继续保留两眼间距，原有回调和取消语义保留。

播放器设置窗口在确切的 PopupWindow 构造处替换为 `StereoPopupWindow`，保留原 RecyclerView adapter 与 OnDismissListener。`setWidth`、显示和后续 `update` 统一处理物理窗口宽度，内容宽度单独保留。构造期调用重写方法时不依赖尚未初始化的字段。

Activity 根变化由可解除的布局监听核对，不重复包装已有媒体根。对话框 detach 恢复原 callback，重新显示时重新绑定。窗口和手势任务独立清理。

系统输入法、系统设置及其他 App 窗口不属于这些包装入口。自定义 WebView 子窗口、EditText.error 等未接入入口仍需单独验证。

## 光标与电视按键

每个 MainActivity 实例第一次获得可操作焦点时展示 **右触控板操作模式**；首次协议存在时，在原协议处理后展示。也可在设置 → 关于应用 → **右触控板：鼠标 / 光标导航** 重新选择。默认光标，保留既有移动增益与方向。右镜腿设备名按当前发现的 `cyttsp5_mt` 识别，设备 ID 不硬编码；当前原始轴范围实测 638×196，不能套用旧文档的 0–255。

仅右触控板使用选择的模式；蓝牙鼠标、键盘和手柄的设备事件保留原分发。两指落下撤销单击并冻结光标，质心移动形成滚轮；抬起一指后等待全部离开才重新接受单指操作。镜腿媒体键保留延迟判重的回退滑动。

光标单击等待完整的 320 ms 双击窗口后自动执行，不等下一次输入；双击取消单击并执行当前窗口返回。移动、取消、失焦和 detach 撤销待执行动作。短窗口按本窗口尺寸初始化及限制光标位置，触摸映射使用 MotionEvent 副本。Popup 同时接入 touch、generic motion 和镜腿媒体键。

电视试验模式将单击/双击/四向滑动送入当前窗口的 `DirectKeys` 队列。应用自己的后台 HandlerThread 使用 `Instrumentation.sendKeySync()`，主线程不等待注入完成。队列按窗口 generation 取消，detach 后还用独立 lifetime 排除迟到清理回调。发键失败时切回光标再显示恢复提示，提示本身不再依赖失败的发键路径。

当前已验证普通非 debuggable BBLL 进程可以注入方向键，不代表其他 App、其他固件或物理镜腿转发都成立。直接调用 Window.Callback 与真正进入系统输入分发是两条不同路径；历史“所有应用内方式均因权限失败”的笼统结论不再沿用。

列表/左侧 tab 的跨区域导航有独立故障记录。首页使用旧 `androidx.viewpager.widget.ViewPager`，搜索等页面另用 ViewPager2。两者不能混为一谈。对分页键处理的任何修正都要保留子控件优先处理，并用跨区域前后焦点和可见坐标验证；不得仅检查 sendKey 调用是否返回成功。

## 文件访问

本机 DocumentsUI 的目录选择 Intent 没有匹配 Activity；目标包的外部读写 runtime 权限未授予。本轮发现的应用内文件路径主要是缓存和 WebView 数据，另有原 AppCenter 自更新下载流程，没有发现需要新增 SAF/共享目录扫描器的入口。

测试 APK 以目标应用 UID 在其外部应用专属目录写入 PNG，并成功拉回、解码核对内容；这是应用专属目录访问证据，不是共享存储或全部文件权限证据。没有扩大存储权限、引入新文件浏览器或测试自更新覆盖适配包。

## 更新基线时重新定位

输入 APK 改变后至少重新核对：MainActivity 的安装/暂停/恢复/退出方法，AppCompat Dialog 公共 show 边界，Settings Fragment 的内容入口，MyPlayerControlView 的 PopupWindow 构造与后续尺寸更新，ViewPager 的按键分发，MirrorLayout 的单眼布局与 dispatchDraw，以及 RayneoMirrorHelper 的光标/桥接、安装、分配和复制循环入口。不能只修改 `config/input.json` 的哈希使脚本通过。

验证顺序为：固定 APK 身份 → 无逻辑修改重建 → 补丁保护检查 → 构建/对齐/签名/ZIP 差异 → 兼容安装 → 具体设备流程 → 物理操作。实际结果和未验证范围由验收记录提供；未验证的系统行为不写入通用 skill。


## 真实镜腿问题与修正（18:15 更新）

真实滑动为 cyttsp5_mt / source 20482 的 DOWN、MOVE、UP。首次失败不是没有捕获滑动，也不是每次都没有注入权限：17:59 的输入代理只收到合成方向键 UP，DOWN 在进入 View 层级前消失。普通探查曾先调用 requestFocusFromTouch，因此没有复现真实触摸重新进入 touch mode 的条件。本地 API 35 官方 ViewRootImpl 的 checkForLeavingTouchModeAndConsume 解释了该机制；设备 API 32 的判断以修复前后真实日志为依据。

发键前恢复上一键盘焦点并退出 touch mode 后，真实方向键 DOWN/UP 均送达。但第一次修正错误记录了触摸状态中的临时焦点，导致每次从列表首项重新导航。最终仅在非触摸状态保存焦点，确认仍属本窗口且可见；在退出触摸状态前临时允许目标在触摸状态获得焦点，再恢复该标志原值。避免中途先选择搜索，以及列表只在首项、右邻项、下邻项之间跳动。焦点变化可同步触发原业务回调，发键前还复核窗口 generation 和活动状态。

用户在 18:13 确认基本可用。当前保留鼠标与光标导航，启动选择器沿用已有模式；未移动直接轻触按原模式进入，主动选择另一项才切换。旧渲染器自动恢复鼠标显示的入口也受模式约束，光标导航时禁止显示自定义圆点，不改变外接鼠标原生事件。

输入日志默认关闭；仅诊断时用 am start 额外参数 --ez bbll.rayneo.input_debug true 开启，并仅保持当前应用窗口亮屏。正常启动不附带该参数。Log.tag 开关为 log.tag.BBLLRayNeoInput；调试结束清回 WARN。输入、发键和 ViewRoot 处理后的具体控件/坐标分别记录，不能用原 callback 返回时的旧焦点误判最终导航结果。
