# GYTV-TV

GYTV 的 **Android TV 独立客户端**。与手机端仓库 `GYTV-Mobile` 完全隔离：独立仓库、独立版本线、独立包名（`com.gytv.tv`）、零共享代码、零共享依赖。

## 版本 v1.3.0（本轮新增 / UI 优化）

- **首页精简**：主界面移除版本号、检查更新按钮、服务器账号、海报缓存信息以及底部「云端观看记录」小字；顶栏仅保留 搜索 / 刷新 / 设置 / 用户，底部不再显示调试性状态文字（加载失败改用 Toast 提示）。
- **设置集中展示**：右上角「设置」弹窗顶部集中展示 版本号 / 服务器地址 / 当前账号 / 海报缓存占用与上限 / 当前缓冲模式，下方功能项：切换缓冲模式、设置海报缓存上限、清理海报缓存、切换账号 / 重新登录、检查更新。
- **登录页重构**：服务器地址固定为 `https://tv.jypp.top:6433`，登录界面不再显示服务器地址输入框/标签，仅需输入用户名和密码；重新设计为深色圆角卡片 + 圆角输入框 + 蓝色主按钮。
- **播放页精简**：底部只显示 `当前时间 / 总时长`，去掉「已观看 Ns（满15秒后写入观看记录…）」防呆提示小字；15 秒防呆写入、切换源覆盖逻辑保持不变。底部按钮改为半透明圆角样式并带遥控器焦点高亮。
- **新增「最近搜索」**：搜索页本地保存最近 12 条搜索词（`search_history`），输入为空时展示最近搜索列表（点击直接搜索、长按清空），联想搜索与聚合搜索逻辑不变。
- **新增「相关推荐」**：详情页新增横向海报推荐区（来自 `/api/media/info` 的 `recommends`，最多 10 条），点击相关推荐海报直接进入对应节目详情页。
- **UI 优化**：统一深蓝黑配色（`#0B1118`）、卡片圆角与描边、主按钮/次按钮选中态、遥控器 D-Pad 焦点高亮、搜索框与详情页按钮圆角化，海报卡片间距与字号统一优化。

## 版本 v1.2.0


- **首页热门聚合**：接入服务端 `/api/home?limit=20`（服务端内存缓存 5 分钟，热门电影 / 热门剧集 / 热门综艺 / 今日新番），横向海报卡片遥控器可聚焦点击，直接进入节目详情页；同时保留「最近观看」海报区（点击从云端记录续播）。
- **主界面右上角入口**：新增「设置」与「用户管理」按钮（`btn_settings` / `btn_users`）。
- **节目信息 + 演职员 + 短评**：详情页调用 `/api/media/info`（豆瓣优先、TMDB 兜底、服务端缓存 30 分钟），展示评分/评价人数/类型标签/导演/主演/简介与最多 8 条热门短评（作者、星级、日期、有用数）；详情接口返回 `douban_id`/`tmdb_id` 时自动补齐重拉。
- **TV 端联想搜索（TV 专属）**：搜索框输入 300ms 防抖调用 `/api/search/suggestions?q=`（服务端并发最多 3 源 + 120 秒缓存），下拉联想词列表，遥控器上下选中点击即搜索；返回键先收起联想列表。
- **用户管理**：调用 `/api/users` 列出账号（当前用户标记 `●`）；点击条目输入密码切换用户（失败自动还原原账号会话）；长按条目确认删除（当前用户不可删，需站长/管理员权限）；支持弹窗添加新用户。
- **海报磁盘缓存（LRU）**：`PosterCache` 将首页、最近观看、详情页海报下载到 `files/posters/`（MD5 文件名，`lastModified` 作为最近使用时间），默认上限 30MB，可在「设置 → 海报缓存上限」选择 10/20/30/50 MB，超限自动按最久未使用顺序删除；进入首页时后台预取最近观看海报（最多 16 张），播放页加载线路后同步缓存当前节目海报。
- **设置面板**：缓冲模式（默认 / 增强 / 强力，对应探测超时 6000/7500/9000ms、切源失败重试延迟 400/700/1200ms）、海报缓存上限、清理海报缓存、修改服务器地址/重新登录、检查更新。
- **播放页接入设置**：`RouteFinder.find(..., probeTimeoutMs)` 按缓冲模式传 `/api/playback/probe?timeoutMs=`，播放失败切换下一线路的延迟取 `AppSettings.failoverDelayMs()`；15 秒观看记录防呆逻辑保持不变。

## 版本 v1.1.0（第 1 版功能）

- **远程更新（OTA，必须）**：启动自动 + 手动检查 `/api/ota/check?platform=tv`，通过本机服务器 `/api/ota/download` 下载 `gytv-tv-<version>.apk`，校验大小后调起系统安装器（Android 7+ 通过内置 `ApkProvider` 授权 content:// URI，Android 8+ 引导开启未知来源安装权限）。以后版本推送全部走服务器 OTA。
- **云端最近观看起步**：登录后读取 `/api/playrecords`，按保存时间倒序展示；点击即可从云端记录的播放源、集数、进度续播。
- **原生择优线路**：整合 `/api/detail` + `/api/search`（`adfilter=server` 去广告代理）+ 并发 `/api/playback/probe`，按服务端同款规则（证据等级 > 启动耗时 > 速率 > 延迟）选最佳线路起播；播放页可随时「换源」，展示各线路画质/速度/首片耗时。
- **原生搜索与详情**：聚合搜索全部片源（服务端相关性排序），详情页选择剧集起播。
- **观看记录防呆**：
  - 同一内容只保留一条记录，切换播放源后由服务端按 `content_key`（标题+年份）覆盖旧源记录，不会每切一个源多出一条；
  - 画面渲染后累计观看满 **15 秒**才首次写入记录，之后每 15 秒及暂停/退出时保存；
  - 切换源重置计时并保留旧记录，新源看满 15 秒后才覆盖；
  - 秒开秒退（未满 15 秒）不写入、不删除，避免旧观看记录丢失。
- **原生播放与去广告**：使用系统 `MediaPlayer` 播放服务端下发的 `/api/proxy/m3u8-filter` 签名地址，播放列表已剔除广告分段，分片走 `/api/proxy/m3u8-asset`；不依赖 WebView，零第三方依赖。

## 兼容范围

- **最低 Android 4.0（API 14）**，向上兼容到最新 Android TV 系统
- 仅使用 Android 平台自带 API（`HttpURLConnection`、`MediaPlayer`、`org.json`、系统控件），不引入 AndroidX / Kotlin / Leanback
- 已声明 `LEANBACK_LAUNCHER` 与 `LAUNCHER` 入口、横屏、TV banner、`usesCleartextTraffic=true`（局域网 HTTP 直连）、`touchscreen` 非必需（遥控器 D-Pad 可操作）

## 版本线（与手机端无关）

| 位置 | 当前值 |
| --- | --- |
| `app/build.gradle` → `versionName` | `1.3.0` |
| `app/build.gradle` → `versionCode` | `4` |
| Git tag | `v1.3.0` |

手机端在 `GYTV-Mobile` 仓库独立维护自己的 `versionName` / `versionCode` / tag，两端互不约束。

## 云端构建环境

`.github/workflows/build.yml` 在 GitHub Actions 的 Ubuntu runner 上自动准备：JDK 17 + Android SDK（platform 35 / build-tools 35.0.0）+ Gradle 8.9，产出 `app-release.apk`：

- push 到 `main` / `pull_request`：仅构建并上传 artifact
- push tag `v*`（例如 `v1.3.0`）：构建后自动创建 GitHub Release，并上传资产 `gytv-tv-<version>.apk`

发布步骤：修改 `app/build.gradle` 的 `versionName`/`versionCode` → 提交 → `git tag v1.3.0 && git push origin v1.3.0`。

## 与服务端对接

- 服务端仓库：`1240882294/GYTV`（API 参考见 `docs/API.md`，OTA 见 `docs/OTA.md`，播放链路见 `docs/PLAYBACK.md`）
- 登录：`POST /api/login`（`{username,password}`），保存 `Set-Cookie: auth=...`，后续请求带 `Cookie: auth=<value>`
- 搜索/详情追加 `adfilter=server` 强制走服务端去广告代理
- 版本检查只认 `platform=tv`；TV 端安装包只发布在本仓库 Release 中，资产名 `gytv-tv-<version>.apk`

## 本地构建

```bash
# 需 JDK 17 + Android SDK (platform 35, build-tools 35.0.0) + Gradle 8.9
gradle :app:assembleRelease
```

## 目录结构

```
app/src/main/java/com/gytv/tv/
  MainActivity.java      登录 / 首页热门 + 最近观看海报 / 设置 / 用户管理 / 更新入口
  SearchActivity.java    聚合搜索 + 联想搜索（防抖下拉）
  DetailActivity.java    节目信息(演职员/短评) + 详情与剧集列表
  PlayerActivity.java    原生播放 + 择优起播 + 换源 + 15 秒记录防呆 + 缓冲模式
  AppSettings.java       本地设置（缓冲模式 / 海报缓存上限）
  HomeFeed.java          首页热门数据模型与解析
  ProgramInfo.java       节目信息/演职员/短评模型与解析
  UserAdmin.java         用户列表 / 添加 / 删除
  PosterCache.java       海报磁盘缓存（LRU 容量控制）
  ImageLoader.java       海报异步加载与预取
  RouteFinder.java       多源候选聚合与探测排序
  OtaUpdater.java        OTA 检查 / 下载 / 安装
  HistoryRecord.java     观看记录模型与 content_key 归一化
  ServerClient.java      独立网络层（Cookie / JSON / 下载）
  ApkProvider.java       本地 APK content:// 授权
app/src/main/res/                                    布局、主题、图标、TV banner
.github/workflows/build.yml                          云端构建与 Release 发布
```
