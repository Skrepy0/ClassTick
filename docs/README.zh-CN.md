<div align="center">

<img src="../assets/images/icon.png" alt="ClassTick 应用图标" width="112" height="112">

# ClassTick

原生 Android 课程表应用，用于管理课程、定制课表外观，并在上课前接收提醒。

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat&logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Language-Java-3878D8?style=flat)
[![License: GPLv3](https://img.shields.io/badge/License-GPLv3-blue?style=flat)](../LICENSE)

[English](../README.md) · [反馈问题](https://github.com/Skrepy0/ClassTick/issues)

如果 ClassTick 对你有帮助，欢迎点个 Star ⭐，谢谢支持！

</div>

你可以为不同学期建立课表，为一门课程安排多个上课时段，并在课表之间复用每日节次设置。ClassTick 将课表保存在设备本地，无需注册账号。

## 开始使用

支持 Android 8.0（API 26）及以上版本。

从 [GitHub Releases](https://github.com/Skrepy0/ClassTick/releases) 下载 APK，在设备上打开并安装。如果 Android 提示需要授权，请允许用于打开 APK 的浏览器或文件管理器安装应用。

1. 进入「设置 → 课表 → 课程表管理」，点击右下角加号创建课表。
2. 设置课表名称、开始日期，并选择课表时间预设。总周数和每日节次时间由预设管理。
3. 添加课程，设置上课星期、周次和时段。
4. 回到主页，左右滑动切换周次。

也可以通过 ClassTick 导出的 JSON 文件导入已有课表。

## 用 Agent 生成课表

将 [generate-classtable 技能](../skills/generate-classtable/)安装到 Agent 后，可以让它把课程信息整理成 ClassTick 可导入的 JSON 文件。

1. 将 `skills/generate-classtable` 整个文件夹放入所用 Agent 的技能目录，保留其中的文件和子目录。Agent 需支持 `SKILL.md` 技能。
2. 将课程信息发给 Agent，可以是文字，也可以是它能读取的课表截图、表格等附件，并让它使用 `generate-classtable`。
3. 回答缺失信息的追问，确认课表内容后，将生成的 `.json` 文件导入 ClassTick。

日期、教学周、作息时间等信息缺失或有冲突时，技能会先向你确认，再生成文件。老师、教室等可选信息经你同意后可以留空。

使用技能无需下载 ClassTick 源码或配置 Android 开发工具。Agent 能运行 Python 时可使用随附的格式校验脚本；不能运行时，会按格式规则检查，并提供完整 JSON 供你保存。

## 主要功能

- 管理多个课表和可复用的时间预设。课程可设置颜色、分类、教师、地点和备注，一门课程可以有多个上课安排，按节次或具体起止时间设置。
- 左右滑动切换周次。当前周之外的课程可通过浅色和标签区分。重叠课程合并展示，打开详情即可切换查看、复制课程信息或进入编辑。
- 选择预设主题色，或用拾色器自定义颜色。背景图片支持裁剪、模糊和透明度调整，节次时间、日期数字和课程分类可按需显示。支持简体中文、英文及跟随系统语言。
- 通过 JSON 导入导出课表，文件包含课程、上课周次及绑定的时间预设，便于迁移数据。
- 通过小时和分钟设置提前提醒时间。每个课程块按开始时间提醒一次，连续课程中的中间节次不会重复触发。

课表数据通过 Room 保存在本地，设备偏好通过 DataStore 保存。目前没有账号或云同步服务。

## 提醒设置与限制

在应用内开启提醒，并按提示授予通知和精确闹钟权限。根据设备的系统限制，可能还需要允许应用在后台运行。

后台稳定提醒可能需要开启「完全允许后台行为」。清理最近任务中的应用后可能无法提醒；强行停止应用后不支持继续提醒。本应用通过系统本地闹钟发送提醒，没有远程推送服务。

## 应用更新

进入「设置 → 关于 → 版本信息」可检查更新、查看更新说明，并下载可用的新版本。自动检查更新也可以在这里开关。

检查和下载更新通过 GitHub Releases 完成，需要网络连接。下载后，按 Android 提示允许 ClassTick 安装应用，再到系统安装器中确认更新。更新包必须与已安装的应用使用相同的签名密钥；本地构建的调试 APK 与发布版本可能使用不同的密钥。

## 从源码构建

使用支持当前 Android Gradle Plugin 的 Android Studio 打开项目，以 JDK 21 运行 Gradle，并通过 Android Studio 安装 Android SDK 36.1。Java 源码兼容级别为 11，SDK 路径需在本地配置。

```powershell
git clone https://github.com/Skrepy0/ClassTick.git
cd ClassTick
.\gradlew.bat :app:assembleDebug
```

Linux 或 macOS 下，将 `.\gradlew.bat` 替换为 `./gradlew`。

生成的调试 APK 位于：

```text
app/build/outputs/apk/debug/app-debug.apk
```

## 开发与验证

项目采用 Java 与 XML View，使用 AndroidX、Material Components、Room 和 DataStore。

运行与 CI 一致的格式检查、单元测试、Android Lint 和调试构建：

```powershell
.\gradlew.bat spotlessCheck
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:assembleDebug
```

连接设备或模拟器后，可运行仪器测试：

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

对接 JSON 数据时，建议先从应用导出一份文件作为格式参考。当前导出格式为 `schemaVersion: 2`，包含单个课表及其时间预设、课程数据。其他软件的 JSON 文件需要转换格式后再导入。

反馈问题时，请附上复现步骤、Android 版本、设备型号和相关日志。提交日志或导出文件前，请移除个人课程信息。

## 作者与许可证

作者：[Skrepy2233](https://github.com/Skrepy0)。

版权所有 © 2026 Skrepy2233。

ClassTick 使用 [GNU General Public License v3.0](../LICENSE) 许可证。
