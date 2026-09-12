# 启动与设置弹窗的导航恢复

用户报告间歇性丢失选中项：启动模式选择框有时不响应，设置选项列表上下与确认失效。用户要求触摸后发现选择丢失就恢复，正常选择保持原位置。修复以已恢复的954a同包APK为基线，完全保留原显示、TextureView播放器和弹幕；RenderNode支线封存，不是本次代码来源。

## 定位与修改

Android `AbsListView.onTouchModeChanged(true)` 会清除选中项，但ListView本身仍可保持View焦点。旧WindowInput只记住View，未记住行位置；退出touch mode后直接发DPAD，第一次方向键只恢复选择，第一次CENTER也可能没有点击目标。电脑上的真实Android控件回归复现了这两个失败。

- `NavigationFocus` 按窗口保存有效View及ListView的adapter、行位置和稳定ID。有效选中项优先保持；失效时找本窗口上次有效行、checked行或可操作的可见区域行，排除隐藏、禁用、移除的目标。
- 右触控板DOWN以及发导航键前进行恢复。ListView仍需布局时，原键等待pre-draw，最多四个、400ms超时。没有额外刷新循环；鼠标与外接设备不进入该恢复路径。
- 排队的键绑定原View、adapter和原行内容，窗口失焦、内容替换或adapter更换后取消。焦点回调若同步取消/更换内容，则停止当前手势或键，不把旧确认发给后来出现的按钮。
- 保留原DirectKeys、单击/双击、未移动直接保持模式进入、业务listener和返回语义。没有新建模式选择功能或改业务资源。

## 验证层级

1. 基线恢复：27个维护文件从 `_local/oes-20260912/before-oes.zip` 恢复到独立工作树。未修改输入逻辑时重建SHA-256精确等于954a版本，证实未混入RenderNode。
2. 本地控件：11项Robolectric真实Android9控件检查通过，包含真实framework touch mode、丢失选择后的首次方向/确认、正常连续导航、禁用行、adapter变化、窗口失焦、目标替换、焦点回调取消及恢复过程中内容替换。只替代了Binder发键和模拟触控设备；不代表设备权限或物理镜腿验收。
3. APK保护：8项Python包身份、受保护补丁、ZIP/资源和重复DEX类检查通过。没有声称原App的Gradle/JVM全工程测试。
4. 设备基线尝试：一次无播放的recovery模式测试在“弹窗取得窗口焦点”前置条件失败；尚未执行导航断言。应用已停止，随后窗口查询12秒超时；不能据此认定窗口归属问题已定位或系统重启。原始记录留在工作树 `_local/dialog-recovery-baseline/`。
5. 修复包的物理手势、实际系统窗口切换、全部设置列表仍需用户体验确认。当前没有新的播放测试。

桌面原始失败/成功输出位于工作树 `_local/focus-*.txt`。三项核心用例先失败后通过；待发CENTER迁移、焦点取消后重建tap等边界也先复现失败再修正。工具：Gradle8.14.1、JDK24、Robolectric4.12.2、ASM9.8；只用于维护辅助代码测试。

## 安装与回滚

修复APK：`BBLL-RayNeo-com.wayneshao.bbll-1.5.2-input-recovery.apk`，SHA-256 `b5e2d324dceaa6ba50179f8dad5c7fdeb6815ef6e677b5ec1e27aa15b489d44d`。构建完成后，2026-09-13 01:27 +08:00对已核对的同一RayNeo设备进行一次兼容覆盖安装；设备APK哈希相同。没有启动应用或进行安装后测试。收据保存在项目根目录 `_local/last-input-install.json`，本次具体物理操作仍待用户确认。

与954a基线逐ZIP条目比较，仅 `classes3.dex` 变化；classes.dex、classes2.dex、Manifest、resources.arsc、assets和原生库的内容与压缩方式一致。维护源码与改渲染前归档比对，既有辅助源仅WindowInput.java变化，另新增NavigationFocus.java。DEX检查确认没有HardwareMirror、StereoDraw、诊断探针或Robolectric测试代码。

保留包名 `com.wayneshao.bbll`、1.5.2 / 126和既有签名，可覆盖安装保留数据。原版回滚文件 `BBLL-RayNeo-com.wayneshao.bbll-1.5.2.apk`，SHA-256 `954a355f31d0a9f4350845d860ab9670be29925902a3257b3c59956142e863bc`。构建报告记录修复APK最终哈希及相对原版的条目变化；正常交付不包含instrumentation或Robolectric代码。

更新原APK时仍要重新校验原补丁入口。若控件从ListView换成RecyclerView/Compose，不能套用ListView行选择模型；须核对实际焦点语义。
