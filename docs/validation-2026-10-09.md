# 最新 skill 适配维护

基线：维护提交 `878abb5`，模式记忆 APK `ffe7eda310f04e3fff13bf543957382d5802d7d9c2b44fb15bb66c6a28217fc6`。继续 APK-only 补丁工程，包名 `com.wayneshao.bbll`，版本 1.5.2/126，显示名和启动器名保持 BBLL。输入仍固定为 config/input.json 的 cursor-v4 APK。没有获取新原版或覆盖已有解包树。

## 实现与接入边界

- 双指轻点发一次当前窗口 MENU：跟踪两根 pointer ID，保留双指滚动；移动后返回原点、剩余单指移动、第三指、超过500ms、CANCEL/FLAG_CANCELED、重复释放和窗口/内容失效均不触发菜单。系统/页面是否处理 MENU 与发键成功分开；没有另造菜单。
- 右镜腿精确匹配 `cyttsp5_mt`。`cyttsp6_mt`、CapSense、普通鼠标保留原分发。系统已经转换的 X 坐标继续原符号，未新增左右反向设置读取。touch 与独立 hover 序列均保留。
- 延迟单击绑定原窗口、焦点、ListView adapter/位置/条目及 View 祖先身份。RecyclerView 的唯一公共 `E.bindViewHolder(e0,int)` 入口标记 itemView 绑定代次，阻止同一 holder 重绑后误确认。该入口使用已有 v0，原方法随后重新赋值；类哈希、方法签名和 itemView 字段固定在补丁中。
- 内容替换取消整段手势，包括待单击、双击、方向和多指候选；消费旧释放事件，新的 DOWN/HOVER_ENTER 才开始新序列。空内容仍能双击返回，恢复不自动确认。
- 原普通进程 Instrumentation 注入保留。方向 DOWN/UP 完成后在主线程观察当前焦点、列表条目、滚动/布局状态，区分变化、布局等待、边界、未移动和失效。窗口恢复/布局变化合并检查；最多400ms等待布局，不重发已消费方向。原控件失效时从当前有效焦点、同 adapter 的稳定 ID/条目身份、存活祖先区域和默认焦点重新定位。
- 启动不弹模式选择，保存选择优先、缺省光标导航、设置入口保留。没有恢复启动选择器或测试弹窗。
- AppCenter 在公共 `Distribute.J(AlertDialog)` 原 show 后安装现有双目包装，覆盖四类更新提示与下载进度。GMS 的公共 `o2/c.e(...)` 在 DialogFragment 显示前安装，实际内容到达后用公开 attach/layout 重试；保留真实 DecorView、原按钮和取消监听。
- 业务公共消息 `m3/b.r(...)` 与 AppCenter 7个 Toast factory 接到 WindowMessages。主线程选择当前有效窗口的现有双眼内容根，支持 application Context、替换、时长、取消和失焦清理。普通手势取消不提前清提示。无有效应用窗口则退回原平台 Toast，该回退属于系统显示边界。
- 消息 overlay 不参与 StereoLayout 的面板尺寸计算和外部点击判断；短面板降低留白并保证单行文字高度。绘制仍用原双次 drawChild，没有新建 Surface、RenderNode、解码器或播放器。

## 原始全部 DEX 创建路径清单

基线覆盖 smali、smali_classes2、smali_classes3；下列数值是该固定输入的静态调用计数，不是运行中窗口数量。

| 原始入口 | 数量 | 本版接入/边界 |
|---|---:|---|
| MainActivity / Fragment | 单一主Activity内容树 | 原 MirrorLayout / RayneoMirrorHelper 保留；WindowInput修复 |
| Dialog.show | 14 | 既有 AppCompat B.show；补 AppCenter J 和 GMS 公共入口 |
| AlertDialog.Builder.create | 7 | AppCenter 4；GMS实际工厂1、不会显示的fallback2 |
| ProgressDialog构造 | 1 | AppCenter J 同时覆盖 |
| PopupWindow构造 | 3 | 播放器1已接StereoPopupWindow；AppCompat ActionMode/ListPopupWindow为库路径，未证实业务触发 |
| ViewManager add/remove | 2 / 3 | AppCompat menu panel/tooltip；未证实当前业务触发，未声称双眼验收 |
| Toast makeText/show | 8 / 8 | AppCenter7接入；旧MirrorController.showToast的1处全DEX未见调用，保留未改 |
| m3/b.r公共消息调用 | 67 | 改共同入口1处，保留业务调用者 |
| showSoftInput | 4 | 搜索1、支持库/Material3，保留原系统IME行为 |
| InsetsController.show | 0 | 没有待接入命中 |

GoogleApiActivity 有 Manifest/SDK 错误恢复调用链，登记为条件可达。Material DatePicker、支持库 tooltip/menu panel/ActionMode 等仍列为未证明业务触发的库路径，不能写成全部实际窗口通过。系统输入法、权限/安装页、设置和其他应用不归本适配层。

## 验证

- 41项 Robolectric/Android9 控件回归通过：包含原15项、延迟确认/复用/内容替换、空内容返回、恢复后导航、稳定条目排序、无额外方向、双指取消矩阵、hover恢复、模式记忆及消息/延迟Dialog生命周期。真实StereoLayout短面板测试检查尺寸、文字可用高度和外部点击；它不证明眼镜光学显示。
- 四组独立Java状态机检查通过：TapState 9情形、CursorGesture 11情形、NavigationGesture 11情形、ModeConfirmGate的静止进入/抖动/明确选择/重新进入检查。
- 9项Python APK/补丁保护检查通过，包括精确方法名、输入错误、原子失败、重复运行、资源和包身份保护。
- 构建校验现在同时约束全部DEX编号、原业务类集合、重复类、DEX引用上限、应用与启动器label；最终包保留非改动payload与压缩方式。完整构建记录和源码/工具哈希见本地report.json，仓库摘要见build-report-current.json。
- 两轮独立代码审查发现并修复跨内容单/双指穿透、hover重新进入、消息提前取消与短面板裁切；审查不等于设备验收。

本地控件的 DirectKeys shadow 只替换 Binder 注入，复用实际 ListView/普通控件。因此实际 worker/Binder 排队、物理镜腿时序、菜单是否被具体页面处理和播放器菜单仍待本版实测。RecyclerView 重绑测试模拟共享绑定入口标记，真实应用调用由固定Smali入口保证；未声称完成全部嵌套网格数据刷新场景。媒体/字幕/弹幕/控制条本版未播放或性能测试，RenderNode故障支线继续封存。未改存储权限或目录流程，也未据此宣称文件访问重新验收。

## 设备与回滚

已只读核实同一 ARGF20 / MercuryLiteXR、Android12/API32，现有TCP5555通道可用。安装前设备APK SHA-256与上述ffe7基线一致。设备探查、安装前启动标识、源码备份和测试日志仅保存在工作树 `_local/latest-skill-20261009/`，不提交原始设备信息或签名材料。

回滚使用同签名 `BBLL-RayNeo-com.wayneshao.bbll-1.5.2-remembered-mode.apk`，执行明确目标serial的 `adb install -r`；不卸载、不清数据。源码回滚点878abb5，before.zip及校验清单同处。不得使用封存的RenderNode故障APK。

换原APK必须重新定位 AppCompat B.show、MainActivity生命周期、ViewPager按键、播放器Popup、设置入口、AppCenter J与五个Toast类、m3/b.r、GMS o2/c.e、RecyclerView E.bindViewHolder/e0.itemView，以及原辅助renderer方法；重新枚举全部DEX和窗口路径，不能只更新哈希。

最终交付 `BBLL-RayNeo-com.wayneshao.bbll-1.5.2-skill-20261009.apk`，SHA-256 `39c75c905fbe21dd5dd937c1be38b136686f66eec67b86f87327e7d76ec11a07`。签名证书SHA-256 `5410ee0cef35c2c2e7c25afe722f93efdebaa1f9ec579dcb936a721b83a285ea`，min21/target35，arm64-v8a、armeabi-v7a、x86、x86_64，非debuggable正常包。与ffe7相比仅classes.dex/classes3.dex变化，1045项其他payload保留；主DEX方法引用64016，未超限。无测试、Probe、RenderNode类。

2026-10-09 16:23:52 +08:00完成一次 `install -r`，设备哈希匹配，安装前后boot ID不变。未清数据、启动应用、播放或运行instrumentation。安装成功不等于真实流程和物理操作通过。收据：工作树 `_local/latest-skill-20261009/installation.json`。
