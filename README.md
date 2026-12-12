# HyperNotifyTweaks

一个只做一件事的 HyperOS 4 SystemUI 小模块：

- **禁止收纳为历史通知**：通知不再被折叠进「历史通知」。

对应 HyperCeiler 的「禁止折叠为历史通知」。功能常开，没有设置界面。

> 历史版本曾包含「禁止将通知收纳为通知组」和「长文本自动展开」。1.3.0 起只保留禁止历史，版本差异见下表。

## 版本区别

| 版本 | 禁止收纳为历史 | 禁止将通知收纳为通知组 | 长文本自动展开 |
| --- | --- | --- | --- |
| v1.0.x | 是 | 否 | 是 |
| v1.1.x – v1.2.x | 是 | 是 | v1.1 有；v1.2 起移除 |
| v1.3.x | 是 | 否 | 否 |

- **v1.0.0**：最初版本，禁止历史 + 长文本自动展开。
- **v1.1.0**：加入禁止通知分组；**v1.2.0** 移除长文本；**v1.2.1** 修复系统自动分组的摘要过滤。
- **v1.3.0**：移除禁止通知分组，只保留禁止历史。需要分组功能请继续使用 v1.2.1。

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

模块在 `com.android.systemui` 进程加载时只安装「禁止收纳为历史」相关 Hook：

- 主目标：`com.miui.systemui.notification.MiuiBaseNotifUtil#shouldSuppressFold` → 返回 `true`
- 兼容回退：`FoldCoordinator#access$shouldIgnoreEntry` / `#shouldIgnoreEntry`、
  `NotificationUtil#shouldIgnoreEntry`
- 额外回退：清空 `FoldCoordinator$shadeExpansionListener$1#mPendingNotifications`

1.3.0 不再 Hook 任何通知分组相关类，系统通知分组行为保持默认。

目标类名/方法名来自 HyperOS 4 SystemUI 的公开行为与 HyperCeiler 的适配研究；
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

1. 用 LSPosed / Vector 日志过滤 tag `HyperNotifyTweaks`，应看到 `hooked ...` 行。
2. 连续发多条通知，观察是否还出现「历史通知」分组。
3. 确认通知分组行为与未安装模块时一致（1.3.0 不再修改分组）。
4. 如果某个 Hook 显示 `target not found`，说明当前 SystemUI 版本的方法名有变化，请带上日志和系统版本提 Issue。

## 已知限制

- 目标方法是 HyperOS 4 SystemUI 的私有实现，系统更新后可能改名；模块会安全地跳过找不到的目标，不会因此崩溃。
- 功能常开，没有开关。
- 仅适配手机，平板未验证。
- 1.2.0 起使用仓库内公开的测试 keystore 签名，保证后续版本可以覆盖升级；1.3.0 与 1.2.x 签名相同，可直接覆盖安装。从 1.1.0 及更早版本升级仍需先卸载旧版一次。

## License

Apache-2.0
