# GYTV-TV

GYTV 的 **Android TV 独立客户端**。与手机端仓库 `GYTV-Mobile` 完全隔离：独立仓库、独立版本线、独立包名（`com.gytv.tv`）、零共享代码、零共享依赖。

## 兼容范围

- **最低 Android 4.0（API 14）**，向上兼容到最新 Android TV 系统
- 仅使用 Android 平台自带 API（`HttpURLConnection`、`org.json`、系统控件），不引入 AndroidX / Kotlin / Leanback 等要求高版本或额外依赖的组件
- 已声明 `LEANBACK_LAUNCHER` 与 `LAUNCHER` 入口、横屏、`usesCleartextTraffic=true`（允许局域网 HTTP 直连）、`touchscreen` 非必需（遥控器 D-Pad 可操作）

## 版本线（与手机端无关）

| 位置 | 当前值 |
| --- | --- |
| `app/build.gradle` → `versionName` | `1.0.0` |
| `app/build.gradle` → `versionCode` | `1` |
| Git tag | `v1.0.0` |

手机端在 `GYTV-Mobile` 仓库独立维护自己的 `versionName` / `versionCode` / tag，两端互不约束。

## 云端构建环境

`.github/workflows/build.yml` 在 GitHub Actions 的 Ubuntu runner 上自动准备：JDK 17 + Android SDK（platform 35 / build-tools 35.0.0）+ Gradle 8.9，产出 `app-release.apk`：

- push 到 `main` / `pull_request`：仅构建并上传 artifact
- push tag `v*`（例如 `v1.0.1`）：构建后自动创建 GitHub Release，并上传资产 `gytv-tv-<version>.apk`

发布步骤：修改 `app/build.gradle` 的 `versionName`/`versionCode` → 提交 → `git tag v1.0.1 && git push origin v1.0.1`。

## 与服务器对接

- 服务端仓库：`1240882294/GYTV`（API 参考见其 `docs/API.md`，OTA 见 `docs/OTA.md`）
- 启动后用 `GET /api` 探活，用 `GET /api/ota/check?platform=tv&current=<version>` 检查 TV 端更新；下载走 `assets[].downloadUrl`（指向本机服务器，由服务器代理拉取 GitHub 安装包）
- 版本检查只认 `platform=tv`；TV 端安装包只发布在本仓库 Release 中，资产名 `gytv-tv-<version>.apk`

## 本地构建

```bash
# 需 JDK 17 + Android SDK (platform 35, build-tools 35.0.0) + Gradle 8.9
gradle :app:assembleRelease
```

## 目录结构

```
app/src/main/java/com/gytv/tv/MainActivity.java    入口（连通性 + 更新检查骨架）
app/src/main/java/com/gytv/tv/ServerClient.java    独立网络层（API 14 可用）
app/src/main/res/                                  布局、主题、图标、TV banner
.github/workflows/build.yml                        云端构建与 Release 发布
```
