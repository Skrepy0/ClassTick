# 发布与应用内更新

## 版本号

统一维护项目根目录 `gradle.properties`：

```properties
appVersionName=1.0
appVersionCode=1
```

Gradle、发布脚本和更新元数据生成流程使用这两个属性。版本名支持 `1.1`
或 `1.1.0`，每次发布的整数 `appVersionCode` 必须递增。

## 配置签名

在 GitHub 仓库 Settings → Secrets and variables → Actions 中设置：

- `CLASSTICK_KEYSTORE_BASE64`：正式签名 keystore 的 Base64 内容。
- `CLASSTICK_STORE_PASSWORD`：keystore 密码。
- `CLASSTICK_KEY_ALIAS`：签名密钥别名。
- `CLASSTICK_KEY_PASSWORD`：密钥密码。

长期使用同一个正式签名密钥并做好安全备份。不要把密钥、密码提交到 Git。
工作流缺少任一签名输入时会直接失败，不会退回 debug 签名。

本地签名构建需要设置进程环境变量 `CLASSTICK_KEYSTORE_PATH`（绝对路径），
以及上述三个密码/别名变量，然后执行：

```powershell
.\gradlew.bat :app:assembleRelease
```

未设置签名路径时，本地 Release 构建产出 `app-release-unsigned.apk`，
该包不能直接安装或作为应用内更新发布。

## 发布命令

使用 PowerShell 7，先在项目根目录预演，再更新版本：

```powershell
pwsh -NoProfile -File scripts/release.ps1 -VersionName 1.1 -VersionCode 2 -DryRun
pwsh -NoProfile -File scripts/release.ps1 -VersionName 1.1 -VersionCode 2
```

预演不修改文件、标签或远程仓库。第二条只修改版本属性。
检查并提交版本和本次发布的源码后，确认工作区干净、已获取历史发布标签：

```powershell
git fetch origin --tags
pwsh -NoProfile -File scripts/release.ps1 -DryRun
pwsh -NoProfile -File scripts/release.ps1 -Publish
```

`-Publish` 创建带注释的 `v<appVersionName>` 标签，并将当前分支和标签
原子推送到 `origin`。脚本需要 Git、远程写权限和 Git 提交者身份。
它拒绝脏工作区、重复标签，以及不高于本地历史版本标签的 versionCode。
脚本不会自动提交文件；版本更新参数和 `-Publish` 必须分开执行。
推送失败时会保留本地标签供检查，请勿未经检查直接覆盖远程标签。

标签推送触发 `.github/workflows/release.yml`：

1. 核对标签与根目录版本属性，检查所有签名输入。
2. 运行发布脚本测试、Spotless、单测和 Release lint。
3. 构建签名 APK，验证 APK 签名、包名和版本。
4. 生成 `ClassTick-<version>.apk` 和 `update.json`。
5. 先上传到草稿 Release，上传成功后才公开发布并设为 latest。

`update.json` 包含 `versionName`、`versionCode`、`minSdk`、`apkName`、
`size`、`sha256`。文件大小与 SHA-256 从实际 APK 计算；元数据和 APK
必须属于同一个 Release。工作流失败时先检查 Actions 日志；如上传阶段失败，
可能留有草稿 Release，修复后需处理该草稿再重试，不要公开不完整的发布。

## 应用内更新

- 应用打开或返回主页面时自动检查 GitHub 的稳定 Release，最多每天一次。
- 在“设置 → 关于 ClassTick”中点击原有版本信息，进入同风格的版本信息底部面板；
  使用面板内的按钮检查更新，也可在面板内关闭自动检查。
- 检查结果、新版本说明、下载进度、错误重试和安装权限提示均在该面板内展示。
- 自动检查失败不干扰使用；手动检查失败提供重试操作。
- 确认版本说明后才下载，下载过程中显示进度。
- 下载完成校验大小、SHA-256、包名、递增版本号和相同签名证书集合。
- 根据 Android 系统要求申请“允许安装未知应用”，返回后继续先前确认的安装。
- 最终安装仍须用户在系统安装器中确认；不支持静默安装。
- 页面销毁会取消正在进行的下载；可重新检查并从头下载。

更新源固定为 `Skrepy0/ClassTick` 的 GitHub Releases，忽略草稿和预发布版本。
不支持签名密钥轮换。正式签名无法覆盖使用不同 debug 密钥的现有安装；
如需卸载 debug 版本迁移，请先导出课表数据，避免丢失。

## 本地验证

```powershell
pwsh -NoProfile -File scripts/tests/Release.Tests.ps1
.\gradlew.bat spotlessCheck :app:testDebugUnitTest :app:lintDebug :app:lintRelease :app:assembleDebug :app:assembleRelease
```

签名发布需要真实配置上述 Secrets；完整下载、权限返回、系统安装器及保留数据
升级流程仍需使用相同正式签名、递增版本号的 APK 在 Android 设备上验收。
