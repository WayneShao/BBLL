# 启动沿用上次模式与适配复核

用户要求重新读取最新 `porting-rayneo-android-apps`，复核现有适配，移除启动模式选择，仅保留设置入口；随后明确要求完成后安装到设备。基线为维护提交5035036及同包APK `b5e2d324dceaa6ba50179f8dad5c7fdeb6815ef6e677b5ec1e27aa15b489d44d`。

## 行为变更

- 删除 `RayNeoRuntime.State.modeOffered`、`offerMode()`及窗口focus/global-layout的自动调用，不增加新的启动回调。
- 各WindowInput原本已在构造、获得窗口焦点和右触控板DOWN时读取 `rayneo_adaptation/television`；沿用这一持久化路径。已保存false/true继续表示鼠标/光标导航。
- 未保存选择时默认光标导航，符合新版skill；读取缺省值不写回偏好。设置里明确选择后才保存新值，取消不变。既有发键异常降级逻辑保持原样。
- 设置 → 关于应用 → 右触控板：鼠标 / 光标导航继续由原Settings Fragment安装入口添加按钮，按钮调用原选择器及独立双目窗口包装。首次协议不是模式选择器，未删除或自动同意。
- 正常生产源仅改RayNeoRuntime和RayNeoSettings。没有修改NavigationFocus、WindowInput、DirectKeys、手势、显示容器、播放器、弹幕或封存的RenderNode实现。

## 本次验证

重新读取skill及minimal-adaptation、input、display、maintenance、device-defects。新设备缺陷记录只加强保留现有路径的理由，不据此全局禁用硬件加速或重开RenderNode试验。

1. 新增4项桌面行为用例：基线在自动弹框和缺省模式上失败，修改后通过。保存鼠标/导航、返回前台、Activity重建、首次安装、显式设置选择和取消均有断言。
2. 既有11项焦点恢复用例继续通过，共15项Robolectric/Android9辅助控件测试。8项Python APK保护检查通过。
3. 可选设备测试源码已更新：不再等待或取消已移除的启动模式框；回归操作需要的选择器显式从设置或测试入口打开。测试APK仅编译，没有安装或运行。
4. 正常APK签名、对齐、包身份、ZIP变化和DEX检查见build-report-current.json。本次不用截图、自动播放或instrumentation来声称真机验收。

## 公共窗口与输入审查

| 路径 | 现有接入 | 本次证据/边界 |
|---|---|---|
| MainActivity、其Fragment内容 | 原MirrorLayout、RayneoMirrorHelper和Window.Callback | 保留现有单业务树；本次只删除启动show调用 |
| 首次协议、设置列表等AppCompat Dialog | `androidx.appcompat.app.B.show()`统一安装内容包装 | 入口保持，既有合成/桌面测试不等于全部物理页面通过 |
| 设置模式选择/发键降级提示 | RayNeoSettings的系统AlertDialog显式installDialog | 本次选择/取消/模式读取桌面检查通过；实际设置按钮Smali保留 |
| 播放器Popup菜单 | MyPlayerControlView的一个PopupWindow构造替换为StereoPopupWindow | 原业务adapter和关闭回调保留，本次未播放 |
| InAppToast | 固定输入中的辅助类把内容添加到Activity首个业务根 | Activity Context条件、线程延迟及调用旁路未逐一实机验收 |
| AppCenter更新提示 | Distribute创建平台AlertDialog，不经过AppCompat B.show | 既有条件可达旁路，未接入；MainActivity启用Distribute、设置检查更新可达 |
| 系统输入法、系统权限/设置、外部App | 不归BBLL内容树 | 不属于应用内窗口包装覆盖 |

当前实现不能描述为“全窗口和完整导航闭环均无问题”。静态复核登记以下基线既有问题，本次模式行为变更没有修复或扩大它们：

- `WindowInput.motion` 在没有导航target时提前消费DOWN，空列表/加载页可能连双击返回都无法识别。需要单独区分“没有确认目标”和“仍可返回”。
- `PendingKey`保护布局等待期间的目标归属；320ms单击判定阶段尚未绑定目标。同窗口子内容在该阶段被替换时，旧tap可能确认新焦点。
- `NavigationFocus`是输入前恢复，尚无操作后移动/边界/布局等待/失焦分类闭环。稳定ID仅检查原索引，不搜索排序后的条目；非稳定ID数据变更、RecyclerView/Leanback逻辑条目恢复仍有限制。

这些发现说明历史15/11项局部检查不能替代全部行为验收。此次交付限定为移除启动模式框、保留保存模式与设置入口；不因审查而未经验证重写输入或媒体路径。

## 回滚与证据

交付APK：`BBLL-RayNeo-com.wayneshao.bbll-1.5.2-remembered-mode.apk`，SHA-256 `ffe7eda310f04e3fff13bf543957382d5802d7d9c2b44fb15bb66c6a28217fc6`。包名 `com.wayneshao.bbll`，1.5.2 / 126，min21/target35，arm64-v8a、armeabi-v7a、x86、x86_64；证书SHA-256 `5410ee0cef35c2c2e7c25afe722f93efdebaa1f9ec579dcb936a721b83a285ea`。非debuggable正常构建，不含测试/诊断类。

与上次b5e2 APK比较，仅classes3.dex变化，其他DEX、Manifest、资源、assets、原生库及压缩方式保持一致。生成的Smali中无offerMode/modeOffered，实际调用RayNeoSettings.show的唯一入口是设置按钮listener；嵌套类的EnclosingMethod注解不算运行时调用。

2026-09-17 01:09 +08:00先核对同一ARGF20设备序列号及已安装b5e2哈希，再执行一次覆盖安装成功，读取设备APK哈希确认为ffe7。没有清数据、启动、播放、截图或设备测试。收据 `_local/startup-mode-20260917/installation.json`；实际佩戴、设置操作和新APK业务流程仍待用户体验。

修改前源码和APK归档：项目根 `_local/startup-mode-20260917/baseline-5035036.zip`，附逐文件SHA-256与归档校验值，不含签名密钥。`before-startup-change.zip`是目录筛选失败留下的不完整尝试，不作为回滚包。

可覆盖回滚到 `BBLL-RayNeo-com.wayneshao.bbll-1.5.2-input-recovery.apk`，SHA-256为上述b5e2。RenderNode的994a故障包继续封存，禁止作为此任务回退。
