# 输入回归的差异对照

用户具体反馈：选中视频后单击却作用于选项卡并刷新；视频中双击返回异常，怀疑全局双击出错。本轮只定位这两条公共输入回归，生产src/patches/scripts/config保持已恢复的878abb5实现；没有设备命令、安装或播放。

测试 `TempleFocusContinuityTest` 用同一窗口中的视频按钮和选项卡按钮表示两个确认目标。先记住视频焦点，然后调用桌面Android9框架实际 `ViewRootImpl.ensureTouchModeLocally(true)`，为选项卡建立临时touch-mode焦点，再送同样的右镜腿MotionEvent。框架私有方法仅在测试中使用，生产不增加私有API访问。确认统计视频/选项卡点击数；双击统计BACK以及额外点击。触摸设备和Binder注入使用Robolectric替身，窗口树不是完整BBLL RecyclerView，所以这证明所构造条件下的代码因果，不等于补采到了失败当时的物理轨迹。

| 被测辅助代码 | 单击确认视频 | 双击BACK |
|---|---|---|
| 已恢复旧版，与878abb5相同 | 通过：视频1，选项卡0 | 通过：BACK1，点击0 |
| 封存60cad9d原样 | 失败：选项卡被点击1次 | 失败：BACK0 |
| 60cad9d仅恢复touch-mode下记忆焦点优先的表达式 | 通过 | 仍失败：BACK0 |
| 上一对照再去掉恢复前的oldOwnerInvalid取消（仅诊断） | 通过 | 通过 |

1. **确认误落到选项卡**：故障版 `NavigationFocus.prepare()` 删除 `touchMode && usable(saved)` 的优先分支，把临时touch焦点视为有效导航位置。单独恢复这一表达式即可让模型中的确认回到视频。
2. **双击丢失**：故障版 `WindowInput.motion()` 在第二次DOWN恢复焦点之前，检查 `menuTarget.matches(host)`；其要求当前findFocus仍等于先前目标。touch mode使焦点暂时转移时，检查触发 `cancel()`，清除TapState.pending和firstUp；第二次点击从头计数，因而没有BACK。仅修焦点优先级不足以修这一问题。

第二项的诊断操作是为了隔离原因，未作为新的生产补丁；也没有把故障支线部分合回。当前旧版原本具备正确优先级，且没有该提前取消分支。本轮只把两个用例加到日常回归，保留原输入实现。

本地证据在维护工作树 `_local/input-root-cause-20261009/`：stable.log、rejected.log、priority-only.log、priority-and-timing.log及各变体源码。变体从Git60cad9d导出，所有修改有明确的一处匹配断言。封存包仍禁止安装。

重跑旧版用例：`gradle -p tests/focus focusCheck --offline --no-daemon -PfocusTest=com.xx.blbl.focus.tests.TempleFocusContinuityTest`。对照其他源码可传 `-PhelperSources=.../src/main/java -PhelperStubs=.../src/compile-stubs -PtestVariant=名称`，分离编译产物。默认focusCheck运行原15项加本次2项。
