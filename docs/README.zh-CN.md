<div align="center">

<img src="../assets/images/icon.png" alt="ClassTick 应用图标" width="112" height="112">

# ClassTick

原生 Android 课程表应用，用于管理课程、定制课表外观，并在上课前接收提醒。

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat&logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Language-Java-3878D8?style=flat)
[![License: GPLv3](https://img.shields.io/badge/License-GPLv3-blue?style=flat)](../LICENSE)

[English](../README.md) · [反馈问题](https://github.com/Skrepy0/ClassTick/issues)

</div>

ClassTick 将课程、上课安排和可复用的时间预设分开管理。你可以维护多个课表，为同一门课程配置多个上课安排，也可以调整每日节次，无需重新录入课程。

## 开始使用

支持 Android 8.0（API 26）及以上版本。

按下方说明构建应用，然后在设备上安装 `app/build/outputs/apk/debug/app-debug.apk`。

1. 进入「设置 → 课表 → 课程表管理」，点击右下角加号创建课表。
2. 设置课表名称、开始日期，并选择课表时间预设。总周数和每日节次时间由预设管理。
3. 添加课程，设置上课星期、周次和时段。
4. 回到主页，左右滑动切换周次。

也可以通过 ClassTick 导出的 JSON 文件导入已有课表。

## 主要功能

- **课表与课程管理。** 支持多个课表，课程可设置颜色、分类、教师、地点和备注。一门课程可以有多个上课安排，支持按节次或具体起止时间设置。
- **每周课程展示。** 可显示当前周之外的课程，通过浅色和标签区分。重叠课程合并展示，在详情中切换查看；支持复制课程信息和直接进入编辑。
- **界面定制。** 支持主题预设与拾色器、背景图片裁剪、模糊及透明度设置，可切换节次时间、日期数字和课程分类的显示。支持简体中文、英文及跟随系统语言。
- **JSON 导入导出。** 文件包含课表、课程、上课周次及绑定的时间预设，便于迁移课表数据。
- **课前提醒。** 通过小时和分钟设置提前提醒时间，以每个课程块的开始时间为准，连续课程中的中间节次不会重复触发提醒。

课表数据通过 Room 保存在本地，设备偏好通过 DataStore 保存。目前没有账号或云同步服务。

## 提醒设置与限制

在应用内开启提醒，并按提示授予通知和精确闹钟权限。根据设备的系统限制，可能还需要允许应用在后台运行。

在已测试的一加设备上，后台稳定提醒需要开启「完全允许后台行为」。清理最近任务中的应用后可能无法提醒；强行停止应用后不支持继续提醒。本应用通过系统本地闹钟发送提醒，没有远程推送服务。

## 从源码构建

使用支持当前 Android Gradle Plugin 的 Android Studio 打开项目。项目使用 **JDK 21 运行 Gradle**、**Android SDK 36.1**，Java 源码兼容级别为 11。请通过 Android Studio 安装所需 SDK，并在本地配置 SDK 路径。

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

运行单元测试、Android Lint 和调试构建：

```powershell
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
