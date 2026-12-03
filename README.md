# HyperNotifyTweaks

一个只做两件事的 HyperOS 4 SystemUI 小模块：

1. **禁止收纳为历史通知**：通知不再被折叠进「历史通知」。
2. **禁止将通知收纳为通知组**：通知不再被合并成通知组 / 组摘要，每条通知独立显示。

对应 HyperCeiler 的「禁止折叠为历史通知」和 HyperLight 的「禁止收纳为通知组·历史 / 禁止将通知收纳为通知组」。两个功能都是常开，没有设置界面。

> 1.2.0 起移除了「长文本自动展开」，只保留上面两个功能。

## 环境要求

- 小米 HyperOS 4（Android 17）
- 解锁 Bootloader + Root
- Vector / LSPosed，支持 **libxposed API 102**
- 作用域只勾选 **系统界面（com.android.systemui）**

## 安装

1. 从 Releases 下载 APK，安装。
2. 在 Vector / LSPosed 中启用 `HyperNotifyTweaks`。
3. 作用域勾选「系统界面」。
4. 重启系统界面或重启手机。

## 实现说明

模块在 `com.android.systemui` 进程加载时安装以下 Hook：

### 禁止收纳为历史

- 主目标：`com.miui.systemui.notification.MiuiBaseNotifUtil#shouldSuppressFold` → 返回 `true`
- 兼容回退：`FoldCoordinator#access$shouldIgnoreEntry` / `#shouldIgnoreEntry`、
  `NotificationUtil#shouldIgnoreEntry`
- 额外回退：清空 `FoldCoordinator$shadeExpansionListener$1#mPendingNotifications`

### 禁止将通知收纳为通知组

- Android 17 / HyperOS 4：
  - `GroupMemberManagerLegacy#isGroupSummary` → `false`
  - `GroupMemberManagerLegacy#getGroupSummary` → `null`
  - `GroupMemberManagerLegacy#getChildren` → `null`
  - `NotificationEntryAdapter#isGroupRoot` → `false`
- 兼容回退：
  - `GroupMembershipManagerImpl#isGroupSummary` → `false`
  - `GroupMembershipManagerImpl#getGroupSummary` → `null`
  - `PipelineEntry#getChildren` → `null`
  - `ExpandableNotificationRow#onAttachedChildrenCountChanged` → 跳过原逻辑
- 额外过滤：`MiuiNotifCoordinator$miuiNotifFilter$1#shouldFilterOut` 对带 `FLAG_GROUP_SUMMARY` 的通知返回 `true`，
  连系统自动分组（`Aggregate_AlertingSection` / `Aggregate_SilentSection` 等）的摘要一起隐藏，只保留子通知

### 长文本自动展开（1.2.0 已移除）

1.2.0 起不再 Hook `ExpandableNotificationRow#isExpanded$1`，也不再修改通知 TextView 的 maxLines。
如果你需要这个效果，请使用 HyperLight。

目标类名/方法名来自 HyperOS 4 SystemUI 的公开行为与 HyperLight 1.2.4 / HyperCeiler 的适配研究；
本仓库不包含它们的源代码。

## 构建

本机不需要 Android 开发环境，全部交给 GitHub Actions：

- `.github/workflows/build.yml`：JDK 17 + Android SDK + `./gradlew lint test assembleRelease`
- 构建产物：`app/build/outputs/apk/release/app-release.apk`
- 打 `v*` tag 时会自动创建 GitHub Release

本地构建（可选）：

```bash
./gradlew lint test assembleRelease
```

## 测试与日志

CI 只能验证编译、Lint 和单元测试，**Hook 的运行时效果必须在真机上验证**。安装后：

1. 用 LSPosed 日志过滤 tag `HyperNotifyTweaks`，应看到 `hooked ...` 行。
2. 连续发多条通知，观察是否还出现「历史通知」分组。
3. 用同一应用连续发多条通知，观察是否还被合并成通知组。
4. 如果某个 Hook 显示 `target not found`，说明当前 SystemUI 版本的方法名有变化，请带上日志和系统版本提 Issue。

## 已知限制

- 目标方法是 HyperOS 4 SystemUI 的私有实现，系统更新后可能改名；模块会安全地跳过找不到的目标，不会因此崩溃。
- 两个功能常开，没有开关。
- 仅适配手机，平板未验证。
- 1.2.0 起使用仓库内公开的测试 keystore 签名，保证后续版本可以覆盖升级。从 1.1.0 升级需要先卸载旧版一次（旧版是 CI 临时 debug 签名，无法覆盖安装）。

## License

Apache-2.0
