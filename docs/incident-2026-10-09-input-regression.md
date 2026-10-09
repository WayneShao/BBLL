# 最新 skill 候选被实机否决

用户报告：“之前版本是没问题的，现在光标操作完全是错的”。候选 `39c75c905fbe21dd5dd937c1be38b136686f66eec67b86f87327e7d76ec11a07`、源码提交60cad9d因此不构成交付成功；此前41项桌面辅助控件测试、9项补丁检查、构建与安装成功仅证明各自层级。

2026-10-09 16:28:04 +08:00已执行一次保留数据覆盖回滚，恢复 `BBLL-RayNeo-com.wayneshao.bbll-1.5.2-remembered-mode.apk`，设备SHA-256核实为 `ffe7eda310f04e3fff13bf543957382d5802d7d9c2b44fb15bb66c6a28217fc6`。安装前后boot ID一致；未卸载、清数据、重启或在回滚后启动应用。

整批60cad9d改动已撤销，包括输入及同时扩展的SDK弹窗/消息层；当前生产源码回到878abb5对应实现。源码、测试与失败构建记录仍在Git标签 `archive/rayneo-skill-20261009-input-regression`。失败APK已从根目录交付位置移入 `_local/archive/skill-20261009-input-regression/KNOWN-BAD-INPUT.apk`，附DO-NOT-INSTALL、源码bundle和安装/回滚收据。它与此前RenderNode导致重启的故障包是两个独立事件。

本地差异审查的两个优先疑点：新OnGlobalLayout/按键完成回调会主动恢复失效焦点；新ViewIdentity/PendingKey在手势过程中严格验证焦点/条目归属，可能把touch mode、列表正常刷新视作手势失效。这些是根据改动提出的候选机制，尚无物理输入轨迹证明因果。回滚前一次限时过滤日志没有有效输入记录，不据此宣称找到根因。

桌面测试替换了真实Binder输入分发，控件树也不是完整BBLL首页/设置RecyclerView图；因此未覆盖眼镜原始事件与框架touch mode/业务焦点逻辑的组合。本轮还把SDK窗口/提示系统补齐并入输入维护，扩大了排查面和等待时间。后续只有在新的明确任务下，才围绕一项可复现问题和一个输入边界继续，不自动重新安装候选或开展播放/设备试验。
