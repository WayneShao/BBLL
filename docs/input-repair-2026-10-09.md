# 输入修复包

用户明确要求继续修代码、打包和安装。本版从已恢复的维护树重新整理输入实现，修复已在差异对照中复现的错误；没有合回故障版的SDK弹窗、消息系统或显示层修改。

- touch mode优先恢复仍有效的记忆焦点，避免把临时选项卡焦点当作确认目标。正常模式仍保留真实当前焦点。
- 分开“内容仍存在”与“当前焦点吻合”的校验：先检查detach/adapter/条目绑定，再恢复焦点，最后比较焦点。第二次DOWN不再因临时touch焦点而清掉第一击。
- 单击延迟期间出现临时touch焦点时，先恢复原目标再确认；真正替换内容、adapter或重绑条目仍取消旧确认。
- 开始新手势时清理旧目标后，明确接受新DOWN及其UP，修复滑动到新项目后第一次单击无效的问题。
- 保留输入层的双指MENU、双指滚动、空内容BACK、布局后选中行恢复和有界方向结果检查。BACK不重发CENTER，方向恢复不重放已消费的方向键。

生产修改限于WindowInput、NavigationFocus、DirectKeys、TwoFingerMenu、ViewIdentity，以及RecyclerView公共bindViewHolder的一个带原文哈希守卫的入口。RayNeoRuntime、RayNeoSettings、StereoLayout、StereoPopupWindow、播放器、媒体renderer和原资源保持旧版；启动仍记忆模式，仅设置有切换入口。

本地36项Android控件回归和8项Python保护检查通过。新增用例通过实际框架touch-mode转换及合成镜腿序列覆盖：确认视频而非临时选项卡、两击之间的touch-mode变化、单击等待期间的临时焦点，以及滑动之后第一次单击。其他回归继续检查实际内容替换和过期确认取消。Binder仍由桌面替身分发，物理操作证据单独记录。

交付：`BBLL-RayNeo-com.wayneshao.bbll-1.5.2-input-repair-20261009.apk`；SHA-256 `aa132e5c327b7058ea18e52826abb378254b8ed19f14e4d56d656d36be5cce31`。包名com.wayneshao.bbll，1.5.2/126，显示名BBLL，min21/target35，四种原ABI，原维护签名不变。对齐/签名通过；相对ffe7只改变classes.dex/classes3.dex，1045项其他payload保留。主DEX方法引用64016；无测试或封存renderer类。

2026-10-09 17:45:01 +08:00在重新核实的同一RayNeo上完成一次保留数据覆盖安装，设备哈希匹配、boot ID未变，没有自动启动或播放。安装后短时开启BBLLRayNeoInput日志供用户物理操作核对，结束恢复原日志属性。原始日志、安装收据和本地构建均放在工作树 `_local/input-repair-20261009/`，不提交用户日志。

回滚仍使用已验证的ffe7模式记忆APK；39c75c输入故障包和994a RenderNode故障包分别保持封存。本版物理验收结果在收到实际反馈后追加，安装成功不作物理验收结论。

## 本版物理确认

安装后，用户用右镜腿完成“滑动选中另一条视频→单击打开→双击返回”，明确反馈“两项都正常”。短时日志记录到cyttsp5_mt输入、四向DPAD、CENTER和BACK注入，以及多个click_view/playerView之间的焦点变化，过滤日志中无FATAL EXCEPTION。该证据仅对应本轮实际操作，不扩展成全部设置弹窗、双指MENU、鼠标或媒体路径都已验收。

采集已结束，BBLLRayNeoInput日志属性恢复为原空值并读回确认；测试结束关闭目标App，pidof未返回进程。设备工作停止。仓库提交包含本次修复、针对性回归和构建摘要，原始用户日志留本地。
