# BBLL for RayNeo X3 Pro — APK 适配维护工程

这是基于本地 APK 的个人补丁工程，不是 BBLL 官方源码 fork。保留既有业务和媒体显示路径，维护双目窗口、鼠标/光标导航输入与可重复构建。

2026-10-19：独立键盘分支新增仅限键盘窗口的双指操作：长按后松手提交语音；直接上划清空全文和拼音；长按后上划仅取消本次语音。其他窗口原双指 MENU 映射保留，WindowInput/NavigationFocus/播放器未改。68 项桌面控件检查和 13 项 Python 保护检查通过。
已保留数据安装 `BBLL-RayNeo-com.wayneshao.bbll-1.5.2-embedded-input-gestures-20261019.apk`，SHA-256 `ba624c5c875d6c9a32b2dc21347980e75b76cafe3d1307d3dfab1b12f6941200`；设备 APK 哈希匹配，boot ID 未变，安装后未自动启动或播放。物理手势与原生语音未验收，之前真实搜索框唤起仍未取得成功证据；保持试验分支，勿描述为完整适配完成。

2026-10-16 独立试验分支 `rayneo/in-app-keyboard`：新增应用内双目键盘，只替换系统输入法入口，保留原有 T9/简易键盘和搜索建议。
双目窗口、Rime 拼音和本地 sherpa-onnx 语音由[独立输入模块](src/embedded-input/README.md)负责；BBLL 仅接线。
候选包 `BBLL-RayNeo-com.wayneshao.bbll-1.5.2-embedded-input-preview-20261016.apk`，SHA-256
`fafc14c2014ca0489e4a4376b90fdf5580eef87d47954b56686b705eb3aa3d14`，181315047 字节。
46 项桌面 Android 控件检查、13 项 Python 补丁/APK 保护检查，以及构建、签名、对齐校验通过。
相对下述 aa132 已接受包，只替换 Manifest（增加录音权限）、classes.dex 和 classes3.dex，并增加明确列出的词库、模型和 native 库；resources.arsc、原 assets、classes2.dex 和原 native 库保持相同。
用户已关机带走眼镜，要求仅编译留包：本候选未安装，拼音/native 语音、网页登录、双眼实视与物理镜腿仍待实机验收。当前已接受版本和回滚点仍是 aa132，不自动合并本试验分支。

2026-10-09：最新 skill 候选39c75c被用户实机判定导航回归，整批代码曾撤销并回滚ffe7；随后按用户要求完成下述独立输入修复包。失败包禁止安装，原因与证据见 [回归记录](docs/incident-2026-10-09-input-regression.md)。

维护仓库：`WayneShao/BBLL-RayNeo`（private）。当前包名为用户指定的 `com.wayneshao.bbll`，版本1.5.2 / 126，组件类名仍为 `com.xx.blbl`。输入恢复修复以同包954a版本为基线；RenderNode支线已封存，不包含在本分支。

当前已安装输入修复包：`BBLL-RayNeo-com.wayneshao.bbll-1.5.2-input-repair-20261009.apk`，SHA-256 `aa132e5c327b7058ea18e52826abb378254b8ed19f14e4d56d656d36be5cce31`。先恢复touch-mode记忆焦点再校验手势，修复确认误落选项卡和双击连续性；启动仍记忆模式。已保留数据安装并核对哈希；用户已用右镜腿确认选中视频后的单击打开和双击返回正常，其他路径分项记录。见 [输入修复记录](docs/input-repair-2026-10-09.md)。

维护工作在 `rayneo/input-dialog-fix`，验证后合入 `rayneo/x3-pro`。最新行为与审查边界见 [9月17日模式记忆记录](docs/validation-2026-09-17-mode-memory.md)，此前输入修复见 [9月13日记录](docs/validation-2026-09-13-input.md)，既有架构见 [RAYNEO.md](RAYNEO.md)。旧记录属于对应历史APK，验证结论不跨包沿用。

## 构建输入

将本地 `bbll_cursor_v4_signed.apk` 放在工程根目录。固定 SHA-256：

```text
dcbd88426a675fbf6a4d40dfdfc40422c3a90c8a4bb453a696f3496da9910635
```

它与接手时眼镜安装的 APK 完全一致：`com.xx.blbl`，版本 `1.5.2 / 126`，min SDK 21、target SDK 35。原始 APK、其他历史变体及 DEX/证书身份列在 [APK 清单](docs/apk-inventory.json)。文件名中的 final、working 不作为验收依据。

输入 APK 和现有本地 debug keystore 不上传到此仓库。新的输入哈希必须重新分析入口，脚本不会猜测兼容版本，也不会覆盖既有解包目录。

## 本机工具与命令

已使用 apktool 2.10.0、baksmali 2.5.2、Android build-tools 35.0.1 / android-35、JDK 24.0.2、Python 3。Java 辅助代码以 Java 8 字节码编译，再通过 D8 按 min API 21 生成 DEX。没有 Gradle 原始工程。

默认工具路径见 `scripts/build.py`。其他环境可创建被忽略的 `config/local.json`，设置 `java`、`javac`、`apktool`、`baksmali`、`sdk`、`build_tools`、`keystore` 和 `key_alias`。签名口令通过环境变量 `BBLL_STORE_PASS` / `BBLL_KEY_PASS` 传入；默认仅用于已有本地 Android debug key。不要提交此配置或签名材料。

```powershell
# 从固定 APK 验证不修改逻辑的解包、重组、对齐和签名。
python scripts/build.py --noop

# 正常交付构建；输出路径与 SHA-256 在命令结果中显示。
# 本独立键盘分支首次先下载并校验固定词库、模型及依赖。
python scripts/keyboard_assets.py
python scripts/build.py

# 补丁和 APK 保护检查。
python -m unittest discover -s tests -v
javac -d _local/tap-tests src/main/java/com/xx/blbl/rayneo/TapState.java tests/java/com/xx/blbl/rayneo/TapStateTest.java
java -cp _local/tap-tests com.xx.blbl.rayneo.TapStateTest
javac -d _local/tap-tests src/main/java/com/xx/blbl/rayneo/TapState.java src/main/java/com/xx/blbl/rayneo/CursorGesture.java tests/java/com/xx/blbl/rayneo/CursorGestureTest.java
java -cp _local/tap-tests com.xx.blbl.rayneo.CursorGestureTest

# 可选的同签名设备测试 APK；不会自动安装或运行。
python scripts/build_device_tests.py
```

每次构建在 `_local/build/<时间>-<类型>/` 创建独立工作树、日志、APK 和 `report.json`。最终包复制固定输入的ZIP内容，替换声明的DEX，并单独修改包身份关联的二进制Manifest及resources.arsc包名；资源ID、业务资源、assets和原生库保持原内容。构建拒绝未声明的条目或压缩方式变化。输入恢复修复相对同包954a版本只改classes3.dex。

`patches/apply.py` 核对每个目标文件的哈希、方法签名和匹配次数。重复应用核对标记与输出哈希后直接返回；版本不匹配或已经漂移的树明确失败。构建拒绝重复类，编译用 stub 不会进入 APK。`report.json` 记录工具哈希和实际变化。

## 安装、回滚和本地目录

先重新枚举设备，核对包名及签名，再使用明确的设备序列号。兼容更新无需卸载或清数据：

```powershell
adb devices -l
adb -s SERIAL install -r PATH_TO_VERIFIED_APK
adb -s SERIAL shell am start -n com.wayneshao.bbll/com.xx.blbl.ui.MainActivity

# 同包回滚到此次输入修复前的954a版本，保留数据。
adb -s SERIAL install -r BBLL-RayNeo-com.wayneshao.bbll-1.5.2.apk
```

本地回滚归档在 `_local/rollback/20260909T151542/`：原 APK、适配 APK、三个解包树、辅助代码、脚本、逐文件 SHA-256 和归档哈希。签名备份在单独的私有子目录。该归档和完整 APK 均被 Git 忽略。

当前同包回滚APK的SHA-256为 `954a355f31d0a9f4350845d860ab9670be29925902a3257b3c59956142e863bc`。RenderNode故障支线见Git封存标签 `archive/rayneo-rendernode-20260913` 及本机 `_local/archive/rendernode-20260913/evidence.zip`，不再安装该故障包。

新增的桌面Android控件回归只测试维护辅助代码，说明及命令见 [tests/focus](tests/focus/README.md)。不是BBLL原始源码工程的Gradle测试，也不替代物理触控验收。

`apktool_out/` 仍是本地可编辑 apktool 树；`apktool_mod/` 与 `apktool_out_phone_base/` 仅作对比。`decompiled/`、`extracted/` 为只读参考。长期修改应落实到本工程的 Java 辅助代码和受保护补丁，再由固定输入重新构建，避免只修改一个不可追溯的解包副本。

## 诊断工具的限制

`python scripts/build.py --diagnostic-keys` 额外加入普通应用进程的按键探查类。这种包只用于诊断，不作为交付包。`scripts/run_key_probe.py` 校验诊断包报告，通过普通 `am start` 运行，现场记录应用 UID、窗口、按键、焦点和坐标；结束时停止目标应用。它没有调用 `am instrument`，也没有借用 shell 权限来执行被测应用内发键代码。

诊断中的合成 MotionEvent 不能代表本人操作物理镜腿。代码识别、普通进程注入、设备 UI 测试和物理操作是不同证据。设备测试只在当前授权范围内运行，尤其不要用播放器持续运行代替有明确目标的验收。

设备测试组件已按用户要求移除。验证窗口只存在于单独测试 APK，正常交付没有这些测试弹窗。再次运行 `cursor` 测试会调整首次协议状态；运行设备测试前应了解其具体模式与测试前置条件。当前最终回归有未通过和主动中断项，详见验收记录。

术语：鼠标指自由移动圆点，光标指导航选中项。真实镜腿暴露的首个方向键 DOWN 被 touch mode 消费、列表恢复到首项两处问题已修正，用户在 18:13 确认导航基本可用；详见验收记录最前面的更新。当前构建证据见 docs/build-report-current.json。
