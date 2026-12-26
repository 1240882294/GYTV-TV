# GYTV-TV

GYTV 的 **Android TV 独立客户端**。与手机端仓库 `GYTV-Mobile` 完全隔离：独立仓库、独立版本线、独立包名（`com.gytv.tv`）、独立签名密钥、零共享代码、零共享依赖。

> **命名与版本线规范（防远端推送 / 安装包混淆）**：TV 端应用名 `GYTV-T`，版本线固定为 **`T2.x.y`**（自 `T2.0.0` 起），版本号、tag、安装包一律以 **T** 开头（如 `T2.3.2`、tag `T2.3.2`、`gytv-tv-T2.3.2.apk`）；手机端版本线固定为 **`V1.x.y`**（如 `V1.5.0`、`gytv-mobile-V1.5.0.apk`）。**两端数字段不重叠**（TV `2.x` / 手机 `1.x`），服务端 OTA 强制只认本端前缀 `T*`/`V*`，资产必须精确为 `gytv-tv-<tag>.apk` / `gytv-mobile-<tag>.apk`，历史 `v1.x` 旧调试签名 Release 不参与 OTA。

## ⬇️ 下载安装包（Android TV 端）

> 直接点击下方链接即可下载安装包（进入 GitHub Release 后点击 Assets 里的 `.apk`）：
>
> ### 👉 [下载最新 TV 端 `gytv-tv-T2.4.28.apk`（234,187 字节，已发布 GitHub Release）](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.28/gytv-tv-T2.4.28.apk)
>
> 全部版本列表：[Releases 页面](https://github.com/1240882294/GYTV-TV/releases)
>
> ✅ 发布状态：T2.4.28（用户反馈「将手机端/TV端截图中圈出的继续观看位置：角标显示总集数，底部显示观看到多少集以及观看百分比进度，在总播放记录里也这样显示」：TV 端 `item_record_card.xml` 继续观看卡片封面右上新增总集数角标 `tv_card_badge`；`item_poster_grid.xml` 海报网格新增记录角标 `tv_poster_badge` 与底部进度条 `poster_progress_track/fill/rest`（默认隐藏）；`MainActivity.entryForRecord` 统一生成 badge「全 N 集」、meta「看到第 N 集 · P%」与 progress，`renderHome` 绑定继续观看角标，`TAB_RECENT`（最近播放/总播放记录）直接复用 entryForRecord，网格适配器按记录绑定角标与进度条并对普通电影/剧集/综艺海报隐藏；版本 `T2.4.28`（`versionCode 39`）；同步手机端 V1.5.38，服务端 v2.3.8 未动）已推送 main / tag `T2.4.28`，GitHub Actions 构建并发布 Release（main 运行 `51897032827`、tag 运行 `51897032836` 均 success；Release 非草稿、非预发布）；GitHub Release 资产 234,187 字节 / SHA256 `1d5719fa053d189d5df5a12241fc20a92a9a7d8bf0554ed925fb9eb3182a4429`（本地正式签名构建 234,178 字节，仅构建元数据差异，版本与签名一致），固定发布签名 `CN=GYTV TV`（versionCode 39 / versionName T2.4.28，Android 5.1.1 模拟器端到端实测通过，首页继续观看与最近播放角标/底部进度/进度条完整无截断、普通海报不显示角标、logcat 无 FATAL）。T2.4.27 归档为上一版本；回滚标签 `rollback-T2.4.27-official`（→ `87c0e09`）已推送。
> 上一版 ✅ 发布状态：T2.4.27（用户反馈「将主页最上面的图标、首页、电影、剧集、综艺、最近播放，以及最上面 dock 栏的功能按键图标放大一点。包括字体也稍微大一点，太小了」：顶部栏品牌图标 `tv_brand_mark_bg` 19→26dp、`brand_glyph` 27→40dp、GYTV 标识 13→17sp；5 个导航标签字号 12→15sp、内边距 8/5→10/6dp、选中圆点 2.5→3.5dp；右侧功能按钮 36→46dp，搜索/刷新/设置/账号图标视图 40/29/25/25→50/46/44/44dp；时钟 13→16sp；首页 hero 眉题 11→13sp、元信息 12→14sp、继续播放 13→15sp、集数 12→14sp、「继续观看」标题 14→17sp、副标题 10→12sp；分区标题 28sp 不变，数量/提示 10→12sp；海报卡标题 11→12sp、评分与元信息 9→10sp；继续观看卡片标题 11→13sp、副标题 9→10sp；并同步收紧分区标题上边距 20→4dp、网格上边距 10→4dp、列间距行距 6→3dp、卡片上下内边距 3→2dp，保证 7 列两行海报墙 + 下方片名/评分完整不裁切；版本 `T2.4.27`（`versionCode 38`）；仅 TV 端，手机端 V1.5.37、服务端 v2.3.8 未动）已推送 main / tag `T2.4.27`，GitHub Actions 构建并发布 Release（main 运行 `51785437345`、tag 运行 `51785437173` 均 success；Release 非草稿、非预发布）；GitHub Release 资产 233,367 字节 / SHA256 `db280f0ee35920826a7a59be92d4e242bb94bcaf546d6f94acddcac5814e628f`（本地正式签名构建 233,366 字节，仅构建元数据差异，版本与签名一致），固定发布签名 `CN=GYTV TV`（versionCode 38 / versionName T2.4.27，Android 5.1.1 模拟器端到端实测通过）。T2.4.26 归档为上一版本；回滚标签 `rollback-T2.4.26-official`（→ `774a46a`）已推送。
> 上一版 ✅ 发布状态：T2.4.26（用户反馈「电视端在主界面打开之后，选中的海报会有略微放大，放大之后字体会出现裁切；有时候切换海报放大后会出现海报不会自动缩小，我已经切换了界面，那个海报还是放大的效果」：根因是旧 `TvAnim.applyFocusVisual` 对整张海报卡片（海报 + 下方片名/评分）整体缩放 1.08x，文字随之放大并被边界/相邻卡片裁切，且 `renderActiveTab` 直接 `scaledCard = null`、`PosterGridAdapter.getView` 复用视图不复位，导致切换栏目/重绘后旧视图保持放大；改为 `TvAnim.applyCardImageFocus` 只对海报图容器（网格 `poster_wrap`、继续观看 `card_frame`）做 1.04x 轻微放大/失焦恢复，片名与评分不缩放、不裁切；`selectTab` 切换前 `clearCardFocus` + `resetRecordVisuals`，`renderActiveTab` 重绘前先复位并在仍聚焦时重新套用，新增 `resetGridVisuals`/`TvAnim.resetCardVisual` 兜底复位（含动画 cancel、scale、translationZ、selected），适配器每次绑定先复位；版本 `T2.4.26`（`versionCode 37`）；仅 TV 端，手机端 V1.5.37、服务端 v2.3.8 未动）已推送 main / tag `T2.4.26`，GitHub Actions 构建并发布 Release（main 运行 `51783987127`、tag 运行 `51783987659` 均 success；Release 非草稿、非预发布）；GitHub Release 资产 233,357 字节 / SHA256 `8d2c2b651a83e1487d815f2aec7ed1fa9fcc4de910d7347e65f2665567c2fda0`（本地正式签名构建 233,361 字节，仅构建元数据差异，版本与签名一致），固定发布签名 `CN=GYTV TV`（versionCode 37 / versionName T2.4.26，Android 5.1.1 模拟器端到端实测通过）。T2.4.25 归档为上一版本；回滚标签 `rollback-T2.4.25-official`（→ `423f085`）已推送。
> 上一版 ✅ 发布状态：T2.4.25（用户反馈「电视端所有气泡模块中间都有一个小方块，包括集数以及各大子菜单；播放界面底部 dock 栏的设置按钮删除；主页顶部导航的动漫删除；搜索界面换主页一样的极简风格；详情页从第1集择优播放按钮太大要缩小、详情界面也换成主页一样的极简风格不要毛玻璃」：根因是此前液态玻璃/毛玻璃多层 drawable 叠加径向渐变高光，在部分电视 GPU 上渲染出居中小方块；本次把 TV 端 43 个 drawable 全部重写为与主页一致的极简深空纯色风格（纯色深底 + 1dp 细描边 + 白/金强调，零径向渐变/多层高光/毛玻璃），新增 `tv_detail_chip_bg` / `tv_search_result_bg` / `color/tv_pill_text`（选中反白黑字）；`SearchActivity`、`PlayerActivity`、`DetailActivity` 移除全部 `LiquidGlass` / `LiquidBackdropDrawable` 调用，`AppTheme` 窗口底改 `tv_home_bg`；`activity_player.xml` 删除底部 dock 的 `btn_settings` 及对应 Java 逻辑/焦点链；`activity_main.xml` 删除 `nav_bangumi`，`MainActivity` 导航改 5 项（首页/电影/剧集/综艺/最近播放）并移除 `TAB_BANGUMI`；`activity_search.xml` / `item_search_result.xml` 整体重写为极简深色（标题行、纯色输入框、白底黑字主按钮、无玻璃列表行）；`activity_detail.xml` 重写为极简深色（去掉 `BlurBackdropView` 毛玻璃 hero 与 scrim，小海报直接显示），`btn_play_main` 由撑满宽大按钮改为 `wrap_content` 42dp 高紧凑白底胶囊（15sp），从头播放/收藏 42dp 深底次级按钮；版本 `T2.4.25`（`versionCode 36`）；仅 TV 端，手机端 V1.5.37、服务端 v2.3.8 未动）已推送 main / tag `T2.4.25`，GitHub Actions 构建并发布 Release（main 运行 `51782242037`、tag 运行 `51782241953` 均 success；Release 非草稿、非预发布）；GitHub Release 资产 233,023 字节 / SHA256 `255f500ec0dbb7fa7ac1d620d42b4b663fd491d618a556241d85ee346e93fd1e`（本地正式签名构建 233,028 字节，仅构建元数据差异，版本与签名一致），固定发布签名 `CN=GYTV TV`（versionCode 36 / versionName T2.4.25，Android 5.1.1 模拟器端到端实测通过）。T2.4.24 归档为上一版本；回滚标签 `rollback-T2.4.24-official`（→ `071387c`）已推送。
> 上一版 ✅ 发布状态：T2.4.24（用户反馈「为什么有的海报高有的低，修复一下，手机TV端」：T2.4.23 按原图比例自适应高度，线上剧集原图多为 9:16（约 1.78）、电影/综艺多为 1.4~1.5，混排导致同排卡片高矮不一；`item_poster_grid.xml` 的 `iv_poster` 改为 `match_parent` + `scaleType="centerCrop"`，`MainActivity` 网格适配器 `posterInnerH = round(posterW × 1.72)` 并把 `poster_wrap` 高度固定为该值，`ivPoster` 保留 8dp 圆角 Outline；`ImageLoader` 透明占位固有尺寸同步 1080×1858；海报仍取豆瓣 `/view/photo/l/` 原图；焦点反馈仍为 `TvAnim` 轻微放大 1.05x、选中无白框；版本 `T2.4.24`（`versionCode 36`）；仅 TV 端，手机端同步 V1.5.37，服务端 v2.3.8 未动）已推送 main / tag `T2.4.24`，GitHub Actions 构建并发布 Release（main 运行 `51765508657`、tag 运行 `51765508079` 均 success；Release 非草稿、非预发布）；GitHub Release 资产 249,190 字节 / SHA256 `8ba242fa19a9ffa2b0a227746bcf2938115a6476d6d2443fdada8ee0a94b181a`（本地正式签名构建 249,199 字节 / SHA256 `1d326cd9ca3de441f74b955f62f57939a18c47b48199e7e06dcebc79d07ad9f6`，仅构建元数据差异，版本与签名一致），固定发布签名 `CN=GYTV TV`（versionCode 36 / versionName T2.4.24，Android 5.1.1 模拟器端到端实测通过）。T2.4.23 归档为上一版本；回滚标签 `rollback-T2.4.23-official`（→ `c67f43f`）已推送。
> 上一版 ✅ 发布状态：T2.4.23（用户反馈「手机端和电视端直接去掉外面的边框，只保留海报」：`item_poster_grid.xml` 的 `poster_wrap` 去掉 `android:background="@drawable/tv_poster_frame_bg"`（1dp 描边 + 焦点/选中 1.5dp 白色描边）与四周 1dp 内边距；网格适配器 `posterW` 改为 `colW - dp(6)` 不再额外扣 2dp，`ivPoster` 保留 8dp 圆角 Outline 轻微收角，高度仍由 `adjustViewBounds` 跟随海报原始比例；焦点反馈改由 `TvAnim.applyFocusVisual` 轻微放大（1.05x）体现，选中/聚焦无白框；海报地址仍走 `PosterCache.uncropPosterUrl()` 原图保证自带文字完整；版本 `T2.4.23`（`versionCode 35`）；仅 TV 端，手机端同步 V1.5.36，服务端 v2.3.8 未动）已推送 main / tag `T2.4.23`，GitHub Actions 构建并发布 Release（main 运行 `51758519071`、tag 运行 `51758519037` 均 success；Release 非草稿、非预发布）；GitHub Release 资产 249,194 字节 / SHA256 `ae17a7c2c0073558368ec74f9a03b34183d0aa4a1bef0233be57439afc1024bd`（本地正式签名构建 249,191 字节 / SHA256 `6a703cc146b6c398033be140db5373b5e6647c4df60a1ea94dac28baef813a02`，仅构建元数据差异，版本与签名一致），固定发布签名 `CN=GYTV TV`（versionCode 35 / versionName T2.4.23，Android 5.1.1 模拟器端到端实测通过）。T2.4.22 归档为上一版本；回滚标签 `rollback-T2.4.22-official`（→ `8730e46`）已推送。
> 上一版 ✅ 发布状态：T2.4.22（用户反馈「为什么黑边越来越多…我说的是海报有字体遮挡…让字体可以完全展示出来，且海报与边框不要留那么多黑边」：根因是服务端下发的豆瓣海报地址为 `s/m/l_ratio_poster`（豆瓣 2:3 裁剪版，实测同一张海报裁剪版 1080x1619、原图 1080x1920，顶部「优酷出品」与底部「今日开播/优酷/酷喵TV/出品方」等自带文字在源图里已被裁掉）；`PosterCache.normalizeUrl()` 新增 `uncropPosterUrl()` 把 `s/m/l_ratio_poster` 统一改写为 `l` 原图（明文与 image-proxy 的 %2F 编码均命中，无需改服务端）；`item_poster_grid.xml` 去掉左右 10dp/上下 14dp 大留白改 1dp 描边，`poster_wrap` 与 `iv_poster` 高度 `wrap_content` + `adjustViewBounds` 跟随原图比例铺满、无黑边无裁切；`tv_poster_frame_bg` 圆角 9→8dp 并恢复 `ivPoster` 8dp 圆角 Outline 轻微收边；`ImageLoader` 增加透明占位比例避免高度塌陷；版本 `T2.4.22`，`versionCode 34`；仅 TV 端，手机端同步 V1.5.35，服务端 v2.3.8 未动）已推送 main / tag `T2.4.22`，GitHub Actions 构建并发布 Release（main 运行 `51755191825`、tag 运行 `51755191987` 均 success；Release 非草稿、非预发布）；GitHub Release 资产 249,263 字节 / SHA256 `dc7a42d83096a24f06c528008bb0a01034d7c2da692d2a3844f2ef5c0f0dcf08`（本地正式签名构建 249,266 字节 / SHA256 `b3e6a9b7c824b8eadba0405157e648137069e7bce07fa75e247d4dc9f94b0cf7`，仅构建元数据差异，版本与签名一致），固定发布签名 `CN=GYTV TV`（versionCode 34 / versionName T2.4.22，Android 5.1.1 模拟器端到端实测通过）。T2.4.21 归档为上一版本；回滚标签 `rollback-T2.4.21-official`（→ `80ab5ee`）已推送。
> 上一版 ✅ 发布状态：T2.4.21（用户反馈「继续缩小，依旧有遮挡」：`item_poster_grid.xml` 的 `poster_wrap` 内边距由左右 5dp / 上下 10dp 加大到左右 10dp / 上下 14dp，海报在框内再缩小一圈、四周留白更宽；`computePosterHeight()` 海报可用宽度扣除左右内边距 `dp(20)` 后再算 2:3 高度、返回含上下内边距 `dp(28)` 的海报框高度并同步钳制；`PosterGridAdapter` 请求尺寸同步扣内边距；仍为 fitCenter 完整显示、不做圆角裁剪；版本 `T2.4.21`，`versionCode 33`；仅 TV 端，手机端同步 V1.5.34，服务端 v2.3.8 未动）已推送 main / tag `T2.4.21`，GitHub Actions 构建并发布 Release（main 运行 `51749429048`、tag 运行 `51749429491` 均 success；Release 非草稿、非预发布）；GitHub Release 资产 248,987 字节 / SHA256 `0e4c13c2579eb49c185d9aa59844df5874745a4d97330d61f00fd9769c7a23cc`（本地正式签名构建 248,984 字节 / SHA256 `8e9641179786673db6592652233acb7775a1a93ce6faad5ff02cdc1ba09b7a0c`，仅构建元数据差异，版本与签名一致），固定发布签名 `CN=GYTV TV`（versionCode 33 / versionName T2.4.21，Android 5.1.1 模拟器端到端实测通过）。T2.4.20 归档为上一版本；回滚标签 `rollback-T2.4.20-official`（→ `56c3e84`）已推送。
> 上一版 ✅ 发布状态：T2.4.20（用户反馈海报再小一点仍有点遮挡：`item_poster_grid.xml` 的 `poster_wrap` 增加四周内边距（左右 5dp / 上下 10dp），海报在框内再内缩一圈、四周均匀留白；`PosterGridAdapter` 移除 `ivPoster` 的 8dp 圆角 `OutlineProvider` 与 `setClipToOutline(true)`，不再裁剪海报四角（此前 2:3 海报刚好贴满框，8dp 圆角直接切掉贴角文字）；`computePosterHeight()` 的 `maxH` 扣除上下内边距（dp(20)），7 列 2 行仍完整进屏；圆角框背景与选中/聚焦白描边保留；版本 `T2.4.20`，`versionCode 32`；仅 TV 端，手机端同步 V1.5.33，服务端 v2.3.8 未动）已推送 main / tag `T2.4.20`，GitHub Actions 构建并发布 Release（main 运行 `51746500040`、tag 运行 `51746500397` 均 success；Release 非草稿、非预发布）；GitHub Release 资产 248,994 字节 / SHA256 `1b615634658e0d0a5244ac9449c82810bbb51a6c83a1b5fc258921e95271ae3c`（本地正式签名构建 248,993 字节 / SHA256 `38c5cda019b989f2725544a2b97821178c893e2d6d84c43e1dbc7b530c5c775a`，仅构建元数据差异，版本与签名一致），固定发布签名 `CN=GYTV TV`（versionCode 32 / versionName T2.4.20，Android 5.1.1 模拟器端到端实测通过）。T2.4.19 归档为上一版本；回滚标签 `rollback-T2.4.19-official`（→ `8ac3866`）已推送。

| 版本 | 安装包 | 说明 |
| --- | --- | --- |
| **T2.4.28（线上最新）** | [gytv-tv-T2.4.28.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.28/gytv-tv-T2.4.28.apk)（234,187 字节，SHA256 `1d5719fa053d189d5df5a12241fc20a92a9a7d8bf0554ed925fb9eb3182a4429`） | 继续观看与最近播放（总播放记录）卡片：右上角标显示总集数「全 N 集」，底部显示「看到第 N 集 · P%」观看百分比进度，最近播放网格补底部进度条；普通电影/剧集/综艺海报隐藏角标/进度条；同步手机端 V1.5.38，服务端未动；固定发布签名 `CN=GYTV TV` |
| T2.4.27（上一版本） | [gytv-tv-T2.4.27.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.27/gytv-tv-T2.4.27.apk) | 主页顶部栏图标/按钮与字体整体放大：品牌图标 19→26dp（glyph 27→40dp）、GYTV 13→17sp；导航标签 12→15sp 圆点 2.5→3.5dp；搜索/刷新/设置/账号按钮 36→46dp、图标 40/29/25/25→50/46/44/44dp、时钟 13→16sp；首页/分区/海报/继续观看文字字号 +1~3sp；收紧标题与网格间距保持两行海报墙标题完整；仅 TV 端，手机端 V1.5.37、服务端 v2.3.8 未动；固定发布签名 `CN=GYTV TV` |
| T2.4.26（上一版本） | [gytv-tv-T2.4.26.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.26/gytv-tv-T2.4.26.apk) | 海报焦点改为仅海报图轻微放大 1.04x（网格 poster_wrap / 继续观看 card_frame），片名/评分文字保持原尺寸无裁切；切换栏目/重绘/复用卡片彻底复位缩放（clearCardFocus + resetGridVisuals + resetRecordVisuals + 适配器每次绑定 resetCardVisual），修复旧海报放大不恢复；仅 TV 端，手机端 V1.5.37、服务端 v2.3.8 未动；固定发布签名 `CN=GYTV TV` |
| T2.4.25（上一版本） | [gytv-tv-T2.4.25.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.25/gytv-tv-T2.4.25.apk) | 电视端统一极简深空风格：全部 43 个 drawable 去除径向渐变/多层高光/毛玻璃（根治气泡模块居中小方块，集数/分组/倍速/线路/搜索按钮等）；删除播放页 dock 设置按钮、首页「动漫」标签（导航 5 项）；搜索页与详情页整体重写为极简深色，详情页「继续播放/从第1集择优播放」缩小为 42dp 白底胶囊；仅 TV 端，手机端 V1.5.37、服务端 v2.3.8 未动；固定发布签名 `CN=GYTV TV` |
| T2.4.24（上一版本） | [gytv-tv-T2.4.24.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.24/gytv-tv-T2.4.24.apk) | 海报卡片统一 1.72:1 等高齐平：`iv_poster` 改 `match_parent` + `centerCrop`，适配器 `poster_wrap` 高度固定为 `round(posterW × 1.72)`，修复有的高有的低；9:16 海报上下仅微裁约 1.6%，自带文字完整；仅 TV 端，手机端同步 V1.5.37，服务端未动；固定发布签名 `CN=GYTV TV` |
| T2.4.23（上一版本） | [gytv-tv-T2.4.23.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.23/gytv-tv-T2.4.23.apk) | 去掉海报外框与内边距，只保留海报本身：`poster_wrap` 去掉 `tv_poster_frame_bg` 描边底与 1dp 留白，8dp 小圆角保留，海报按原比例铺满整列；焦点仅放大不再有白框；仅 TV 端，手机端同步 V1.5.36，服务端未动；固定发布签名 `CN=GYTV TV` |
| T2.4.22（上一版本） | [gytv-tv-T2.4.22.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.22/gytv-tv-T2.4.22.apk) | 海报自带文字完整显示：豆瓣 `s/m/l_ratio_poster` 改写为 `l` 原图（去掉 2:3 源图裁剪）；去掉大留白改 1dp 描边 + 8dp 小圆角，卡片高度按海报原比例自适应铺满、无黑边无裁切；仅 TV 端，手机端同步 V1.5.35，服务端未动；固定发布签名 `CN=GYTV TV` |
| T2.4.21（上一版本） | [gytv-tv-T2.4.21.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.21/gytv-tv-T2.4.21.apk) | 海报继续缩小：`poster_wrap` 内边距加大到左右 10dp / 上下 14dp，海报在框内再缩小一圈、留白更宽；`computePosterHeight()` 按扣除内边距后的宽度算 2:3 高度并返回含内边距的框高；仍为 fitCenter 完整显示、不做圆角裁剪；仅 TV 端，手机端同步 V1.5.34，服务端未动；固定发布签名 `CN=GYTV TV` |
| T2.4.20（上一版本） | [gytv-tv-T2.4.20.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.20/gytv-tv-T2.4.20.apk) | 海报再缩小一圈：`poster_wrap` 四周内边距留白（左右 5dp / 上下 10dp），海报在框内再内缩、四周均匀留白；取消海报 8dp 圆角裁剪（`setClipToOutline`），四角与自带文字不再被切；`computePosterHeight()` 同步扣除内边距；仅 TV 端，手机端同步 V1.5.33，服务端未动；固定发布签名 `CN=GYTV TV` |
| T2.4.19（上一版本） | [gytv-tv-T2.4.19.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.19/gytv-tv-T2.4.19.apk) | 海报完整显示：`iv_poster` 改 `fitCenter`，按原比例缩小完整显示不再裁切海报自带文字（顶部台标/底部播出信息完整可见）；评分位于卡片下方不变；仅 TV 端，手机端同步 V1.5.32，服务端未动；固定发布签名 `CN=GYTV TV` |
| T2.4.18（上一版本） | [gytv-tv-T2.4.18.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.18/gytv-tv-T2.4.18.apk) | TV 端热门电影 / 热门剧集只取豆瓣中国大陆（TV 端请求 `/api/home?limit=20&region=cn`，依赖服务端 v2.3.8 按地区筛选，排除美剧、韩剧、日剧等；热门综艺 / 今日新番不过滤）；本地首页快照升级 `home_snapshot_v2.json`（不再读取旧快照，避免升级后展示非大陆内容）；仅数据请求与快照改动，界面、详情/搜索/播放链路不变；固定发布签名 `CN=GYTV TV` |
| T2.4.17（上一版本） | [gytv-tv-T2.4.17.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.17/gytv-tv-T2.4.17.apk) | 顶栏导航随焦点自动切换栏目：首页/电影/剧集/综艺/动漫/最近播放 标签获得遥控器焦点即自动切换（无需确认，焦点留在导航可连续左右切换，点击/确认仍把焦点交给内容区）；动漫后新增「最近播放」栏目：与电影/剧集相同的 7 列 × 2 行 2:3 圆角海报墙（标题 + 「共 N 部」+ 提示语「看到哪 · 接着播」），数据来自观看记录，确认键/点击进入播放，长按弹出删除确认框，加载/删除后自动刷新，从导航下移默认聚焦第 1 张；移除顶栏用户管理图标后的圆形字母头像（`tv_avatar` 及 `tv_avatar_bg` 删除，用户管理图标保留，时钟左移补齐间距）；仅 TV 端界面改动，详情/搜索/播放页与桌面弹窗保持现状，业务逻辑与播放链路不变；固定发布签名 `CN=GYTV TV` |
| T2.4.16（上一版本） | [gytv-tv-T2.4.16.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.16/gytv-tv-T2.4.16.apk) | TV 端桌面改为 Apple TV 风格极简桌面：深空底 `#05070B` + 顶部淡光；隐藏系统状态栏并自绘时钟；顶栏 GYTV 品牌标 + 极简文字导航（首页/电影/剧集/综艺/动漫，选中白字+小圆点、焦点半透明胶囊）+ 搜索/刷新/设置/账号圆形图标按钮 + 字母头像；首页 Top Shelf 全屏封面主视觉（青绿眉标/64sp 标题/进度信息）+ 白色胶囊「继续播放」+ 圆形玻璃垃圾桶删除按钮；「继续观看」16:9 横滑卡片（2dp 细进度条，焦点白描边放大并联切 Hero 封面/标题/按钮）；四栏目 7 列 × 2 行 2:3 圆角海报墙（片名左对齐+金色评分，焦点白描边放大）；仅界面改动，详情/搜索/播放页与桌面弹窗保持现状，业务逻辑与播放链路不变；固定发布签名 `CN=GYTV TV` |
| T2.4.15（上一版本） | [gytv-tv-T2.4.15.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.15/gytv-tv-T2.4.15.apk) | 电视端桌面（主界面与桌面弹窗）取消毛玻璃/液态悬浮效果，恢复成添加毛玻璃前 T2.4.11 旧样式：首页极光背景改回 tv_main_bg，搜索胶囊/圆形按钮/Tab/登录面板/海报卡片/网格/设置·账号·OTA 等桌面弹窗全部还原旧深色样式；详情页、搜索页、播放页的液态悬浮玻璃效果保留不变；仅界面改动，业务逻辑与播放链路不变；固定发布签名 `CN=GYTV TV` |
| T2.4.14（上一版本） | [gytv-tv-T2.4.14.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.14/gytv-tv-T2.4.14.apk) | 修复播放页右上角实时网速恒为 `0KB/s`：MediaPlayer 拉流由系统媒体服务完成，UID 流量统计恒为 0；改为整机接收字节并加 /proc/net/dev 直读与 UID 兜底，无可用源时显示 `--KB/s`；仅网速统计改动，业务逻辑与播放链路不变；固定发布签名 `CN=GYTV TV` |
| T2.4.13（上一版本） | [gytv-tv-T2.4.13.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.13/gytv-tv-T2.4.13.apk) | 液态悬浮玻璃 UI：动态极光背景 + 带悬浮投影/镜面高光/流动光带/折射亮环的玻璃面板与圆角玻璃弹窗，覆盖首页/详情/搜索/播放页/设置与账号弹窗/登录/更新弹窗；仅界面改动，业务逻辑与播放链路不变；固定发布签名 `CN=GYTV TV` |
| T2.4.11 | [gytv-tv-T2.4.11.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.11/gytv-tv-T2.4.11.apk) | 起播流水线化（detail 返回即探测当前源、搜索并行）；沿用上次线路可用提前结束、不可用自动等待其它候选并回退；已知线路全失败自动补搜其它片源；补齐失败路径日志；主界面配置变化不重建防重复请求；固定发布签名 `CN=GYTV TV` |
| T2.4.10（上一版本） | [gytv-tv-T2.4.10.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.10/gytv-tv-T2.4.10.apk) | 自动下一集/选集沿用当前线路 + 最近播放/继续播放优先沿用上次线路 + 线路面板测速按钮移到右侧；含 T2.4.9 冷启动/首次切账号主界面海报黑屏优化与本地运行日志；固定发布签名 `CN=GYTV TV` |
| T2.4.8 | [gytv-tv-T2.4.8.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.8/gytv-tv-T2.4.8.apk) | 修复从热门电影/热门剧集海报进入详情页卡死、闪退及显示大段原始 JSON「乱码」：JSON 响应上限 2MB→16MB、超限不再静默截断而抛简短错误；解析异常不再携带原始响应体，错误提示统一清洗并限制显示行数；固定发布签名 `CN=GYTV TV` |
| T2.4.7 | [gytv-tv-T2.4.7.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.7/gytv-tv-T2.4.7.apk) | 公共/用户分层本地海报固化 + 首页公共数据本地快照，修复切换账号后栏目切换海报不刷新（公共海报落公共目录全账号共用，最近播放海报按用户隔离目录固化，内存位图缓存 + 会话代次防串号）；固定发布签名 `CN=GYTV TV` |
| T2.4.6 | [gytv-tv-T2.4.6.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.6/gytv-tv-T2.4.6.apk) | 最近播放海报优先从服务端持久化地址加载（解析 `cover_server`，`/api/playrecords/poster` 服务端已保存海报直接命中，失败自动回退原始 `cover`）；固定发布签名 `CN=GYTV TV` |
| T2.4.5 | [gytv-tv-T2.4.5.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.5/gytv-tv-T2.4.5.apk) | 首页「最近播放」长按海报（遥控器长按确认键约 600ms / 触屏长按）弹出确认框删除观看记录（`DELETE /api/playrecords?key=`，成功即时移除并刷新网格计数）；固定发布签名 `CN=GYTV TV` |
| T2.4.4 | [gytv-tv-T2.4.4.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.4/gytv-tv-T2.4.4.apk) | 修复首次搜索总提示“搜索失败”、第二次才能搜到：`/api/search` 聚合请求超时 15s→45s + 超时/5xx 自动重试一次 + 请求序号防串结果 + 明确错误提示；固定发布签名 `CN=GYTV TV` |
| T2.4.3 | [gytv-tv-T2.4.3.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.3/gytv-tv-T2.4.3.apk) | 修复搜索界面没有海报（结果行新增 64×96dp 海报缩略图 + 解析 `poster` 缓存加载）+ 新增与 Web 一致的「聚合」开关（默认开启：相关性过滤 + 同名同年按标题/年份/类型分组 + 播放源列表/集数统计），聚合卡片点击后按片名+年份优选播放源；固定发布签名 `CN=GYTV TV` |
| T2.4.2 | [gytv-tv-T2.4.2.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.2/gytv-tv-T2.4.2.apk) | 修复首页圆角卡片裁切海报四角（卡片内缩 6dp 留边 + 海报按内宽 2:3 计算）+ 详情页小海报框 104×156dp 改 `fitCenter` 完整显示；固定发布签名 `CN=GYTV TV` |
| T2.4.1 | [gytv-tv-T2.4.1.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.1/gytv-tv-T2.4.1.apk) | 修复搜索页不出现微信扫码投屏二维码：进入搜索页即自动显示二维码（同时监听搜索框触摸/点击/聚焦，解决 EditText 首次点击被软键盘聚焦消费不回调 OnClickListener）+ 局域网地址兜底；固定发布签名 `CN=GYTV TV` |
| T2.4.0 | [gytv-tv-T2.4.0.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.4.0/gytv-tv-T2.4.0.apk) | 同步手机端 V1.5.8~V1.5.12-beta 全部 UI 与功能：首页全新顶栏/胶囊 Tab/栏目标题行/6 列 2:3 圆角海报卡（评分徽章+进度条）、详情页模糊头图+折叠简介+圆头像演员+金色继续播放+收藏+分段选集 8 列、播放页新加载动画+横滑 HUD 实时进度条、账号管理深色弹窗重做、线路气泡改版；固定发布签名 `CN=GYTV TV` |
| T2.3.2 | [gytv-tv-T2.3.2.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.3.2/gytv-tv-T2.3.2.apk) | 设置弹窗移除「服务器」地址显示（仅保留版本/账号/海报缓存/缓冲模式与功能项）；固定发布签名 `CN=GYTV TV` |
| T2.3.1 | [gytv-tv-T2.3.1.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.3.1/gytv-tv-T2.3.1.apk) | 修复播放画面被拉伸放大：按原视频宽高比完整显示（letterbox / pillarbox），不拉伸、不裁切 |
| T2.3.0 | [gytv-tv-T2.3.0.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.3.0/gytv-tv-T2.3.0.apk) | 功能对齐手机端 V1.5.4（起播提速 / 线路气泡面板 + 全源测速 / 15 秒防呆修复 / 右上角网速 / 设置精简）+ 首页竖版圆角海报 + 搜索页微信扫码投屏输入；固定发布签名 `CN=GYTV TV` |
| T2.2.0 | [gytv-tv-T2.2.0.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.2.0/gytv-tv-T2.2.0.apk) | 首页对齐手机端（一行功能区 + 4×2 海报网格）+ 焦点放大不遮挡 + 播放择优/起播超时兜底与重试；固定发布签名 `CN=GYTV TV` |
| T2.1.0 | [gytv-tv-T2.1.0.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.1.0/gytv-tv-T2.1.0.apk) | Web 风格播放页 + 遥控器控制 + 本机账号管理 + 全局动效 |
| T2.0.0 | [gytv-tv-T2.0.0.apk](https://github.com/1240882294/GYTV-TV/releases/download/T2.0.0/gytv-tv-T2.0.0.apk) | TV 端独立 2.x 版本线 + OTA 防串端加固 |
| T1.3.1 | [gytv-tv-T1.3.1.apk](https://github.com/1240882294/GYTV-TV/releases/download/T1.3.1/gytv-tv-T1.3.1.apk) | 更早版本（固定签名）；可直接覆盖升级到 `T2.4.0` |
| v1.0.0 ~ v1.3.0 | 历史归档（旧调试签名，请勿安装） | 与手机端历史 tag 重号，已标记预发布不再参与 OTA，仅仓库留档 |

> ⚠️ 已装 `T1.3.1` / `T2.0.0` / `T2.1.0` / `T2.2.0` / `T2.3.0` / `T2.3.1` / `T2.3.2` / `T2.4.0` / `T2.4.1` / `T2.4.2` / `T2.4.3` / `T2.4.4` / `T2.4.5` / `T2.4.6` / `T2.4.7` / `T2.4.8` / `T2.4.9` / `T2.4.10` / `T2.4.11` / `T2.4.13` / `T2.4.14` / `T2.4.15` / `T2.4.16` / `T2.4.17` / `T2.4.18` / `T2.4.19` / `T2.4.20` / `T2.4.21` / `T2.4.22` / `T2.4.23` / `T2.4.24` / `T2.4.25` / `T2.4.26`（固定签名 `CN=GYTV TV`）可直接 OTA 或覆盖安装 `T2.4.27`；已装 v1.3.0 及更早（旧调试签名）的电视盒子，请先**卸载旧版**再安装 `T2.4.27`。

## 版本 T2.4.28（继续观看与最近播放显示总集数角标 + 看到第几集/观看百分比进度与进度条；已发布 GitHub Release）

- **用户反馈**：「将手机端TV端我截图中画圈的位置角标显示总集数，底部显示观看到多少集，以及观看百分比进度，在总播放记录里也这样显示」。
- **实现**（TV 端 GYTV-TV 提交 `ffa750c`，版本 `T2.4.28` / `versionCode 39`；同步手机端 V1.5.38，服务端 v2.3.8 未动）：
  - 继续观看卡片：`item_record_card.xml` 封面右上新增 `tv_card_badge`（深色半透明圆角底 + 白色 10sp 粗体，显示「全 N 集」）；`MainActivity.entryForRecord` 生成 `badge = "全 N 集"`、`meta = "看到第 N 集 · P%"`（`totalTime>0` 时带百分比）与 `progress`；`renderHome` 绑定角标，底部副标题与进度条保持。
  - 最近播放/总播放记录：`item_poster_grid.xml` 海报容器新增 `tv_poster_badge` 与底部 `poster_progress_track/fill/rest`（默认 `gone`）；`TAB_RECENT` 条目直接复用 `entryForRecord`，网格适配器每次绑定设置/隐藏角标与进度条（普通电影/剧集/综艺海报隐藏），底部显示「看到第 N 集 · P%」。
  - 版本号：`app/build.gradle` `versionCode 39` / `versionName 'T2.4.28'`；`ServerClient` 兜底版本串同步。
- **实测**（Android 5.1.1 / API 22 模拟器 + 本地 HTTPS Mock，正式签名包 234,178 字节，`CN=GYTV TV`，versionCode 39 / T2.4.28）：首页继续观看 5 张卡片显示「全 3 集 / 全 113 集 / 全 12 集 / 全 8 集 / 全 24 集」，底部「看到第 3 集 · 92%」「看到第 11 集 · 28%」等完整不截断，进度条正常；最近播放 7 列海报墙每张右上显示总集数、底部「看到第 N 集 · P%」完整显示，底部白色进度条按比例填充；电影/剧集/综艺普通海报不显示角标与进度条；更新弹窗当前版本 T2.4.28；Release 资产安装后复测通过；logcat 无 FATAL；截图 `/workspace/APK/gytv-tv-T2.4.28-首页继续观看-总集数角标与观看进度.png`、`/workspace/APK/gytv-tv-T2.4.28-最近播放-总集数角标与观看进度.png`。
- **版本与发布**：`T2.4.28`（`versionCode 39`，tag `T2.4.28`，提交 `ffa750c`）已推送 main / tag 并发布 Release（Actions main `51897032827`、tag `51897032836` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.28.apk` 234,187 字节 / SHA256 `1d5719fa053d189d5df5a12241fc20a92a9a7d8bf0554ed925fb9eb3182a4429`；本地正式签名构建 234,178 字节，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt` 校验包名 `com.gytv.tv`、versionCode 39、versionName `T2.4.28`；快照 `/workspace/rollback/T2.4.28-official/`，回滚标签 `rollback-T2.4.27-official`（→ `87c0e09`）已推送。手机端同步 V1.5.38。

## 版本 T2.4.27（主页顶部栏图标/按钮与字体整体放大：品牌图标、5 个导航标签、搜索/刷新/设置/账号按钮、时钟及海报/继续观看文字；已发布 GitHub Release）

- **需求**：用户反馈（附电视实拍图）「将主页最上面的图标、首页、电影、剧集、综艺、最近播放，以及最上面 dock 栏的功能按键图标放大一点。包括字体也稍微大一点，太小了」。
- **实现**（仅 TV 端 GYTV-TV，提交 `bdf6eba`，版本 `T2.4.27` / `versionCode 38`；手机端 V1.5.37、服务端 v2.3.8 未动）：
  - **顶部栏品牌区**（`activity_main.xml`）：`tv_brand_mark_bg` 底框 19→26dp，`brand_glyph` 27→40dp（图标可见尺寸约 16→23dp）；GYTV 文字 13→17sp；强调圆点 3.5→4.5dp。
  - **5 个导航标签**：文字 12→15sp，内边距 8/5/8/1→10/6/10/2dp，选中圆点 2.5→3.5dp、上边距 3→4dp。
  - **右侧功能按键**：`btn_search` / `btn_refresh` / `btn_settings` / `btn_users` 36→46dp；图标视图 `iv_search_glyph` 40→50dp、`iv_refresh_glyph` 29→46dp、`iv_settings_glyph` 25→44dp、`iv_users_glyph` 25→44dp；时钟 13→16sp，顶部栏内边距 14/4→12/2dp。
  - **首页/分区文字**：hero 眉题 11→13sp、元信息 12→14sp、「继续播放」13→15sp、集数 12→14sp；「继续观看」标题 14→17sp、副标题 10→12sp；分区数量/提示 10→12sp、空态 13→15sp；海报卡标题 11→12sp、评分 9→10sp、元信息 9→10sp；继续观看卡片标题 11→13sp、副标题 9→10sp。
  - **布局补偿**（放大字号后保持两行海报墙完整）：分区标题上边距 20→4dp、网格上边距 10→4dp、`verticalSpacing` 6→3dp、Grid paddingTop/Bottom 2→0dp、海报卡上下内边距 3→2dp、标题上边距 5→4dp。
- **实测**（Android 5.1.1 / API 22 模拟器 + 本地 HTTPS Mock，正式签名包 233,366 字节，固定签名 `CN=GYTV TV`，versionCode 38 / T2.4.27）：首页顶部栏 GYTV 图标/导航 5 标签/右侧 4 个图标/时钟明显放大且不重叠；首页「继续观看」卡片标题与副标题可读；电影栏目两行海报与下方片名/评分完整显示、底部不裁切；最近播放页标签选中样式与海报标题正常；logcat 无 FATAL；Release 资产安装后复测首页、电影栏目、最近播放通过；截图 `/workspace/APK/gytv-tv-T2.4.27-首页顶部图标字体放大.png`、`gytv-tv-T2.4.27-电影栏目两行完整.png`、`gytv-tv-T2.4.27-最近播放页.png`。
- **版本与发布**：`T2.4.27`（`versionCode 38`，tag `T2.4.27`，提交 `bdf6eba`）已推送 main / tag 并发布 Release（Actions main `51785437345`、tag `51785437173` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.27.apk` 233,367 字节 / SHA256 `db280f0ee35920826a7a59be92d4e242bb94bcaf546d6f94acddcac5814e628f`；本地正式签名构建 233,366 字节，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt` 校验包名 `com.gytv.tv`、versionCode 38、versionName `T2.4.27`；快照 `/workspace/rollback/T2.4.27-official/`，回滚标签 `rollback-T2.4.26-official`（→ `774a46a`）已推送。

## 版本 T2.4.26（主界面海报焦点仅放大海报图 1.04x，片名/评分不裁切；切换栏目/重绘/复用彻底复位，修复旧海报放大不恢复；已发布 GitHub Release）

- **需求/问题**：用户反馈「电视端在主界面打开之后，选中的海报会有略微放大，放大之后字体会出现裁切。有时候切换海报放大后会出现海报不会自动缩小，我已经切换了界面，那个海报还是放大的效果」（附电视实拍图）。
- **根因**：① 旧 `TvAnim.applyFocusVisual` 对整个海报卡片（海报 + 下方片名/评分）整体缩放 1.08x，文字随整卡放大并超出卡片/行列边界被裁切；② `MainActivity.renderActiveTab` 直接 `scaledCard = null` 未复位旧卡缩放，`PosterGridAdapter.getView` 复用 `convertView` 时不复位 `scaleX/scaleY/translationZ/selected`，GridView 重绘、数据刷新或切换栏目时旧视图保留放大状态；③ 首页「继续观看」卡片同样整卡缩放 1.05x（叠加 `pressScale` 1.08 回弹），也会文字裁切/残留。
- **实现**（仅 TV 端 GYTV-TV，提交 `94c8bae`，版本 `T2.4.26` / `versionCode 37`；手机端 V1.5.37、服务端 v2.3.8 未动）：
  - `TvAnim`：新增 `applyCardImageFocus(image, focused)`（只对海报图容器做 1.04x 轻微放大 / 失焦恢复，4% 放大完全落在卡片自身 3dp/6dp 内边距内，不溢出相邻卡片、不裁切海报自带文字，标题/评分不缩放）与 `resetCardVisual(card, imageId)`（取消动画并复位卡片 scale/translationZ/selected 及海报缩放）。
  - `MainActivity` 网格：`applyCardFocus/clearCardFocus` 改只放大 `poster_wrap`；新增 `resetGridVisuals` 兜底复位网格所有子卡片，`resetRecordVisuals` 复位继续观看卡片；`selectTab` 切换前先 `clearCardFocus()` + `resetRecordVisuals()`；`renderActiveTab` 重绘前先 `clearCardFocus()`，重绘后若网格仍持有焦点则重新给当前选中项套用放大；`PosterGridAdapter.getView` 每次绑定先 `TvAnim.resetCardVisual(card, R.id.poster_wrap)`。
  - 继续观看卡片：`OnFocusChange` 仅放大 `card_frame`（保留白描边选中态），移除整卡 `pressScale`。
  - 版本 `T2.4.26`（`app/build.gradle` `versionCode 37` / `versionName 'T2.4.26'`；`ServerClient` 兜底版本串同步）。
- **实测**（Android 5.1.1 / API 22 模拟器 + 本地 HTTPS Mock，正式签名包 233,361 字节，固定签名 `CN=GYTV TV`，versionCode 37 / T2.4.26）：电影栏目焦点海报仅海报图轻微放大，片名/评分与其它卡片同字号同基线、完整无裁切；焦点右移旧海报恢复原大小、新海报仅图片放大；网格聚焦时回导航自动切首页，继续观看卡片全部恢复无残留；切回电影栏目仅当前选中海报图片放大、旧卡片无残留，反复切换正常；首页继续观看卡片聚焦仅封面图放大并保留白描边、片名/进度无缩放无裁切；logcat 无 FATAL；Release 资产安装后复测电影页焦点效果、右移恢复、切换栏目无残留通过；截图 `/workspace/APK/gytv-tv-T2.4.26-*.png`（电影页仅海报放大标题完整、焦点右移旧海报恢复、切换栏目无残留放大、首页继续观看仅封面放大）。
- **版本与发布**：`T2.4.26`（`versionCode 37`，tag `T2.4.26`，提交 `94c8bae`）已推送 main / tag 并发布 Release（Actions main `51783987127`、tag `51783987659` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.26.apk` 233,357 字节 / SHA256 `8d2c2b651a83e1487d815f2aec7ed1fa9fcc4de910d7347e65f2665567c2fda0`；本地正式签名构建 233,361 字节，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt` 校验包名 `com.gytv.tv`、versionCode 37、versionName `T2.4.26`；快照 `/workspace/rollback/T2.4.26-official/`，回滚标签 `rollback-T2.4.25-official`（→ `423f085`）已推送。

## 版本 T2.4.25（TV 端统一极简深空风格：去毛玻璃/液态玻璃，根治气泡小方块；删播放页设置按钮、首页动漫标签；搜索/详情页极简化并缩小主播放按钮；已发布 GitHub Release）

- **需求**：用户反馈（附 4 张截图）——①「电视端所有像这种气泡模块中间都会有一个小方块，包括集数以及各大子菜单上面都有」；②「电视端播放界面后面这个底部 dock 栏的设置按钮给删除掉」；③「电视端主页最上面的首页/电影/剧集/综艺后面那个动漫给删除掉」；④「将搜索界面换成和主页一样的极简风格」；⑤「从海报进入详情介绍界面，这个从第1集择优播放按钮太大了，给它缩小；另外这个界面也换成和主页一样的极简风格，不要使用现在的这种类似毛玻璃的风格」。
- **根因**：T2.4.15 起桌面已改极简，但详情页/搜索页/播放页及大量气泡 drawable 仍是液态玻璃/毛玻璃方案：多层 `type="radial"` 径向渐变高光 + 半透明描边叠加，在部分电视 GPU（及模拟器软渲染）上出现居中小方块/内块渲染异常；播放页底部 dock 仍保留设置按钮；详情页主按钮 `match_parent` 撑满整行且偏大。
- **实现**（仅 TV 端 GYTV-TV，提交 `29ccbe0`，版本 `T2.4.25` / `versionCode 36`；手机端 V1.5.37、服务端 v2.3.8 未动）：
  - **drawable 全面重写（43 个）**：`tv_home_bg` / `tv_liquid_bg` / `tv_main_bg` / `tv_detail_hero_fallback` 改纯色深空（仅线性渐变）；`input_bg` / `btn_ghost_bg` / `card_bg` / `tv_account_row_*` / `tv_route_bubble_bg` / `tv_player_pill_bg` / `tv_player_ep_bg` / `tv_player_row_bg` / `tv_search_pill_bg` / `tv_detail_ep_bg` / `tv_detail_tab_bg` 等全部改为纯色 selector（常态深底 `#121B26` + `#20303F` 1dp 描边，聚焦白描边，选中反白底 `#F2FFFFFF`）；新增 `tv_detail_chip_bg`（详情聚合按钮）、`tv_search_result_bg`（搜索结果行）、`res/color/tv_pill_text`（选中反白黑字状态色）；`res/drawable` 下 `type="radial"` 计数 0。
  - **`styles.xml`**：`AppTheme` 的 `windowBackground` 改 `@drawable/tv_home_bg`。
  - **`activity_player.xml` / `PlayerActivity.java`**：删除底部 dock 的 `btn_settings`（TvGlyphView）及其字段、图标、点击监听、焦点链（`btn_source` 自环）与放大动画；删除 `LiquidBackdropDrawable.apply` 与 dock / panel_sheet / top_bar 三处 `LiquidGlass.apply`，改为极简深色 dock / 面板 / 顶部栏；选集 `EpisodeAdapter`、线路 `RouteBubbleAdapter`（当前线路名改金色 `#F5C451`）、倍速 chips、`rebuildEpisodePanels` 分组 chip 全部去除 `LiquidGlass`，改用 `tv_pill_text` 状态色并在选中时 `setSelected(true)` 反白。
  - **`activity_main.xml` / `MainActivity.java`**：删除 `nav_bangumi`（动漫）标签，导航改 5 项（首页/电影/剧集/综艺/最近播放）；`TAB_BANGUMI = 4` 删除，`TAB_RECENT` 5→4，`navButtons`、`tabName`、`updateSectionHeader`、`renderActiveTab` 同步清理动漫分支。
  - **`activity_search.xml`（整体重写）/ `item_search_result.xml` / `SearchActivity.java`**：深空底 + 顶部「— 搜索」标题行；纯色 46dp 输入框、白底黑字「搜索」主按钮、深底「返回」次级按钮、白底黑字「聚合：开/关」；结果列表纯色分隔行（`tv_search_result_bg`），二维码卡片纯色（`qr_card_bg`）；`SearchActivity` 删除 `LiquidBackdropDrawable.apply` 及 `LiquidGlass.apply`（返回/输入框/搜索/聚合 4 处）。
  - **`activity_detail.xml`（整体重写）/ `DetailActivity.java`**：深空底；删除 `BlurBackdropView` 毛玻璃 hero 与 `tv_detail_hero_scrim` 遮罩，海报纸质角标按钮 + 小海报（104×156dp，`tv_detail_poster_frame`）直接呈现；主按钮 `btn_play_main` 改 `wrap_content`、42dp 高、左右 20dp、15sp、白底黑字胶囊（`tv_detail_btn_gold_bg`，聚焦绿环），`btn_restart` / `btn_favorite` 42dp 高深底次级按钮（`tv_detail_btn_dark_bg`）；删除 `heroBackdrop` / `lastBackdropUrl` / `Bitmap` 及全部 `LiquidGlass.apply`；剧集 tab、选集单元格、聚合按钮、收藏按钮改用纯色 selector / 状态色，选中反白黑字；短评卡片 `tv_detail_card_bg`。
  - 版本 `T2.4.25`（`app/build.gradle` `versionCode 36` / `versionName 'T2.4.25'`；`ServerClient` 兜底版本串同步）；未引用的 `BlurBackdropView` / `LiquidGlass*` / `LiquidBackdropDrawable` / `LiquidGlassDrawable` 类文件保留但 TV 端已无任何调用。
- **实测**（Android 5.1.1 / API 22 模拟器 + 本地 HTTPS Mock，正式签名包 233,028 字节，固定签名 `CN=GYTV TV`，versionCode 36 / T2.4.25）：
  - 首页：顶部仅「首页 / 电影 / 剧集 / 综艺 / 最近播放」5 项，无「动漫」；极简深空背景、主推卡片与「继续观看」正常；
  - 搜索页：深色极简，无毛玻璃/小方块；二维码面板纯色、点击关闭正常；搜索 `test` 有结果列表（15 条），关闭聚合后 10 条列表纯色分隔行正常；
  - 详情页：无毛玻璃 hero，小海报/标题/演职员/短评卡片正常；「继续播放」为紧凑白底胶囊（42dp，非撑满），「从头播放」「收藏」深底 42dp；选集 tab / 单元格选中反白黑字，无小方块；
  - 播放页：底部 dock 无设置按钮（播放/暂停、上/下一集、音量、时间、1.0x、选集·3、线路）；播放设置面板（倍速 chips）、换源面板（当前源金框、速度绿色）正常，无毛玻璃/小方块；加载遮罩纯色正常；
  - logcat 无 FATAL；Release 资产安装后复测首页（无动漫）/ 搜索页 / 详情页通过；截图 `/workspace/APK/gytv-tv-T2.4.25-*.png`（首页无动漫标签、搜索页极简、详情页极简缩按钮、播放页dock无设置、播放设置面板、选集气泡无方块、换源线路面板）。
- **版本与发布**：`T2.4.25`（`versionCode 36`，tag `T2.4.25`，提交 `29ccbe0`）已推送 main / tag 并发布 Release（Actions main `51782242037`、tag `51782241953` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.25.apk` 233,023 字节 / SHA256 `255f500ec0dbb7fa7ac1d620d42b4b663fd491d618a556241d85ee346e93fd1e`；本地正式签名构建 233,028 字节，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt` 校验包名 `com.gytv.tv`、versionCode 36、versionName `T2.4.25`；快照 `/workspace/rollback/T2.4.25-official/`，回滚标签 `rollback-T2.4.24-official`（→ `071387c`）已推送。

## 版本 T2.4.24（海报卡片统一 1.72:1 比例，整墙等高齐平；已发布 GitHub Release）

- **需求/问题**：用户反馈「为什么有的海报高有的低，修复一下，手机TV端」（附首页截图）——T2.4.23 去掉边框后海报按原图比例自适应高度，线上剧集原图多为 9:16（约 1.78），电影/综艺多为 1.4~1.5，混排导致同一排卡片高矮不一。
- **实现**（仅 TV 端 GYTV-TV，提交 `37df11f`，版本 `T2.4.24` / `versionCode 36`；手机端同步 V1.5.37，服务端 v2.3.8 未动）：
  - `item_poster_grid.xml`：`iv_poster` 改为 `layout_height="match_parent"` + `scaleType="centerCrop"`（去掉 `adjustViewBounds`）；
  - `MainActivity` 网格适配器：`posterInnerH` 改为 `Math.round(posterW * 1.72)`，并把 `poster_wrap` 高度固定为该值；`ivPoster` 保留 8dp 圆角 `OutlineProvider` + `setClipToOutline(true)`；
  - `ImageLoader`：透明占位 `PLACEHOLDER` 固有尺寸同步 1080×1858；
  - 海报仍取豆瓣 `/view/photo/l/` 原图（`PosterCache.uncropPosterUrl`）；焦点反馈仍为 `TvAnim.applyFocusVisual` 轻微放大 1.05x、选中无白框；
  - 版本 `T2.4.24`（`app/build.gradle` `versionCode 36` / `versionName 'T2.4.24'`；`ServerClient` 兜底版本串同步）。
- **实测**（Android 5.1.1 / API 22 模拟器 + 本地 HTTPS Mock 放置 9:16 / 1.5 / 1.48 / 1.4 / 1.57 真实豆瓣原图，正式签名包 249,199 字节 / SHA256 `1d326cd9ca3de441f74b955f62f57939a18c47b48199e7e06dcebc79d07ad9f6`，固定签名 `CN=GYTV TV`，versionCode 36 / T2.4.24）：电影页 15 项 7 列×2 行卡片完全等高齐平、无边框；《紫色大丽花》顶部「优酷出品」、底部「今日开播 优酷 酷喵TV」及出品方小字完整，放大无白线；遥控左右移动焦点仅放大、无白框、不遮挡相邻卡片；首页正常；logcat 无 FATAL；Release 资产安装后复测电影页等高通过；截图 `/workspace/APK/gytv-tv-T2.4.24-*.png`。
- **版本与发布**：`T2.4.24`（`versionCode 36`，tag `T2.4.24`，提交 `37df11f`）已推送 main / tag 并发布 Release（Actions main `51765508657`、tag `51765508079` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.24.apk` 249,190 字节 / SHA256 `8ba242fa19a9ffa2b0a227746bcf2938115a6476d6d2443fdada8ee0a94b181a`；本地正式签名构建 249,199 字节 / `1d326cd9ca3de441f74b955f62f57939a18c47b48199e7e06dcebc79d07ad9f6`，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt` 校验包名 `com.gytv.tv`、versionCode 36、versionName `T2.4.24`；快照 `/workspace/rollback/T2.4.24-official/`，回滚标签 `rollback-T2.4.23-official`（→ `c67f43f`）已推送。手机端同步 V1.5.37。说明：统一等高后较宽的 3:2 / 4:5 海报左右裁 8%~11%，9:16 海报仅上下微裁约 1.6%。

## 版本 T2.4.23（去掉海报外框与内边距，只保留海报本身；已发布 GitHub Release）

- **需求/问题**：用户反馈「手机端和电视端直接去掉外面的边框，只保留海报。」——T2.4.22 虽已做到海报自带文字完整、无大黑边，但海报外层仍有 `tv_poster_frame_bg` 的 1dp 描边 + 深色底与 1dp 内边距，用户希望外框彻底去掉。
- **实现**（仅 TV 端 GYTV-TV，提交 `65aea0b`，版本 `T2.4.23` / `versionCode 35`；手机端同步 V1.5.36，服务端 v2.3.8 未动）：
  - `item_poster_grid.xml`：`poster_wrap` 移除 `android:background="@drawable/tv_poster_frame_bg"` 与四周 1dp 内边距，宽度铺满整列；
  - 网格适配器：`posterW` 改为 `colW - dp(6)`（不再额外扣 2dp 边框），`ivPoster` 保留 8dp 圆角 `OutlineProvider` 轻微收角，高度由 `adjustViewBounds` 跟随海报原始比例；
  - 焦点反馈由 `TvAnim.applyFocusVisual` 的轻微放大（1.05x）体现，选中/聚焦不再出现白框；
  - 海报地址沿用 `PosterCache.uncropPosterUrl()` 原图（`/view/photo/l/`）；
  - 版本 `T2.4.23`（`app/build.gradle` `versionCode 35` / `versionName 'T2.4.23'`；`ServerClient` 兜底版本串同步）。
- **实测**（Android 5.1.1 / API 22 模拟器 + 本地 HTTPS Mock，正式签名包 249,191 字节 / SHA256 `6a703cc146b6c398033be140db5373b5e6647c4df60a1ea94dac28baef813a02`，固定签名 `CN=GYTV TV`，versionCode 35 / T2.4.23）：电影页 15 项 7 列 2 行海报铺满整列、四边无白描边/黑边；局部放大检查边缘无白线；《紫色大丽花》顶部「优酷出品」、底部「今日开播 优酷 酷喵TV」等自带文字仍完整；遥控器左右移动焦点时选中项仅放大、无白框，不遮挡相邻海报文字；首页正常；logcat 无 FATAL；Release 资产安装后复测电影页无框铺满通过；截图 `/workspace/APK/gytv-tv-T2.4.23-海报无外框.png`、`/workspace/APK/gytv-tv-T2.4.23-焦点选中放大无边框.png`、`/workspace/APK/gytv-tv-T2.4.23-首页正常.png`、`/workspace/APK/gytv-tv-T2.4.23-Release资产-电影页无框铺满.png`。
- **版本与发布**：`T2.4.23`（`versionCode 35`，tag `T2.4.23`，提交 `65aea0b`）已推送 main / tag 并发布 Release（Actions main `51758519071`、tag `51758519037` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.23.apk` 249,194 字节 / SHA256 `ae17a7c2c0073558368ec74f9a03b34183d0aa4a1bef0233be57439afc1024bd`；本地正式签名构建 249,191 字节 / `6a703cc146b6c398033be140db5373b5e6647c4df60a1ea94dac28baef813a02`，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt` 校验包名 `com.gytv.tv`、versionCode 35、versionName `T2.4.23`；快照 `/workspace/rollback/T2.4.23-official/`，回滚标签 `rollback-T2.4.22-official`（→ `8730e46`）已推送。手机端同步 V1.5.36。注意：卡片高度随海报原始比例自适应（9:16 与 2:3 混排时高矮略有差异），这是完整显示且无边框的结果。

## 版本 T2.4.22（海报自带文字完整显示：豆瓣原图 + 无大黑边、按原比例自适应铺满；已发布 GitHub Release）

- **需求/问题**：用户反馈「为什么你的黑边越来越多啊我说的是海报有字体遮挡，不是单纯的让海报整体缩小，而是让字体可以完全展示出来。且海报与边框不要留那么多黑边。手机和电视」。
- **根因**：服务端下发的海报地址是豆瓣 `s/m/l_ratio_poster`，是豆瓣的 2:3 裁剪变体；实测同一张《紫色大丽花》海报 `l_ratio_poster` 为 1080x1619，原图 `/view/photo/l/` 为 1080x1920（9:16），顶部「优酷出品」、底部「今日开播 / 优酷 / 酷喵TV / 出品方」等自带文字在源图里已被裁掉，客户端 `fitCenter`/缩小都无法显示完整；此前不断加大内边距反而让黑边越来越多。
- **实现**（仅 TV 端 GYTV-TV，提交 `b4d62d6`，版本 `T2.4.22` / `versionCode 34`；手机端同步 V1.5.35，服务端 v2.3.8 未动）：
  - `PosterCache.normalizeUrl()` 新增 `uncropPosterUrl()`：将 `s/m/l_ratio_poster` 统一替换为 `l`（`/view/photo/l/...` 原图，保留原始比例）；明文与 `image-proxy?url=` 的 `%2F` 编码地址均可命中，无需改动服务端；
  - `item_poster_grid.xml`：去掉左右 10dp / 上下 14dp 大留白，改为 1dp 描边留白；`poster_wrap` 高度 `wrap_content`，`iv_poster` 高度 `wrap_content` + `adjustViewBounds` + `fitCenter`，卡片高度跟随海报原始比例，宽度铺满、无裁切无黑边；
  - `tv_poster_frame_bg.xml` 圆角 9dp→8dp；`PosterGridAdapter` 恢复 `ivPoster` 8dp 圆角 `OutlineProvider` + `setClipToOutline(true)` 轻微收边；`computePosterHeight()` 不再使用（保留未删），请求尺寸按海报宽 1.7 倍估算；
  - `ImageLoader`：加载中给透明占位画笔（1080x1700），避免自适应高度先塌成 0；
  - 版本 `T2.4.22`（`app/build.gradle` `versionCode 34` / `versionName 'T2.4.22'`；`ServerClient` 兜底版本串同步）。
- **实测**（Android 5.1.1 / API 22 模拟器 + 本地 HTTPS Mock，正式签名包 249,266 字节 / SHA256 `b3e6a9b7c824b8eadba0405157e648137069e7bce07fa75e247d4dc9f94b0cf7`，固定签名 `CN=GYTV TV`，versionCode 34 / T2.4.22）：Mock 临时替换真实豆瓣原图验证；启动更新弹窗显示当前版本 T2.4.22；电影页 15 项 7 列 2 行海报铺满卡片、仅 1dp 边框、无大黑边，紫色大丽花顶部「优酷出品」/底部「今日开播 优酷 酷喵TV」及出品方小字完整可见，云初令角标与底部文字完整，卡片高度随比例自适应；logcat 无 FATAL；Release 资产安装后复测通过；截图 `/workspace/APK/gytv-tv-T2.4.22-海报原图完整显示.png`。
- **版本与发布**：`T2.4.22`（`versionCode 34`，tag `T2.4.22`，提交 `b4d62d6`）已推送 main / tag 并发布 Release（Actions main `51755191825`、tag `51755191987` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.22.apk` 249,263 字节 / SHA256 `dc7a42d83096a24f06c528008bb0a01034d7c2da692d2a3844f2ef5c0f0dcf08`；本地正式签名构建 249,266 字节，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt` 校验包名 `com.gytv.tv`、versionCode 34、versionName `T2.4.22`；快照 `/workspace/rollback/T2.4.22-official/`，回滚标签 `rollback-T2.4.21-official`（→ `80ab5ee`）已推送。手机端同步 V1.5.35。注意：卡片高度随海报原始比例自适应（9:16 与 2:3 混排时高矮略有差异），这是完整显示且无黑边的结果。

## 版本 T2.4.21（海报继续缩小：左右 10dp / 上下 14dp 留白；已发布 GitHub Release）

- **需求/问题**：用户反馈「继续缩小，依旧有遮挡。手机电视。」——T2.4.20 的左右 5dp / 上下 10dp 内边距留白不够，海报在框内仍偏大、贴边，要求继续缩小。
- **实现**（仅 TV 端 GYTV-TV，提交 `08cfd16`，版本 `T2.4.21` / `versionCode 33`；手机端同步 V1.5.34，服务端 v2.3.8 未动）：
  - `item_poster_grid.xml`：`poster_wrap` 内边距由左右 5dp / 上下 10dp 加大到左右 10dp / 上下 14dp，海报在卡片框内再缩小一圈、四周留白更宽；
  - `MainActivity.computePosterHeight()`：海报可用宽度扣除左右内边距 `dp(20)` 后再算 2:3 高度；返回值改为海报框高度（含上下内边距 `dp(28)`），高度钳制时同步扣除 `dp(28)`，7 列 2 行仍完整进屏；
  - `MainActivity.PosterGridAdapter`：`ImageLoader` 请求尺寸同步为扣除内边距后的海报宽高；仍为 `fitCenter` 完整显示、不做圆角裁剪（框圆角背景与选中/聚焦白描边保留）；
  - 版本 `T2.4.21`（`app/build.gradle` `versionCode 33` / `versionName 'T2.4.21'`；`ServerClient` 兜底版本串同步）。
- **实测**（Android 5.1.1 / API 22 模拟器 + 本地 HTTPS Mock，正式签名包 248,984 字节 / SHA256 `8e9641179786673db6592652233acb7775a1a93ce6faad5ff02cdc1ba09b7a0c`，固定签名 `CN=GYTV TV`，versionCode 33 / T2.4.21）：启动更新弹窗显示当前版本 `T2.4.21`；电影页 15 项 7 列 2 行海报较 T2.4.20 明显缩小、框内四周留白、完整无裁切，标题/评分正常；logcat 无 FATAL；Release 资产安装后复测通过；截图 `/workspace/APK/gytv-tv-T2.4.21-海报继续缩小.png`。
- **版本与发布**：`T2.4.21`（`versionCode 33`，tag `T2.4.21`，提交 `08cfd16`）已推送 main / tag 并发布 Release（Actions main `51749429048`、tag `51749429491` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.21.apk` 248,987 字节 / SHA256 `0e4c13c2579eb49c185d9aa59844df5874745a4d97330d61f00fd9769c7a23cc`；本地正式签名构建 248,984 字节 / `8e964117…7a0c`，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt` 校验包名 `com.gytv.tv`、versionCode 33、versionName `T2.4.21`；快照 `/workspace/rollback/T2.4.21-official/`，回滚标签 `rollback-T2.4.20-official`（→ `56c3e84`）已推送。手机端同步 V1.5.34。

## 版本 T2.4.20（海报再缩小一圈：四周留白 + 取消圆角裁剪，四角与自带文字不再被切；已发布 GitHub Release）

- **需求/问题**：用户反馈「再小一点还是有点遮挡」（手机端与电视端）。T2.4.19 虽已改 `fitCenter`，但 `PosterGridAdapter.getView` 仍给 `ivPoster` 设置 8dp 圆角 `OutlineProvider` 并 `setClipToOutline(true)`；`computePosterHeight()` 按 2:3 计算的高度让海报刚好贴满框，8dp 圆角直接切入海报四角，贴角的自带文字被裁；海报无内缩，视觉上仍显大。
- **实现**（仅 TV 端 GYTV-TV，提交 `6d610c1`，版本 `T2.4.20` / `versionCode 32`；手机端同步 V1.5.33，服务端 v2.3.8 未动）：
  - `item_poster_grid.xml`：`poster_wrap` 增加内边距（左右 5dp / 上下 10dp），海报在框内再内缩一圈，四周均匀留白（上下约 10dp、左右约 4~5dp）；
  - `MainActivity.PosterGridAdapter`：移除 `ivPoster` 的 8dp 圆角 `OutlineProvider` 与 `setClipToOutline(true)`，不再裁剪海报四角；`poster_wrap` 圆角背景与选中/聚焦白描边保留；
  - `MainActivity.computePosterHeight()`：`maxH` 计算扣除上下内边距（`dp(20)`），保证 7 列 2 行仍完整进屏；
  - 版本 `T2.4.20`（`app/build.gradle` `versionCode 32` / `versionName 'T2.4.20'`；`ServerClient` 兜底版本串同步）。
- **实测**（Android 5.1.1 / API 22 模拟器 + 本地 HTTPS Mock，正式签名包 248,993 字节 / SHA256 `38c5cda019b989f2725544a2b97821178c893e2d6d84c43e1dbc7b530c5c775a`，固定签名 `CN=GYTV TV`，versionCode 32 / T2.4.20）：启动更新弹窗显示当前版本 `T2.4.20`；电影页 15 项 7 列 2 行海报四周留白、完整显示，四角无裁切，标题/评分/年份正常；logcat 无 FATAL；Release 资产安装后复测通过；截图 `/workspace/APK/gytv-tv-T2.4.20-海报再缩小.png`。
- **版本与发布**：`T2.4.20`（`versionCode 32`，tag `T2.4.20`，提交 `6d610c1`）已推送 main / tag 并发布 Release（Actions main `51746500040`、tag `51746500397` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.20.apk` 248,994 字节 / SHA256 `1b615634658e0d0a5244ac9449c82810bbb51a6c83a1b5fc258921e95271ae3c`；本地正式签名构建 248,993 字节 / `38c5cda0…775a`，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt` 校验包名 `com.gytv.tv`、versionCode 32、versionName `T2.4.20`；快照 `/workspace/rollback/T2.4.20-official/`，回滚标签 `rollback-T2.4.19-official`（→ `8ac3866`）已推送。手机端同步 V1.5.33。

## 版本 T2.4.19（海报完整显示：fitCenter 不裁切海报自带文字；已发布 GitHub Release）

- **需求/问题（截图）**：手机端和电视端海报缩小/被裁切，海报自带的部分文字被遮挡；TV 端根因是 `item_poster_grid.xml` 的 `iv_poster` 使用 `centerCrop`，而 `computePosterHeight()` 为让 2 行 7 列塞进 960×540 会把海报框高度钳制到 `maxH`（比例约 1.41，小于 2:3 的 1.5），`centerCrop` 会上下各裁掉一截，导致海报顶部台标/底部播出信息等自带文字被裁。
- **实现**（仅 TV 端 GYTV-TV，提交 `e41ac9c`，版本 `T2.4.19` / `versionCode 31`；手机端同步 V1.5.32，服务端 v2.3.8 未动）：
  - `item_poster_grid.xml`：`iv_poster` 由 `centerCrop` 改为 `fitCenter`，海报在框内按原比例缩小完整显示（上下不裁切；框被钳制时左右留极窄暗边，底色为 `poster_wrap` 的 `#0C1018`）；
  - 评分本就在卡片下方（`tv_poster_rating`，非浮层），无需调整；`computePosterHeight()` 注释同步说明；
  - 版本 `T2.4.19`（`app/build.gradle` `versionCode 31` / `versionName 'T2.4.19'`；`ServerClient` 兜底版本串同步）。
- **实测**（Android 5.1.1 / API 22 模拟器 + 本地 HTTPS Mock，正式签名包 249,097 字节 / SHA256 `27f1e78b44f2dd6687101f9368ab03a0c782b1d5b5dbef32c84149d1d08b3b23`，固定签名 `CN=GYTV TV`，versionCode 31 / T2.4.19）：启动日志「启动 T2.4.19」；点击「电影」栏目「渲染栏目 电影 14 项」，7 列 2 行海报墙海报完整显示、无裁切、标题/评分正常；logcat 无 FATAL；Release 资产安装后复测通过；截图 `/workspace/APK/gytv-tv-T2.4.19-海报完整显示.png`。
- **版本与发布**：`T2.4.19`（`versionCode 31`，tag `T2.4.19`，提交 `e41ac9c`）已推送 main / tag 并发布 Release（Actions main `51732383464`、tag `51732383377` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.19.apk` 249,098 字节 / SHA256 `0251954bf3e4170912fc5610f851b1ef977de2abc5ab3f7ced30905a27e44dfe`；本地正式签名构建 249,097 字节 / `27f1e78b…b3b23`，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt` 校验包名 `com.gytv.tv`、versionCode 31、versionName `T2.4.19`；快照 `/workspace/rollback/T2.4.19-official/`，回滚标签 `rollback-T2.4.18-official`（→ `2ee7dcb`）已推送。手机端同步 V1.5.32。

## 版本 T2.4.18（热门电影/热门剧集仅取豆瓣中国大陆筛选，与手机端一致；已发布 GitHub Release）

- **需求**：将电视端电影、剧集的筛选逻辑改成和手机端一样，只显示中国大陆的电影与剧集。
- **实现**（仅 TV 端请求参数与本地快照，界面、详情/搜索/播放链路与播放页不变）：
  - `HomeFeed.java`：首页请求路径由 `/api/home?limit=<n>` 改为 `/api/home?limit=<n>&region=cn`；与服务端 v2.3.8 及手机端 V1.5.28 一致，热门电影 `hotMovies` / 热门剧集 `hotTvShows` 只取豆瓣 `card_subtitle` 地区含「中国大陆」的条目（排除美剧、韩剧、日剧等），服务端按豆瓣热度翻页补齐；热门综艺 `hotVarietyShows` / 今日新番 `bangumiToday` 不过滤；
  - 本地首页快照文件 `home_snapshot_v1.json` 升级为 `home_snapshot_v2.json`（旧快照不再读取，避免升级后先展示缓存中的非大陆条目；旧 v1 文件保留不删，不影响运行）；
  - 版本 `T2.4.18`（`app/build.gradle` `versionCode 30` / `versionName 'T2.4.18'`；`ServerClient` 兜底版本串同步）。
- **实测**：Android 5.1.1（API 22）模拟器 + 本地 HTTPS Mock，正式签名包 249,101 字节 / SHA256 `f11f636d6a9fe5d867e73dc57fefd185c51b6bde505a2619439beb28016fcece`（固定签名 `CN=GYTV TV`，versionCode 30 / T2.4.18）；日志确认 `GET /api/home?limit=20&region=cn -> 200`、`首页刷新成功 … 电影15/剧集14/综艺14/新番14`；首页 Top Shelf / 继续观看 / 顶栏正常，点击「电影」栏目 15 部 7 列 × 2 行海报墙正常，点击「剧集」栏目 14 部 7 列 × 2 行海报墙正常；冷启动（force-stop 后重启）读取 `home_snapshot_v2.json` 并刷新成功，无崩溃；截屏 `/workspace/APK/gytv-tv-T2.4.18-首页.png`、`gytv-tv-T2.4.18-电影中国大陆筛选.png`、`gytv-tv-T2.4.18-剧集中国大陆筛选.png`。
- **兼容**：服务端低于 v2.3.8 时忽略 `region` 参数，电视端仍可拉取完整榜单不报错（不会出现空白）；服务端 v2.3.8 已发布（`ghcr.io/1240882294/gytv:latest`），拉取并重启容器后筛选自动生效。
- **版本与发布**：`T2.4.18`（`versionCode 30`，tag `T2.4.18`，提交 `a45b7ad`）已推送 main / tag 并发布 Release（Actions main `51325790890`、tag `51325795369` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.18.apk` 249,095 字节 / SHA256 `8543edbd47e54de7e3040411e62d18b35303787095a4a46a18110f6cbd1cefe9`；本地正式签名构建 249,101 字节 / SHA256 `f11f636d6a9fe5d867e73dc57fefd185c51b6bde505a2619439beb28016fcece`，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt` 校验包名 `com.gytv.tv`、versionCode 30、versionName `T2.4.18`；快照 `/workspace/rollback/T2.4.18-official/`，回滚标签 `rollback-T2.4.17-official`（→ `0bc6086`）已推送。

## 版本 T2.4.17（顶栏导航焦点自动切栏目 + 新增「最近播放」栏目 + 移除顶栏头像；已发布 GitHub Release）

- **需求**：顶栏「首页 / 电影 / 剧集 / 综艺 / 动漫」标签可随光标移动自动切换（无需点击确认）；动漫后新增「最近播放」栏目，与电影/剧集一样以海报墙铺开；删除顶栏用户管理图标后面的头像。
- **实现**（仅 TV 端界面，详情/搜索/播放页与服务端不动）：
  - 导航焦点自动切换：`navButtons[i].setOnFocusChangeListener` 在非触摸模式且获得焦点、`index != activeTab` 时调用 `selectTab(index, false)`；`selectTab` 增加 `takeContentFocus` 参数，自动切换只更新 `activeTab` / 导航选中 / 内容渲染 / 淡入，不抢焦点，`gvContent.setSelection(0)` 供后续下移；点击/确认仍 `selectTab(index, true)` 把焦点交给内容区；
  - 新增 `TAB_RECENT = 5` 与 `nav_recent`（`strings.xml` `nav_recent=最近播放`，位于 `nav_bangumi` 后，同样式；`navButtons` 扩为 6 项）；`renderActiveTab` 对 `TAB_RECENT` 用 `records` 构造 7 列 × 2 行海报墙（`sectionTotal = records.size()`，片名左对齐、无评分、无 meta），`updateSectionHeader` 加「最近播放」/「看到哪 · 接着播」，`tabName` 加「最近播放」；进入时记录为空自动 `loadRecords(true)`；`loadRecords` / `deleteRecord` 回调与长按删除条件放开到 `TAB_RECENT`；
  - 从导航下移进网格默认聚焦第 1 张：`gvContent` 获焦时 `post` 中 `setSelection(0)` 再 `applyCardFocus(selected)`（避免按导航水平位置自动选中中间列），`onItemSelected` 仅在 `gvContent.isFocused()` 时应用卡片高亮；移除 `showMain` 中对导航项 `setFocusableInTouchMode(true)` 的设置；
  - 移除顶栏圆形字母头像：删除 `activity_main.xml` 的 `tv_avatar`、`MainActivity` 的 `tvAvatar` 字段/绑定/点击/缩放与 `updateAvatar()` 及调用，删除 `drawable/tv_avatar_bg.xml`（`btn_users` 用户管理保留，`tv_clock` 左间距 7→10dp）；
  - 版本 `T2.4.17`（`versionCode 29`，`app/build.gradle`、`ServerClient` 兜底版本串）。
- **实测**：Android 5.1.1（API 22）模拟器 + 本地 HTTPS Mock，正式签名包首页卡片上移到导航后连续右移，日志依次自动切换 电影/剧集/综艺/动漫/最近播放（焦点自动），左移自动切回；顶栏显示 6 个导航与搜索/刷新/设置/用户 4 图标 + 时钟（无头像）；最近播放 7 部以 7 列海报墙铺开、海报各不相同，下移聚焦第 1 张，确认键进入《三体》第 3 集播放并返回、焦点保留，长按弹出删除观看记录确认框；搜索页、设置弹窗（版本 T2.4.17）、账号弹窗、四栏目、首页 Hero 联动均正常，无崩溃；截屏 `/workspace/APK/gytv-tv-T2.4.17-极简首页.png`、`-最近播放海报墙.png`、`-设置弹窗.png`。
- **版本与发布**：`T2.4.17`（`versionCode 29`，tag `T2.4.17`，提交 `0bc6086`）已推送 main / tag 并发布 Release（Actions main `51245512844`、tag `51245512679` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.17.apk` 249,047 字节 / SHA256 `471cacb16454e13b96c7332e5f79ddac25558ed85f994057600378c757e2782d`；本地正式签名构建 249,045 字节 / SHA256 `46afd6d1cf9efd66b4d0c0985743efb6477c2a4a5e5ef8eed1f526ab0c988335`，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt2` 校验包名 `com.gytv.tv`、versionCode 29、versionName `T2.4.17`；快照 `/workspace/rollback/T2.4.17-official/`，回滚标签 `rollback-T2.4.16-official` 已推送。

## 版本 T2.4.16（Apple TV 风格极简桌面；已发布 GitHub Release）

- **需求**：用户确认 Apple TV 风格极简桌面方案（先出渲染图 `/workspace/UI方案-AppleTV极简风/01-TV首页-极简桌面.png`、`02-电影页-极简海报墙.png` 后回复「好的，按照这个」）。
- **实现**（仅 TV 端界面，详情页/搜索页/播放页/桌面弹窗保持 T2.4.15 现状）：
  - 首页桌面：深空底 `#05070B` + 顶部径向淡蓝光；隐藏系统状态栏并自绘时钟（每 30 秒刷新）；顶栏 GYTV 品牌标 + 青绿点 + 极简文字导航（首页/电影/剧集/综艺/动漫，选中白字+下方小圆点，焦点半透明胶囊 `tv_nav_bg`）+ 搜索/刷新/设置/账号圆形图标按钮（`tv_topbtn_bg`）+ 字母头像（`tv_avatar_bg`）；
  - Top Shelf 主视觉：全屏封面 + `tv_hero_scrim` / `tv_hero_scrim_top` 压暗遮罩、青绿眉标「GYTV 精选 · 第 N 集」、64sp 大标题、集数/已看百分比/源信息、白色胶囊「继续播放｜第 N 集」（`tv_pill_white_bg`）+ 圆形玻璃垃圾桶按钮（`tv_circle_glass_bg` + `TvGlyphView.ICON_TRASH`）；
  - 继续观看横向卡片（新增 `item_record_card.xml` + `tv_record_*`）：16:9 圆角封面 + 2dp 细进度条 + 片名/进度；焦点白描边 + 放大，并联动切换 Hero 封面/标题/按钮文案；焦点卡片自动滚入视野；
  - 栏目页海报墙：标题 + 「共 N 部」+ 提示语，7 列 × 2 行 2:3 圆角海报（`item_poster_grid.xml` 极简卡：片名左对齐 + 金色评分，`tv_poster_frame_bg` 提供白描边），`computePosterHeight()` 按 7 列与两行高度自适应；
  - 焦点交互：移除导航/顶栏/卡片/主按钮的 `focusableInTouchMode`（触摸单击即触发），统一焦点高亮；切换栏目后焦点交给内容区；`restoreContentFocus()` 在弹窗关闭/删除记录后恢复内容焦点；网格底行按下键停留；
  - 版本 `T2.4.16`（`versionCode 28`，`app/build.gradle`、`ServerClient` 兜底版本串）。
- **实测**：Android 5.1.1（API 22）模拟器 + 本地 HTTPS Mock，正式签名包首页/Elevated Hero 与继续观看联动、电影/剧集/综艺/动漫四栏目 7×2 海报墙（各海报图片正确区分）、顶栏触摸与遥控器焦点高亮、设置弹窗（版本 T2.4.16）、账号弹窗、删除确认弹窗（Hero 垃圾桶）、搜索页、详情页、播放页均正常，无崩溃；截屏 `/workspace/APK/gytv-tv-T2.4.16-极简首页.png`、`-极简电影海报墙.png`、`-极简设置弹窗.png`。
- **版本与发布**：`T2.4.16`（`versionCode 28`，tag `T2.4.16`，提交 `55d8c06`）已推送 main / tag 并发布 Release（Actions main `51187030213`、tag `51187030148` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.16.apk` 249,400 字节 / SHA256 `0aaa7c62acc9be1ca6396225ddb15a8bf790db3e25a78b91ec452ee69c5cb68c`；本地正式签名构建 249,404 字节 / SHA256 `958479d4acdb40c10d1f2a06a226b851f62ec911f0db32a06391940938b11b46`，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt2` 校验包名 `com.gytv.tv`、versionCode 28、versionName `T2.4.16`；快照 `/workspace/rollback/T2.4.16-official/`，回滚标签 `rollback-T2.4.15-official` 已推送。

## 版本 T2.4.15（电视端桌面取消毛玻璃效果并恢复成添加前旧样式；已发布 GitHub Release）

- **需求**：电视端桌面取消毛玻璃/液态悬浮效果，并恢复成添加毛玻璃效果之前（T2.4.11）的样式；详情/搜索/播放页的液态悬浮玻璃保持不变，仅界面改动。
- **实现**（从 T2.4.11 提交 `8470d63` 精确还原桌面相关文件）：
  - `MainActivity`：移除 `LiquidBackdropDrawable` 动态极光背景与 `applyLiquidGlass()`（搜索胶囊/圆形按钮/Tab/登录面板/主按钮不再使用 `LiquidGlass`），Tab 背景恢复 `setBackgroundResource`，网格海报不再套 `LiquidGlass`；`setContentView` 前设置窗口背景回 `R.drawable.tv_main_bg`；
  - 首页 drawable 恢复 T2.4.11：`tv_main_bg`、`tv_search_pill_bg`、`tv_icon_circle_btn_bg`、`tv_tab_bg`、`tv_tab_selected_bg`、`tv_poster_card_bg`、`tv_poster_badge_bg`、`tv_poster_progress_fill`、`tv_section_accent_bg`、`tv_section_count_bg`、`tv_dialog_btn_primary_bg`、`tv_dialog_btn_secondary_bg`、`tv_dialog_input_bg`、`tv_dialog_panel_bg`；布局 `item_poster_grid.xml`、`item_poster.xml` 恢复；
  - `styles.xml`：`AppTheme` 保留窗口背景 `tv_liquid_bg`，移除 `alertDialogTheme` 项与 `LiquidAlertDialog` 样式（设置/退出/线路/清缓存/OTA 更新弹窗恢复系统默认深色弹窗）；
  - 详情页、搜索页、播放页的 `LiquidGlass` / `LiquidBackdropDrawable` 及被其他页引用的 `tv_liquid_bg.xml` 全部保留。
- **实测**：Android 5.1.1（API 22）模拟器 + 本地 HTTPS Mock，正式签名包首页、热门网格、设置弹窗、账号弹窗均恢复旧版深色样式，详情页/播放页仍为液态悬浮玻璃；播放正常，无 FATAL（截屏 `/workspace/APK/gytv-tv-T2.4.15-桌面旧样式-首页.png`、`gytv-tv-T2.4.15-桌面旧样式-热门网格.png`、`gytv-tv-T2.4.15-桌面旧样式-设置弹窗.png`、`gytv-tv-T2.4.15-桌面旧样式-账号弹窗.png`、`gytv-tv-T2.4.15-详情页保留玻璃效果.png`）。
- **版本与发布**：`T2.4.15`（`versionCode 27`，tag `T2.4.15`，提交 `677b6b8`）已推送 main / tag 并发布 Release（Actions main `51076228199`、tag `51076228173` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.15.apk` 231,967 字节 / SHA256 `4b1a82a266444ee33a4495556853b69a926199627a9570cf122d1d900bde00ca`；本地正式签名构建 231,958 字节 / SHA256 `c0583ec810be25426d9ca6cc27d343b5606419d0f49ac400744bb7ef30e7c294`，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt2` 校验包名 `com.gytv.tv`、versionCode 27、versionName `T2.4.15`；快照 `/workspace/rollback/T2.4.15-official/`，回滚标签 `rollback-T2.4.14-official` 已推送。

## 版本 T2.4.14（修复播放页右上角实时网速恒为 0KB/s；已发布 GitHub Release）

- **问题现象**：TV 端播放页右上角实时网速一直显示 `0KB/s`，即使正在播放视频也不变化。
- **原因**：TV 端使用系统 `MediaPlayer` 播放，视频 HTTP 拉流由系统媒体服务进程完成，接收字节不计入本应用 UID 的 `TrafficStats.getUidRxBytes()`，原实现只统计本应用 UID，因此差值恒为 0。
- **修复**（`PlayerActivity`，仅网速统计改动，不改业务逻辑/播放链路/接口）：
  - 新增整机接收字节采样：优先 `TrafficStats.getTotalRxBytes()`；不可用时直读 `/proc/net/dev`（排除 `lo`）累加各网卡 `rx_bytes`；仍不可用再回退本应用 UID 统计；
  - 采样间隔改为 900ms 整数倍（`NET_SPEED_MIN_INTERVAL_MS=900`），计算 `delta * 1000 / dt` 得到 B/s 并沿用原有 `KB/s` / `MB/s` 格式化；
  - 所有统计源都不可用时显示 `--KB/s`，避免误显示 `0KB/s`。
- **实测**：Android 5.1.1（API 22）模拟器 + 本地 HTTPS Mock，正式签名包进入《三体》第 1 集播放页，播放期间制造设备网络流量后右上角显示 `7KB/s`（截屏 `/workspace/APK/gytv-tv-T2.4.14-网速显示验证截图.png`），空闲时回到 `0KB/s`；播放、选集、暂停/继续正常，无 FATAL。
- **版本与发布**：`T2.4.14`（`versionCode 26`，tag `T2.4.14`，提交 `895c3ee`）已推送 main / tag 并发布 Release（Actions main `51050972515`、tag `51050972446` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.14.apk` 239,404 字节 / SHA256 `28e723cbb56bfa817084a2986f3392bcdd10458a102c8276d19ce5df0bbb4a04`；本地正式签名构建 239,406 字节 / SHA256 `55e9fc5793a4fb348d217cc49204ed1b00f75ce0caa93063c8241340b94aca26`，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt2` 校验包名 `com.gytv.tv`、versionCode 26、versionName `T2.4.14`、minSdk 14 / targetSdk 35；快照 `/workspace/rollback/T2.4.14-official/`，回滚标签 `rollback-T2.4.13-official` 已推送。

## 版本 T2.4.13（液态悬浮玻璃 UI：动态极光背景 + 悬浮投影/镜面高光/流动光带/折射亮环；已发布 GitHub Release）

- **需求**：将 TV 端界面升级为液态毛玻璃效果，并在毛玻璃基础上增加类似液态悬浮的质感（悬浮投影、玻璃高光、流动光带、折射亮环）；先出测试版截图验收，确认后合并发布正式版。
- **实现**（含测试版 T2.4.12-beta 液态毛玻璃 + T2.4.13-beta 液态悬浮玻璃，仅界面改动，不改业务逻辑/播放链路/接口）：
  - 新增 `LiquidBackdropDrawable`：5 团极光光斑缓慢漂移呼吸的动态液态背景（40ms 共享调度，页面不可见自动停止），根布局与窗口背景改为 `tv_liquid_bg`；
  - 新增 `LiquidGlassDrawable`：自绘有厚度的多段渐变玻璃本体、顶部亮线、斜向流光带、左上镜面高光、右下主题色焦散、折射亮环；选中/聚焦/按下时亮环加粗为主题色并充入主题色雾光；
  - 新增 `LiquidGlass` / `LiquidGlassOutline`：统一入口一行代码替换任意控件背景；API 21+ 使用圆角 outline + elevation 生成贴合圆角的悬浮投影；API 14~20 由 Drawable 自绘多层柔影（保持 TV 端零第三方依赖与 Android 4.0 兼容）；卡片列表为静态玻璃保证遥控器操作流畅；
  - 页面应用：首页顶栏搜索胶囊/刷新与设置/用户圆形按钮/5 个分区 Tab/登录面板与主按钮/海报卡片与网格（遥控器焦点态加粗主题色亮环 + 雾光）；详情页返回按钮/悬浮海报框/金色主按钮/收藏胶囊/评论卡片/选集格（选中金色高亮）；搜索页输入框/搜索与聚合按钮；播放页底部 dock/顶部标题/选集面板/线路气泡；设置弹窗、账号弹窗、OTA 更新弹窗继续使用圆角玻璃面板；详情页头图底部 44% 渐隐；
  - 两轮测试版（T2.4.12-beta、T2.4.13-beta）已在 Android 5.1.1（API 22）模拟器 + 本地 HTTPS Mock 用正式签名包逐页实测并截屏：首页/热门网格/详情/设置弹窗/播放控制栏/更新弹窗显示正常，遥控器焦点高亮正常，无崩溃；截屏保留于 `/workspace/液态毛玻璃测试版-截屏/`、`/workspace/液态悬浮玻璃测试版-截屏/`。
- **版本与发布**：`T2.4.13`（`versionCode 25`，tag `T2.4.13`）已推送 main / tag 并发布 Release（Actions main `51022962912`、tag `51022962875` 均 success；Release 非草稿、非预发布，资产 `gytv-tv-T2.4.13.apk` 239,016 字节 / SHA256 `72327f10a5982372c7f7adad15739d822222d18509f4647837d0a68dcd346a2c`；本地正式签名构建 239,019 字节 / SHA256 `fc8a3aede7556b8ea5c04ed0d3b53b26c714dd8b99c12371c42c63a123b0de2a`，仅构建元数据差异）；`apksigner` 校验 `CN=GYTV TV`，`aapt2` 校验包名 `com.gytv.tv`、versionCode 25、versionName `T2.4.13`、minSdk 14 / targetSdk 35；快照 `/workspace/rollback/T2.4.13-official/`，回滚标签 `rollback-T2.4.11-official` 已推送。

## 版本 T2.4.11（起播流水线化：detail 返回即探测当前源 + 沿用线路不可用自动回退 + 全线路失败自动补搜其它片源；已发布 GitHub Release）

- **问题现象**（与手机端 V1.5.20 同源日志）：起播时 `/api/search`（最长 8s）与 `/api/playback/probe`（5s 级超时）串行等待导致起播慢；修改线路参数后沿用上一条线路无法起播时直接提示所有线路不可用；从播放页返回主界面时 `MainActivity` 连续两次 `onCreate` + `onResume` 重复请求首页/记录/更新；失败路径缺少日志。
- **实现**：
  - `RouteFinder.find`（流水线）：`/api/search?...&budgetMs=2500` 与 `/api/detail` 并行，detail 返回立即探测当前源（日志「detail就绪 第N集 立即探测当前源 source=… 并行搜索=true」）；搜索返回后新候选追加同一完成队列并发探测；沿用上次线路探测可用立即提前结束等待（「沿用上次线路可用 … 提前结束等待」），不可用继续等待其它候选并按测速择优回退（「上次线路不可用 … 继续等待其它候选」）；探测 HTTP 超时 = 线路预算 + 800ms，取消后静默被中断探测日志；`searchAllAndProbe` 同步带 `budgetMs`；
  - `PlayerActivity`：`startPlayback` 改为首帧渲染确认后才 `rememberRoute`；起播超时 / `onError` / `onPrepared start` 异常 / 初始化异常统一走 `tryNextRoute` 切备用线路；已知线路全部失败时每集自动补搜一次其它片源（`autoFallbackSearch` → `searchAllAndProbe`），有新可用线路则切换起播，否则提示「所有线路均不可用」；补齐「起播超时 / 播放失败 onError / 起播失败(onPrepared start) / 切换备用线路 / 自动补搜 / 所有线路均不可用 / 点击重试 / 首帧渲染 / 加载线路失败」日志；
  - `MainActivity`：清单增加 `configChanges` 防止旋转或从播放页返回时重建，新增 `onDestroy finishing=… changingConfigurations=…` 日志；
  - 配套服务端 v2.3.7：`/api/search` 默认 3s 总预算（到点返回 partial + 聚合缓存），`/api/playback/probe` 整体预算到点返回 `status=partial` 不判死线路。
- **实测**（Android 5.1.1 模拟器 + 本地 mock，账号 alice，正式签名 T2.4.11 包）：
  - 搜索挂起 8s：打开《三体》第 2 集沿用上次线路 gamma，detail/探测后「沿用上次线路可用 … 提前结束等待」→ 起播约 0.8s，搜索超时发生在起播之后；
  - 沿用线路探测失败（`gamma_probe_fail`）：「上次线路不可用 -> gamma … 继续等待其它候选」→ 并行搜索新增 5 候选、6 源并发探测 508ms → 按测速择优 mock 起播；
  - 从播放页返回主界面：`MainActivity onCreate` 仅 1 次、返回后 `onResume` 1 次，无重建、无重复首页/记录请求；自动下一集沿用当前线路正常。
- **版本与发布**：`T2.4.11`（`versionCode 23`，tag `T2.4.11`，提交 `6bbac1c`）已推送 GitHub `main` 与 tag，Actions（main 运行 `50601390561` / tag 运行 `50601503292`）构建并发布 Release（非草稿、非预发布）；正式签名校验 `CN=GYTV TV`，`aapt` 校验包名 `com.gytv.tv`、versionCode 23、versionName `T2.4.11`、minSdk 14 / targetSdk 35；GitHub Release 资产 `gytv-tv-T2.4.11.apk` 205,159 字节 / SHA256 `0c0476a5375f7ba6ab3314ad228dd7e1c8e53de651eac1a7e62e493e7859eb32`（本地正式签名构建 205,157 字节 / SHA256 `ae21fd6b5d2269462fe9a5df6708507abac6dbd3d0458f817a0fa9cf354f4a51`，仅签名块/构建元数据差异）；快照 `/workspace/rollback/T2.4.11-official/`，回滚标签 `rollback-T2.4.10-official`、`rollback-T2.4.9-official`、`rollback-T2.4.8-official` 均已推送。

## 版本 T2.4.10（自动下一集/选集沿用当前线路 + 最近播放优先沿用上次线路 + 测速按钮居右；含 T2.4.9 海报优化与本地运行日志，已发布 GitHub Release）

- **需求**：视频播放结束自动下一集时继续沿用之前的线路；从「最近播放」界面观看影片时也优先使用上一次线路；TV 端播放页切换线路面板的测速按钮移到右侧（对齐手机端）。
- **实现**：
  - 新增 `RouteMemory`（按账号 + 内容规范化标题/年份记录 `source / id / sourceName`，最多 120 条，独立 SharedPreferences `gytv_route_memory`）；每次起播线路立即写入本机记忆；
  - `PlayerActivity`：启动时优先读取 `RouteMemory` 恢复上次线路；`startPlayback` 更新当前线路 `source/id` 并置 `preferAnchorRoute=true`，后续自动下一集、上一集、手动选集均以当前线路为基准查询详情与线路；`MainActivity.openRecord`、`DetailActivity.openPlayerFromRecord` 传入 `prefer_route=true`；
  - `RouteFinder.find` 新增 `preferSavedSource` 重载：传入源（上次线路）探测可用时优先选择该源，`hasError/failed` 不可用时才回退到按测速排序的最优线路；`AppLog` 记录「线路选择 / 起播线路 / 自动播放下一集」等关键日志；
  - `res/layout/activity_player.xml`：线路面板顶部改为左侧提示文字（`layout_weight=1`）、右侧「搜索所有源并测速」按钮，保持遥控器上键从网格聚焦按钮、确认键触发全源测速不变。
- **实测**（Android 5.1.1 模拟器 + 本地 mock，账号 alice）：从最近播放打开《三体》时按记录源 gamma 优先矩阵（日志「打开播放 … 沿用上次线路=true」「优先沿用上次线路 -> gamma」）；第 2 集播完自动下一集日志「自动播放下一集 第3集 沿用线路=gamma/gamma源」→ 第 3 集仍以 `source=gamma&id=4001` 请求详情/探测并起播 gamma；线路面板截图确认提示在左、测速按钮在右且无遮挡，遥控器上移确认按钮触发全源测速（7 条线路按测速排序）；`gytv_route_memory.xml` 已落盘 gamma 记录。
- **同时包含 T2.4.9（未单独发布，随本版交付）**：`ImageLoader/PosterCache` 分层线程池（磁盘命中 / 网络下载 / 后台预取隔离）+ 冷启动首页快照后立即预热公共海报 + HTTP 成功读完响应保留连接复用，修复冷启动/首次切换账号主界面海报约 30 秒黑屏；新增本地运行日志 `files/logs/gytv.log`（512KB 轮转 `.1`、崩溃捕获、设置弹窗第 5 项「查看运行日志」查看/复制/清空）。
- **版本与发布**：`T2.4.10`（`versionCode 22`，tag `T2.4.10`，提交 `2b14c82`）已推送 GitHub，Actions 运行 main `50591925560`、tag `50591925363` 均 success，Release `T2.4.10` 已发布（非草稿、非预发布），资产 `gytv-tv-T2.4.10.apk` 201,885 字节 / SHA256 `8acabf314bc67c4c76d19092c1dad8a4dc965b106149c94ec88bbaa900f284c2`（`apksigner` 校验 `CN=GYTV TV`，`aapt` 校验包名 `com.gytv.tv`、versionCode 22、versionName `T2.4.10`、minSdk 14 / targetSdk 35）；本地同源码构建 201,885 字节 / SHA256 `ec3e26e44b0a4932e47ea6cf72c1dc8c94940d0a681bc0a1ee24f35ada80b0bc`，仅签名块/构建元数据差异，交付包与 Release 资产一致；发布前回滚标签 `rollback-T2.4.9-official` / `rollback-T2.4.8-official` 已推送，快照 `/workspace/rollback/T2.4.9-official/`、`/workspace/rollback/T2.4.10-official/` 保留。

## 版本 T2.4.8（修复海报进入详情页卡死/闪退/原始 JSON 乱码）

- **问题现象**：在热门电影、热门剧集等栏目从海报进入详情页后，页面卡死、闪退并出现大段“乱码”；重新打开应用再次进入仍复现，且重进后海报加载很慢。
- **根因**：部分源站详情接口的剧集地址列表很大，`/api/detail` 响应超过 2MB；`ServerClient.readText` 上限为 2MB 且超限时只 `break` 静默截断，截断后的 JSON 触发 Android `JSONException`，其 `getMessage()` 会附带整段原始响应体；`DetailActivity` 将异常原文直接 `setText` 到 `tvStatus`，巨大 `TextView` 导致布局卡死/内存溢出闪退，界面显示的即截断的原始 JSON。
- **实现**：
  - `ServerClient`：新增 `MAX_JSON_BYTES = 16MB` 与 `readTextStrict`（超过上限抛简短 `ApiException(413, "服务器返回数据过大")`，不再静默截断）；`getJson`/`postJson`/`deleteJson` 统一经 `parseJsonObject` 解析，解析失败只抛「服务器返回数据格式异常」；新增 `describeError` 去除换行并限制 120 字符；
  - `DetailActivity`：`/api/detail` 请求超时提升至 30 秒；`postStatus` 增加 `cleanStatus`（单行、最多 160 字符）；详情页 `tv_status` 布局增加 `maxLines=4` + `ellipsize=end`；
  - 详情、搜索、播放、登录、收藏/删除、首页/记录加载、线路发现等界面错误提示统一改用 `ServerClient.describeError`，彻底避免原始响应体/异常堆栈直接上屏。
- **实测**（Android 5.1.1 模拟器 + 本地 mock，详情响应 >2MB）：从热门电影海报进入详情正常显示标题、海报、简介、演员与播放按钮，无原始 JSON、无卡死无闪退；返回与再次进入正常。
- **版本与发布**：`T2.4.8`（`versionCode 20`，tag `T2.4.8`，安装包 `gytv-tv-T2.4.8.apk` 188,211 字节 / SHA256 `9a62bbfc4c3ebf3dd34085cc506adfc8699175a7a871c941dabc0e223df24495`，固定发布签名 `CN=GYTV TV`），已推送 GitHub Actions 发布 Release 供 OTA（main 构建 `50585841601`、tag 发布 `50585843920` 均 success）；发布前回滚标签 `rollback-T2.4.7-official`，新版回滚快照见 `/workspace/rollback/T2.4.8-official/`。

## 版本 T2.4.7（公共/用户分层本地海报固化 + 首页公共数据快照，修复切换账号后栏目切换海报不刷新）

- **问题现象**：切换账号后，在「最近播放 / 热门电影 / 热门剧集 / 热门综艺」之间切换时海报偶发刷新不出来。
- **根因**：① 旧实现只有全局共享的磁盘海报缓存（不区分公共与用户、没有内存位图缓存），切换栏目/账号时海报需重新读盘解码，容易闪白；② 首页 `/api/home` 与公共海报此前只在服务端内存缓存，服务重启即失，TV 端也没有首页本地快照，每次启动都要等网络；③ 切换账号时加载状态（`loadingRecords`/`loadingHome`）与旧账号异步回调没有代次隔离，可能被旧任务覆盖或卡住；④ 同一张海报被网格渲染与后台预取同时下载时共用一个 `.part` 临时文件，互相覆盖导致写入失败。
- **实现**：
  - `PosterCache`：拆分为公共目录 `files/posters/`（所有账号共用：热门电影/剧集/综艺/新番、搜索、详情等公共海报）与用户目录 `files/posters/users/<md5("user:"+username)>/`（`/api/playrecords/poster` 观看记录海报按用户隔离）；新增 `isUserScopedUrl`、`userDir`、`getCachedNormalized`、`fetchNormalized`、`prefetchUserRecords`；`trim`/`count`/`totalBytes`/`clear` 递归覆盖公共与所有用户目录；同图并发下载按目标路径加锁（`FETCH_LOCKS`）并在锁内复检已存在，临时文件使用唯一名写入；
  - `ImageLoader`：新增内存位图 `LruCache`（key `scopeUser@url|w x h`，切换栏目/账号命中即显示不闪白），新增 `load(context, client, username, url, fallbackUrl, target, w, h)` 重载，主地址失败自动回退 `fallbackUrl`（公共目录）；
  - `HomeFeed`：`fetch` 成功后将 `/api/home` 原始 JSON 原子写入 `files/home_snapshot_v1.json`，新增 `loadLocal` 启动先读本地快照秒开；首页加载成功后后台 `prefetchHomePosters` 把四个分类公共海报写入公共目录；
  - `MainActivity`：新增 `sessionGeneration` 会话代次与 `beginSessionChange()`（切账号/登录成功/401 过期/退出登录/`onResume` 未登录时递增代次、重置加载标记、清除旧记录并恢复本地首页快照），异步回调按代次丢弃旧账号结果；`selectTab` 非最近播放时先用本地快照/缓存填充再请求；切换账号自动调取各用户自己的本地固化海报，公共目录共用不清除。
- **配合服务端（v2.3.6）**：`/api/image-proxy` 公共海报落盘 `.cache/shared-posters`（所有终端/用户共用同一份），`/api/home` 写磁盘快照 `.cache/home-data` 并后台预热四个分类公共海报；首次登录/新设备从服务端拉取后固化到本机，之后优先读本地内存/磁盘，本地没有的再向服务端获取。
- **实测**（Android 5.1.1 模拟器 + 本地 mock）：tester 首次登录每张海报仅请求一次（公共 2 张 + 用户目录 3 张）且 `home_snapshot_v1.json` 落盘，四个栏目切换海报正常；切 alice 仅拉取 alice 自己的 2 张并写入 `users/<alice>`、公共目录不变；alice 下切换四栏目无新网络请求；切回 tester 仅 `GET /api/home`、`GET /api/playrecords` 无海报请求，3 张海报本地命中正常显示。
- **版本与发布**：`T2.4.7`（`versionCode 19`，tag `T2.4.7`，安装包 `gytv-tv-T2.4.7.apk` 187,859 字节 / SHA256 `c0011002caaebc078480d8ab79cc741477b9dbb396deb1bde746a32f392f68a4`，固定发布签名 `CN=GYTV TV`），已推送 GitHub Actions 发布 Release 供 OTA（main 构建 `50581364469`、tag 发布 `50581376599` 均 success）；发布前回滚标签 `rollback-T2.4.6-official`，新版回滚快照见 `/workspace/rollback/T2.4.7-official/`。

## 版本 T2.4.6（最近播放海报优先从服务端持久化地址加载）

- **需求**：换新设备后首次进入首页「最近播放」时，海报需要逐张向原图床/图片代理回源，加载时间特别长；要求把各用户观看记录海报保存到服务端，新设备直接从服务端获取。
- **客户端实现**：
  - `HistoryRecord` 解析 `/api/playrecords` 新增的 `cover_server` 字段并新增 `preferredCover()`：优先返回服务端海报地址 `/api/playrecords/poster?key=<key>&v=<cover版本>`，服务端未返回时回退原 `cover`（兼容旧服务端）；
  - 最近播放网格渲染与 `prefetchRecordPosters` 后台预取改用 `preferredCover()`；
  - `ImageLoader.load` 新增 `fallbackUrl` 重载：服务端海报请求失败/为空时自动回退加载原始 `cover`，本地 `PosterCache` 磁盘 LRU 缓存策略不变。
- **配合服务端（v2.3.5）**：`/api/playrecords` 保存记录时异步抓取海报落盘、读取列表时后台回填历史记录海报，新增 `GET /api/playrecords/poster` 直接返回服务端已保存图片（按用户鉴权，默认持久化目录 `.cache/playrecord-posters`）；删除记录同步清理对应海报文件。
- **实测**（Android 5.1.1 模拟器 + 本地 mock，清空 App 本地海报缓存模拟新设备，mock 令原始 `/poster/` 延迟 6 秒）：TV 端启动后仅请求 `/api/playrecords/poster?...`（3 条记录 3 次请求、1 秒内返回，原图床 `/poster/` 请求 0 次），3 张海报正常显示。真实 Next 服务端 v2.3.5 联调通过：POST 记录后海报落盘并命中、GET 列表带 `cover_server`、未登录 401、DELETE 后文件清理且海报接口返回 404。
- **版本与发布**：`T2.4.6`（`versionCode 18`，tag `T2.4.6`，安装包 `gytv-tv-T2.4.6.apk` 185,305 字节 / SHA256 `d7a689cf87103bf351cb5444b9afce0fc28687470352802d9bd643c28953bae2`，固定发布签名 `CN=GYTV TV`），已推送 GitHub Actions 发布 Release 供 OTA；发布前回滚标签 `rollback-T2.4.5-official`，新版回滚快照见 `/workspace/rollback/T2.4.6-official/`。

## 版本 T2.4.5（最近播放长按海报弹出确认框删除观看记录）

- **需求**：TV 端首页「最近播放」界面长按海报弹出操作，删除该条观看记录。
- **实现**：
  - 网格新增 `OnItemLongClickListener`（触屏/鼠标长按）并在 `dispatchKeyEvent` 中实现遥控器长按确认键（`DPAD_CENTER`/`ENTER`/`BUTTON_A` 按住约 600ms 触发，另以重复 DOWN 兜底）；短按确认键改为抬起时打开当前海报，不再与长按冲突；
  - 仅「最近播放」记录卡片长按生效，弹出深色确认框「删除观看记录 / 确定删除《片名》的观看记录吗？/ 取消 · 删除」，默认遥控焦点在「取消」；
  - `ServerClient` 新增 `deleteJson`，确认后调用 `DELETE /api/playrecords?key=<URL 编码 source+id>`，成功后即时从列表移除并刷新网格与计数、焦点回到网格，提示「已删除观看记录」；取消/失败保留记录，登录过期按原逻辑回到登录页；
  - 最近播放栏目标题右侧提示语改为「长按海报删除观看记录」。
- **实测**（Android 5.1.1 模拟器 + 本地 mock）：遥控器方向键聚焦最近播放第一张海报后，长按确认键弹出确认框（焦点在取消），方向键移到「删除」按确认后请求 `DELETE /api/playrecords?key=mock%2B1001` 成功，计数由 2 条变 1 条并提示「已删除观看记录」；触屏长按同样弹出确认框，取消不删除；短按确认键仍正常打开播放。
- **版本与发布**：`T2.4.5`（`versionCode 17`，tag `T2.4.5`，安装包 `gytv-tv-T2.4.5.apk` 185,023 字节 / SHA256 `9a6a061b2d6fbd0548ff27ff5790d6ca964b952010e22948400c602bb9b0889a`，固定发布签名 `CN=GYTV TV`），已推送 GitHub Actions 发布 Release 供 OTA；发布前回滚标签 `rollback-T2.4.4-official`，新版回滚快照见 `/workspace/rollback/T2.4.5-official/`。

## 版本 T2.4.4（修复首次搜索总提示“搜索失败”，第二次才能搜到）

- **问题现象**：手机端与 TV 端搜索页第 1 次搜索都会显示“搜索失败”，再次搜索才能返回结果。
- **原因**：`/api/search` 需要服务端并发聚合全部可用片源，首次冷请求遇到慢源时经常超过 15 秒；搜索页复用普通接口 15 秒读超时且没有重试，第 1 次请求在客户端超时被当作失败，而服务端/CDN 缓存完成后第 2 次很快返回，表现为“第一次失败、第二次成功”。
- **修复**：
  - 搜索页 `/api/search` 单独使用 45 秒超时；详情页 `resolveByTitle` 按片名搜索同步改为 45 秒；
  - 超时/网络异常/5xx/408/429 自动重试一次（30 秒超时、间隔 600ms），重试时状态栏提示“首次搜索响应较慢，正在自动重试…”；401/403/404 不重试；
  - 增加请求序号 `searchSeq`，多次点击或重试时丢弃过期响应，避免旧结果覆盖新结果；
  - 超时、登录过期给出明确提示（“服务器聚合片源超时，请检查网络后重试”/“登录已过期，请重新登录”）。
- **实测**（Android 5.1.1 模拟器 + 本地 mock，`santi` → 三体）：mock 令首次 `/api/search` 返回 HTTP 500 时，TV 端自动发起第 2 次请求并成功显示 3 组聚合结果；mock 令首次延迟 18 秒（超过旧 15 秒超时）时，手机端第 1 次点击搜索直接成功显示结果。
- **版本与发布**：`T2.4.4`（`versionCode 16`，tag `T2.4.4`，安装包 `gytv-tv-T2.4.4.apk` 183,239 字节 / SHA256 `c1c8e1c5b21a4d0edaaeea082d54adcc5e3b8106d02a841a5300ac19e992a1e7`，固定发布签名 `CN=GYTV TV`），已推送 GitHub Actions 发布 Release 供 OTA；发布前回滚点 `/workspace/rollback/T2.4.3-official/`，新版回滚快照见 `/workspace/rollback/T2.4.4-official/`。

## 版本 T2.4.3（搜索界面补上海报 + 新增与 Web 端一致的聚合按钮）

- **修复搜索界面没有海报**：TV 搜索页原先复用纯文字 `item_simple` 行且未解析 `/api/search` 返回的 `poster`。现新增 `item_search_result.xml`（64×96dp 海报缩略图 + 标题 + 来源/年份/清晰度/备注/集数 + 播放源列表行），解析 `poster`/`douban_id`，海报经 `ImageLoader` 走本地 `PosterCache` 缓存加载；「聚合」与「全部结果」两种模式都显示海报缩略图。
- **新增聚合按钮（与 Web 端相同聚合功能）**：
  - 搜索状态行右侧新增「聚合：开 / 聚合：关」按钮，默认开启并持久化（`default_aggregate_search`），点击即切换；
  - 聚合逻辑与 Web `src/app/search/page.tsx` 一致：相关性过滤（标题包含关键词/服务端 `normalizedQuery`，或按顺序包含关键词全部字符）→ 按「标题（去空格）- 年份 - 类型（1 集=电影，多集=剧集）」分组 → 组内统计（出现次数最多的非零集数、去重播放源列表、出现次数最多的有效豆瓣 ID、组内首个有效海报）；
  - 聚合卡片展示海报、标题、`年份 · N 个播放源 · 共 X 集` 与 `播放源：…`；点击后携带片名/年份/海报进入详情页，由 `DetailActivity.resolveByTitle` 聚合匹配并优选播放源（对应 Web `prefer=true`）；关闭聚合展示全部原始片源（单条点击进入指定源）；
  - 同时移除结果行上的焦点化（原先 `focusScale` 会把行设为 focusable 导致 TV 遥控确认/点击无法触发 `OnItemClickListener`），使用 ListView 原生选中高亮，遥控与触屏点击均可正常进入详情。
- **实测**（Android 5.1.1 模拟器 + 本地 mock，搜索“三体”返回 7 个同名同年源 + 1 个旧版电影 + 1 个第 2 部 + 1 个无关项）：默认聚合显示 3 组（三体 2024 合并 7 个播放源共 3 集、三体 2023 电影、三体 第2部 2025 20 集），无关项被过滤；切换关闭后显示全部 10 条原始结果且每条带海报；点击聚合卡片正确进入详情页并加载剧集。
- **版本与发布**：`T2.4.3`（`versionCode 15`，tag `T2.4.3`，安装包 `gytv-tv-T2.4.3.apk` 182,622 字节 / SHA256 `26ca39dfa2779caef0d0f9b10c1ca317b60b2366bcb58895b694f7ed5397e6ef`，固定发布签名 `CN=GYTV TV`），已推送 GitHub Actions 发布 Release 供 OTA；发布前回滚点保留 `/workspace/rollback/T2.4.2-official/`，新版回滚快照见 `/workspace/rollback/T2.4.3-official/`。

## 版本 T2.4.2（修复首页圆角卡片裁切海报四角 + 详情小海报完整显示）

- **问题现象**：手机端与电视端首页「胶囊分区 Tab」下的圆角海报卡片，海报四边四角被卡片 14dp 圆角轮廓裁掉一部分（尤其真实海报铺满卡片时四角明显缺失）。
- **修复（两端同步）**：
  - 首页海报卡片根布局增加 6dp 内缩留边，圆角 `clipToOutline` 只裁剪卡片背景留边区域，海报完整落在圆角安全区内，四边四角不再被裁切；
  - 海报区宽高改按卡片内宽（列宽 - 12dp）的 2:3 比例计算，`ImageView` 保持 `fitCenter`，不裁切、不拉伸；评分徽章、底部观看进度条与标题仍保留在卡片内；
  - 详情页小海报框由 112×156dp 改为 104×156dp（2:3）并将 `scaleType` 由 `centerCrop` 改为 `fitCenter`，完整显示整张海报；
  - 手机端同步修复首页卡片、详情页小海报（84×126dp + `fitCenter`）与搜索结果小海报（60×90dp + `fitCenter`）。
- **实测**：Android 5.1.1 模拟器 + 本地 mock：电视端/手机端首页海报卡片四边四角完整显示、卡片留边均匀、海报不被圆角裁切；详情页小海报完整显示。
- **版本与发布**：`T2.4.2`（`versionCode 14`，tag `T2.4.2`，安装包 `gytv-tv-T2.4.2.apk` 178,192 字节 / SHA256 `5c77ff69b7fa27d3eba6a6f3633af209c9a04f42a1a9fd1b1f716151054d7fa0`，固定发布签名 `CN=GYTV TV`），已推送 GitHub Actions 发布 Release 供 OTA。发布前已建立 `T2.4.1` 回滚点（本地标签 `rollback-T2.4.1-official` + `/workspace/rollback/T2.4.1-official/` 快照）。

## 版本 T2.4.1（修复搜索页不出现微信扫码二维码）

- **问题现象**：进入搜索页 / 点击搜索框弹出软键盘后，屏幕上看不到二维码卡片，无法微信扫码投屏输入。
- **根因**：二维码只在 `etQuery.setOnClickListener` 里调用 `showQrPanel()` 展示；但 `EditText` 首次点击会被软键盘聚焦流程消费事件，`OnClickListener` 不保证回调（电视触屏/遥控点击同样可能只聚焦不触发 click），因此二维码一直不显示。
- **修复（`SearchActivity.java` / `LanAddress.java`）**：
  - 进入搜索页（`onCreate` 末尾）即自动调用 `showQrPanel()` 展示二维码，位于搜索栏下方、软键盘上方（`top|center_horizontal`、marginTop 80dp），不遮挡搜索框与软键盘；
  - 搜索框同时注册 `OnTouchListener`（`ACTION_UP` 即显示）、`OnFocusChangeListener`（获得焦点即显示）与 `OnClickListener`，点击搜索框、软键盘弹出或重新聚焦都会再次弹出二维码；
  - 点击二维码卡片或按返回键收起；点击「搜索」开始搜索时自动收起；收到手机投送文字后填入搜索框并立即搜索，同时收起二维码；
  - `LanAddress.find()` 增加兜底：优先 wlan/eth/en/ap 的局域网 IPv4，其次 site-local 地址，再其次任意非回环 IPv4，避免个别电视网卡命名/私网段判断导致取不到地址（取不到时提示「未检测到局域网地址，请先连接网络」）。
- **实测**：Android 5.1.1 模拟器 + 本地 mock：进入搜索页二维码自动弹出（地址 `http://10.0.2.15:8787/`）；点击卡片关闭后点击搜索框，二维码再次出现在软键盘上方且完整无裁切；通过扫码页面接口投送「长剧测试」→ 电视弹出「已接收手机输入：长剧测试」、自动填入并搜索出结果、二维码自动收起；`GET /` 页面与 `POST /send` 均返回 200。
- 版本号升至 `T2.4.1`（`versionCode 13`，tag `T2.4.1`，安装包 `gytv-tv-T2.4.1.apk` 178,122 字节 / SHA256 `fc8b7e8e89d7b738a3fce99803f0da5f43579425337cf1008e3ecc6e08a0dc3b`，minSdk 14 / targetSdk 35 不变，固定签名 `CN=GYTV TV`）。服务端保持 `v2.3.4` 不变；手机端正式版 `V1.5.7`、本地测试版 `V1.5.12-beta` 均未改动。
- **回滚点**：新版本发布前已建立 `T2.4.0` 回滚点（本地标签 `rollback-T2.4.0-official` + `/workspace/rollback/T2.4.0-official/` 快照：APK 177,952 字节 + 源码 tar.gz + ROLLBACK.txt）。

## 版本 T2.4.0（同步手机端 V1.5.8~V1.5.12-beta 全部 UI 与功能）

> TV 端先建立 T2.3.2 回滚点（本地标签 `rollback-T2.3.2-official` + `/workspace/rollback/T2.3.2-official/` 快照）后再出新版本，并按本轮要求推送 GitHub 以供远程 OTA。手机端 V1.5.8~V1.5.12-beta 为本地测试版、未推送 GitHub，其全部 UI 改动与新功能同步移植至 TV 端（针对电视遥控器焦点与 960×540/16:9 大屏重新适配）。

- **首页全新改版**（对齐手机端 V1.5.8~V1.5.11）：
  - 顶栏：绿色渐变品牌 Logo（`brand_glyph`）+ 应用名「GYTV-T」+ 胶囊搜索框（放大镜图标+「搜索片名 / 演员 / 导演…」提示，`btn_search`）+ 3 个圆形图标按钮（刷新 / 设置 / 用户管理，自绘 `TvGlyphView` 新增 `ICON_SEARCH`、`ICON_USER`）。
  - 栏目 Tab 由按钮改为胶囊 `TextView`（最近播放 / 热门电影 / 热门剧集 / 热门综艺 / 新番放送）：选中绿色渐变胶囊+深绿加粗字，未选中深色胶囊白字。
  - 新增栏目标题行：`tv_section_title` + 数量徽标 `tv_section_count`（「N 部 / N 条」）+ 副提示 `tv_section_tip`（按栏目动态：高分佳片 · 每日更新 / 热播好剧 · 一次看爽 / 下饭综艺 · 实时热播 / 新番速递 · 追番不迷路 / 接着上次继续看）。
  - 海报网格改为 **6 列 × 2 行**、卡片 14dp 圆角（API 21+ 整卡 `clipToOutline`）：2:3 竖版海报居中完整显示、右上角评分徽章「★ 9.1」、底部观看进度条（按播放进度百分比填充）、剧名/副信息。
- **详情页整体重做**（对齐手机端 V1.5.8~V1.5.11）：
  - 顶部 236dp 模糊海报头图（`BlurBackdropView` 对海报缩小+两次盒式模糊实时生成，附深色 scrim 渐变）+ 圆形返回按钮 + 112×156 小海报卡片 + 标题 / 年份·类型·时长 / 金色 ★ 评分。
  - 简介默认 4 行折叠，超出显示「展开全文 / 收起全文」（`StaticLayout` 判断）；演员横滑 58dp 圆形头像列表（占位图 + 异步加载+圆形裁剪）。
  - 主操作：金色「▶ 继续播放」+ 深色「从头播放」+「收藏」（`GET/POST/DELETE /api/favorites`，已收藏金色高亮）；读取 `/api/playrecords` 匹配当前记录并显示「上次看到 第 N 集」，进入详情自动定位到上次观看分组/集数，切换线路/续播保持一致。
  - 选集：分段标签（1-50 / 51-100 …）+ 8 列网格，每页 50 集，当前集金色高亮；评论改为深色圆角卡片。
- **播放页**：
  - 加载遮罩重做（去旧 GYTV 方块图标）：深色背景 + 圆形旋转加载动画（新增 `LoadingAnimView`：轨道圆环 + 绿色渐变弧段旋转伸缩 + 光点 + 中心脉冲）+ 标题「正在准备第 N 集…」+ 绿色进度条 + 副文案「测速择优」/「线路已就绪，正在起播…」；整层淡入淡出 + 内容上浮/缩放过渡（`TvAnim` 新增 `popIn`），进度条平滑过渡（`ValueAnimator`）。
  - **修复横滑/遥控快进快退 HUD 不显示与缺进度条**：重写 `showHud` 为 `showHudInternal` + `hudShowing` 状态标记（连续手势/按键时只更新内容、不重置透明）；HUD 卡片内新增 260×7dp 实时进度条（`hud_progress_track` / `hud_progress_fill`），`showSeekHud` 按目标时间百分比实时填充。
  - 线路气泡列表面板随 HUD/面板改版紧凑化（`item_route_bubble` 高度 76dp→60dp，字号/间距收窄），内容完整不裁切；面板/选集区高度按 540p 屏幕收紧。
- **账号管理弹窗重做**（对齐手机端 V1.5.11）：
  - 新增统一深色弹窗构造 `createDarkDialog/showDarkDialog`（宽度 min(560dp, 屏宽×86%)、居中、dim 0.68、缩放淡入 `TvAnim.popIn`、自动落焦点）；深蓝黑渐变 20dp 圆角卡片 + 绿色渐变人像头部。
  - 账号列表：每行 64dp，当前账号绿色描边高亮 + 绿色头像 + 「当前」胶囊徽标，其它账号深色行 + 箭头；点击切换（已存密码直接登录或弹出密码框）、长按移除（当前账号不可删）；超过 4 行滚动。
  - 新增 `dialog_account_manager.xml` / `item_account_row.xml` / `dialog_account_form.xml`（添加账号：账号+密码输入框、取消/登录并添加）/ `dialog_account_confirm.xml`（移除确认：取消/移除）统一深色风格；保留原有登录、保存、切换与删除逻辑不变。
- 版本号升至 `T2.4.0`（`versionCode 12`，tag `T2.4.0`，安装包 `gytv-tv-T2.4.0.apk` 177,952 字节 / SHA256 `ba743133bc0bf09226cddf7311d3ab8312b1cbb005027ead13059d8846963d7e`，minSdk 14 / targetSdk 35 不变，固定签名 `CN=GYTV TV`）。服务端保持 `v2.3.4` 不变；手机端正式版仍为 `V1.5.7`（对应改动在本地测试版 V1.5.8~V1.5.12-beta，未推送 GitHub，待通知转正）。

## 版本 T2.3.2（设置弹窗移除服务器地址显示）

- **设置弹窗精简**：`MainActivity.showSettingsDialog()` 的详情文本删除「服务器：…」一行（不再显示 `client.getBaseUrl()`），现仅显示 版本 / 账号 / 海报缓存 / 缓冲模式；功能项（切换缓冲模式 / 设置海报缓存上限 / 清理海报缓存 / 检查更新 / 退出登录）与登录地址固定为云端主服务器不变。
- 版本号升至 `T2.3.2`（`versionCode 11`，tag `T2.3.2`，安装包 `gytv-tv-T2.3.2.apk` 137,969 字节 / SHA256 `3eaa6e856f2804e51ff7daae3c0876e66a8febcfe9a154fb274ec88f0678bd66`，minSdk 14 / targetSdk 35 不变）。与手机端 `V1.5.7` 同轮修改（手机端另含播放页锁图标右移），服务端保持 `v2.3.4` 不变。

## 版本 T2.3.1（播放画面按原视频比例显示）

- **问题原因**：播放页 `activity_player.xml` 的 `SurfaceView` 为 `match_parent` 铺满全屏，`PlayerActivity` 只把 `MediaPlayer` 绑到该 Surface，既未处理 `onVideoSizeChanged` 也未设置等比缩放，播放器默认把视频帧拉伸（部分机型为裁切放大）铺满整个 Surface。16:9 以外的片源（4:3、2.35:1 电影、竖版短剧等）宽高比被强行改成屏幕比例，看起来被放大/变形。
- **修复（`PlayerActivity.java`）**：
  - 新增 `videoWidth` / `videoHeight` 记录视频原始分辨率；在 `startPlayback` 中为每个 `MediaPlayer` 注册 `setOnVideoSizeChangedListener`（主路径），并在 `onPrepared` 用 `getVideoWidth()/getVideoHeight()` 兜底调用 `applyVideoAspect(m, w, h)`；
  - `applyVideoAspect` 同时显式 `mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT)`（API 16+，完整适配不裁切）；
  - `applyVideoFitLayout()` 按根容器（`root_player`）实际宽高计算与视频等比例的最大内接矩形（`scale = min(cw/videoW, ch/videoH)`），把 `SurfaceView` 设为该尺寸并以 `Gravity.CENTER` 居中，剩余区域由根布局黑色背景填充（letterbox / pillarbox），画面严格保持原始宽高比完整显示；不改动任何覆盖层 UI；
  - `rootView.addOnLayoutChangeListener` 在首次布局与横竖屏/尺寸变化时重新计算（如手机端 `sensorLandscape` 旋转），`videoWidth/videoHeight` 跨线路、跨集保留，换源/切集后新视频尺寸变化会重新适配。
- 版本号升至 `T2.3.1`（`versionCode 10`，tag `T2.3.1`，安装包 `gytv-tv-T2.3.1.apk` 137,997 字节 / SHA256 `3b47bd838c004384b8f4654d7ab659a89f8e55233186e86dd55a64a4e64b2aad`，minSdk 14 / targetSdk 35 不变）。与手机端 `V1.5.5` 同步修改（两端同轮修复），服务端保持 `v2.3.4` 不变。

## 版本 T2.3.0（功能对齐手机端 V1.5.4 + 首页海报改版 + 搜索页微信扫码投屏输入）

- **首页海报改版（参照 Web/手机端海报样式）**：海报由 16:9 横图卡片改为 **竖版海报（3:4、圆角 10dp、无卡片边框）**，左上角新增半透明深色 **评分角标（★ 黄色星标 + 白色加粗分数）**，剧名白色加粗居中显示在海报下方；最近播放仍保留集数/进度副信息。因竖版海报在 16:9 电视上 4 列放不下 2 行，网格调整为 **6 列 × 2 行 = 最多 12 张**（`item_poster_grid.xml` 重做），海报高度按电视屏幕宽高实时计算（`computePosterHeight`），保证两行完整显示不裁切；API 21+ 用 `clipToOutline` 将海报与评分角标一起裁成圆角；焦点放大（1.08x + 青色描边）沿用 T2.2.0 不遮挡方案。
- **播放页功能对齐手机端 V1.5.4**：
  - **起播提速（对齐 V1.5.3）**：`RouteFinder.find` 改为 `/api/detail` 与 `/api/search` 并行（搜索最多等 3 秒）、候选最多 6 条、3 线程并发探测 + 整体截止 `probeTimeoutMs+1500ms` + 已有可播线路后再等 0.7 秒早停，超时线路保留原始地址兜底；
  - **线路气泡面板 + 手动「搜索所有源并测速」（对齐 V1.5.4）**：换源面板标题「换源（新源看满 15 秒后才覆盖旧记录）」，顶部新增「搜索所有源并测速」按钮（`RouteFinder.searchAllAndProbe`：搜索等待 8 秒、上限 30 条、4 线程并发、不早停、按测速结果排序），下方线路改为 **一行 4 个的圆角气泡网格**（`GridView numColumns=4` + `item_route_bubble.xml` / `tv_route_bubble_bg.xml`），气泡显示源名、速度（MB/s、KB/s）、清晰度/首片耗时/上次源，当前线路高亮并标注「· 当前」，不可用标红「不可用」；遥控器方向键选气泡、确认键切换，触摸可直接点击；测速只在点按钮时触发，不影响正常起播；
  - **修复重试后播放记录被清零（对齐 V1.5.4）**：观看计时只在真正出首帧（`MEDIA_INFO_VIDEO_RENDERING_START`，或播放位置连续前进满 1 秒兜底）后才开始，移除原「`isPlaying()` 满 1.5 秒即视为已渲染」的伪判断；卡顿/缓冲/请求挂起时位置不前进不累计；`resetGate` 不再把续播位置 `lastPosSec` 清零，`onPrepared` 续播 seek 后加 3 秒宽限期并保持续播位置；`saveProgress` 增加「未出首帧/未满 15 秒不写」「未主动拖动时位置明显早于续播基准不写」两道保护；切备用源/点击重试均从原进度续播；
  - **右上角常显实时网速（对齐 V1.5.1）**：播放页右上角新增纯文字网速（`tv_net_speed`，按 `TrafficStats` 每秒刷新，KB/s 或 MB/s），不显示胶囊、常显；
  - **设置精简（对齐 V1.5.2）**：设置弹窗移除「切换账号 / 重新登录」「账号管理（本机账号）」两项，保留 切换缓冲模式 / 设置海报缓存上限 / 清理海报缓存 / 检查更新 / 退出登录；顶栏「用户管理」按钮保留（与手机端顶部用户入口一致）。
- **搜索页微信扫码投屏输入（新增）**：
  - 搜索框提示改为「输入片名搜索（使用微信扫描二维码可快速投屏文字）…」；
  - **点击搜索框**后，在软键盘上方弹出二维码卡片（`activity_search.xml` 的 `qr_overlay`，顶部居中避开输入法），卡片显示二维码、说明与当前地址；按返回键或点击卡片关闭；
  - 电视端启动固定端口 **8787** 的局域网极简 HTTP 服务（`RemoteInputServer`，零第三方依赖；**端口不显示在设置里**，仅二维码地址携带），二维码内容为 `http://<电视局域网IP>:8787/`（`LanAddress` 取 wlan/eth 等局域网 IPv4）；
  - 手机微信扫码后打开电视内嵌页面（无外链），输入片名点击「发送到电视」→ `POST /send` → 电视搜索框自动填入并立即聚合搜索，Toast「已接收手机输入：xxx」，二维码自动收起；需手机与电视处于同一 Wi-Fi；
  - 二维码编码为自研 `QrCode`（QR Model 2，Byte 模式 + 纠错等级 M，版本 1~5，最多 84 字节，固定掩码 0）+ `QrCodeView` 自绘，零第三方依赖、兼容 API 14。
- 版本号升至 `T2.3.0`（`versionCode 9`，tag `T2.3.0`，安装包 `gytv-tv-T2.3.0.apk` 137,416 字节 / SHA256 `75d3330b62bec39d66a7176947157a09570f148a613441262ec0e7ad5a6e5781`，minSdk 14 / targetSdk 35 不变）。仅 TV 端升级，手机端保持 `V1.5.4`，服务端保持 `v2.3.4`。

## 版本 T2.2.0（首页对齐手机端 + 焦点放大不遮挡 + 播放择优/起播兜底）

- **首页 UI 对齐手机端**：上方一行 5 个功能按键（最近播放 / 热门电影 / 热门剧集 / 热门综艺 / 新番放送，选中绿色高亮 `tv_tab_selected_bg`、未选中深色 `tv_tab_bg`）；下方海报网格改为 **1 行 4 列 × 2 行 = 最多 8 张**（`GridView numColumns=4` + 新卡片布局 `item_poster_grid.xml`，海报 + 剧名 + 评分/年份/集数等副信息）；顶栏保留应用名与搜索 / 刷新 / 设置 / 用户按钮。焦点链路：功能按键左右切换、按下进入海报网格，网格内上下左右移动、顶部返回功能按键，`dispatchKeyEvent` 拦截确认键/回车直接打开选中条目（兼容触屏模式模拟器与盒子）。仅改 TV 端，未改手机端 `GYTV-Mobile` 与服务端 `GYTV`。
- **焦点选中轻微放大且不被遮挡**：`TvAnim.applyFocusVisual` 在选中卡片上叠加 `setSelected(true)` 蓝色高亮（`card_bg.xml` 新增 `state_selected`）、`translationZ` 置顶（API 21+）与 1.08x 缩放动画，并逐级关闭父容器 `clipChildren` / `clipToPadding`（`relaxClip`）并保留网格自身 `clipChildren=false` / `listSelector` 透明，放大后的卡片不会被相邻卡片覆盖或被网格/容器边界裁切。
- **播放页「一直正在择优不播放」修复**：
  - `RouteFinder.probeAll` 改为「整体截止时间」并发等待（`probeTimeoutMs + 2500ms`），超时/异常即 `cancel(true)`，不再按线路串行累加等待；
  - 每条线路先写入兜底 `playbackUrl = episodeUrl`，探测超时不再留下空地址；`best` 优先选未失败线路，否则按上次观看源，再否则第一条，并保证 `playbackUrl` 非空；
  - `PlayerActivity` 起播增加 12 秒 `prepareAsync` 超时（后续备用线路 7 秒），超时或 `MediaPlayer` 错误自动释放并切换下一条线路；新增 `loadGeneration` 代次防止切集后旧回调误触发；
  - 全部线路失败/超时后退出加载遮罩并展示错误 HUD「所有线路不可用 · 按确认键重试」（`dispatchKeyEvent` 在子控件消费前拦截确认键/空格），按确认键重新加载当前剧集线路；菜单键换源、返回键重选剧集；加载/缓冲/错误提示文案一致化。探测超时但成功起播的线路不再显示「不可用」误导文案。
- **设置弹窗自绘可聚焦列表**：`AlertDialog.setView(ScrollView)` 替代系统 `setMessage + setItems`，7 个可聚焦行（切换缓冲模式 / 设置海报缓存上限 / 清理海报缓存 / 切换账号 / 重新登录 / 账号管理（本机账号）/ 检查更新 / 退出登录）在遥控器与小屏上完整可见、可选中（修复「检查更新」被挤出屏幕/无法选中）。
- 版本号升至 `T2.2.0`（`versionCode 8`，tag `T2.2.0`，安装包 `gytv-tv-T2.2.0.apk` 117,895 字节 / SHA256 `0ce497827c90affc6e1e17b49de3f745ff6af29476ef2e9dd045be119876961f`，minSdk 14 / targetSdk 35 不变）。仅 TV 端升级。
- **OTA 排查说明（未改服务端/未改手机端）**：GitHub `GYTV-TV` 的 `T2.1.0` Release（tag `T2.1.0`、资产 `gytv-tv-T2.1.0.apk`）非草稿非预发布，服务端 OTA 路由与 `semver`/`pickLatestRelease` 代码均正确；但排查时 `https://tv.jypp.top:6433/api/ota/check?platform=tv&current=T2.0.0` 被前置 Lucky 反代直接返回 `403 Forbidden`（未到达 Next.js `/api/ota/*`），TV 端自动检查 `checkUpdate(false)` 出错时静默不弹窗，因此表现为「远程更新未上线」。需要在服务器 / Lucky 侧放行 `/api/ota/*` 并确认线上镜像为 v2.3.4。

## 版本 T2.1.0（Web 风格播放页 + 遥控器控制 + 本机账号管理 + 全局动效）

- **播放页对齐 Web 端视觉**：重做 `PlayerActivity`（零第三方依赖），顶栏为返回 + 标题 + 来源信息；底部为玻璃拟态控制栏（播放/暂停、上一集、下一集、音量、当前时间/总时长、倍速胶囊、选集胶囊、线路胶囊、设置）；图标全部改为自绘 `TvGlyphView`（Canvas 矢量），进度条改为自绘 `TvSeekBar`（青色已播放进度 + 白色圆点滑块，聚焦时轨道加粗高亮）；加载遮罩为 GYTV 徽标 + 旋转圆环 + 进度条 + 主/副文案（`正在准备第 N 集…` / `测速择优（N 条线路）…`）；缓冲提示 + 统一圆角 HUD 卡片。
- **遥控器控制（V2.1.0 新增）**：
  - 确认键 / 回车：控制栏隐藏时切换播放/暂停；控制栏可见时触发当前焦点按钮；
  - 隐藏态左右键：直接快退 / 快进 10 秒（HUD 显示「快退 -10 秒 / 快进 +10 秒」与目标时间）；
  - 上 / 下键：呼出控制栏；方向键在控制栏按钮间移动焦点（焦点放大 + 青色描边）；聚焦进度条时左右键快退/快进 10 秒；
  - 焦点在控制栏按钮上按下键：收起控制栏；控制栏 4 秒无操作自动隐藏，任意按键重置计时；
  - 菜单 / 信息 / 设置键：打开或关闭「播放设置」面板；
  - 数字键：输入集数（如按 `3`）显示 HUD「第 3 集 · 共 M 集 · 1 秒后自动跳转」，1 秒后自动切集；多位数（如 `12`）按组合识别；
  - 媒体键：播放/暂停、上一集、下一集、快进、快退直通；
  - 返回键：先收起面板 / 控制栏，再按退出播放；
  - 选集面板：遥控器确认键直接播放网格当前选中集（在 `dispatchKeyEvent` 中拦截确认键，解决触屏模式下 GridView 不触发条目点击的问题），`1-50 / 51-100…` 分组切换。
- **播放设置面板**：倍速 0.5x / 0.75x / 1.0x / 1.25x / 1.5x / 2.0x / 3.0x（Android 6.0+ 生效，低版本提示「当前系统不支持倍速播放，需要 Android 6.0 及以上系统」）、快捷操作「选集 / 换源」、遥控器操作说明（`tv_remote_tip`）；线路面板列出全部线路（当前线路 `●` 标记），切换线路保持进度并重新走加载遮罩。
- **本机账号管理（对齐手机端）**：新增 `AccountManager`（保存本机登录过的账号列表），替代旧 `UserAdmin`（删除 `UserAdmin.java`，移除 `/api/users`、`/api/admin/user` 服务端用户管理调用）；首页「用户」按钮与设置项「账号管理（本机账号）」支持添加账号登录、点击切换账号、长按删除非当前账号；设置弹窗重做为 7 项（切换缓冲模式、设置海报缓存上限、清理海报缓存、切换账号、重新登录、账号管理、检查更新、退出登录），切换账号 / 退出登录带二次确认，退出后回到登录页。
- **全局动效**：新增 `TvAnim`（`focusScale` / `pressScale` / `fadeIn` / `fadeInUp` / `stagger`）：首页登录卡片与主面板淡入、海报卡片焦点放大 + 按压缩放、列表逐项入场、详情页淡入 + 相关推荐 stagger、搜索页淡入、联想词与搜索结果焦点放大、设置/账号对话框上浮入场。
- **播放稳定性**：新增 900ms seek 宽限期（`seekGraceUntil`），连续快进/快退基于 `lastPosSec` 累加且进度条/时间不回跳；倍速统一封装 `applyPlayerSpeed`（公开 API `PlaybackParams.setSpeed`，置于独立静态类 `SpeedApi23` 中仅在 API 23+ 加载，兼容 Android 4.0+）；切集时立即收起面板再显示加载遮罩，加载遮罩期间除返回键外屏蔽按键。
- 版本号升至 `T2.1.0`（`versionCode 7`，tag `T2.1.0`，安装包 `gytv-tv-T2.1.0.apk`，minSdk 14 / targetSdk 35 不变）。仅 TV 端升级，手机端由 `GYTV-Mobile` 独立发布 `V1.5.0`。

## 版本 T2.0.0（TV 端独立 2.x 版本线 + OTA 防串端加固）

- **版本线彻底拆分**：TV 端版本号由 `T1.3.1` 调整为 **`T2.0.0`**（`versionCode 6`，tag `T2.0.0`），自本版起 TV 端固定使用 `T2.x.y` 主版本段，与手机端 `V1.x.y` 数字段不再重叠，杜绝“两端维护着维护着又同号”的问题。
- **OTA 三重防串端校验**（客户端）：
  1. `check` 返回的 `latestVersion` / `tag` / `version` 必须以 **`T`** 开头，否则直接报“平台校验失败”拒绝更新（不再接受手机端 `V*` 或历史 `v*`）；
  2. 安装包资产只接受与 tag 精确对应的 `gytv-tv-<tag>.apk`，**移除“取第一个资产”的兜底逻辑**，Release 里缺失/错挂资产直接拒绝；
  3. 调起系统安装器前用 `PackageManager.getPackageArchiveInfo` 校验 APK 包名必须为 `com.gytv.tv` 且 `versionName` 以 `T` 开头，不匹配立即删除文件并提示“安装包校验失败”，绝不把手机端包装进电视。
- **服务端 OTA 配合 v2.3.4**：`/api/ota/check` 只挑选 `GYTV-TV` 仓库中 `T*` 前缀的正式 Release，只返回 `gytv-tv-<tag>.apk`；`/api/ota/download` 拒绝非 `gytv-tv-` 前缀资产与不匹配 tag；上报 `V*` 版本到 `platform=tv` 直接返回 `OTA_PLATFORM_MISMATCH`。
- 仅 TV 端升级为 `T2.0.0`；手机端独立版本线由 `GYTV-Mobile` 单独维护（当前 `V1.4.0`），两端互不联动。

## 版本 T1.3.1（TV 端命名规范 + 固定发布签名）

- **版本号 / 应用名以 T 开头**：`versionName` 由 `1.3.0` 调整为 `T1.3.1`（`versionCode 5`，tag `T1.3.1`），应用名改为 `GYTV-T`，安装包命名为 `gytv-tv-T1.3.1.apk`；版本提示文案去掉额外的 `v` 前缀，直接显示 `T1.3.1`。
- **固定发布签名（解决 OTA「签名不一致」）**：新增 TV 端专用发布密钥（`CN=GYTV TV`，RSA 2048，有效期 30 年），密钥库存放在本仓库 Actions Secrets（`SIGNING_KEYSTORE_BASE64` / `SIGNING_KEYSTORE_PASSWORD` / `SIGNING_KEY_ALIAS` / `SIGNING_KEY_PASSWORD`），与手机端密钥完全独立。`app/build.gradle` 使用条件式 `signingConfigs.release`（v1 + v2），工作流构建前解码密钥、构建后 `apksigner` 校验证书，tag 发布包若非 `CN=GYTV TV` 直接失败。
- **一次性处理**：已安装旧版（v1.3.0 及更早，旧调试签名）无法直接覆盖为固定签名包，需**卸载旧版后安装 T1.3.1**；此后 TV 端 OTA 更新共享同一签名，不再出现签名不一致。
- 仅 TV 端升级为 T1.3.1；手机端独立版本线由 `GYTV-Mobile` 仓库单独维护（当前 `V1.3.2`），两端互不联动。

## 版本 v1.3.0（新增 / UI 优化）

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

- **远程更新（OTA，必须）**：启动自动 + 手动检查 `/api/ota/check?platform=tv`，通过本机服务器 `/api/ota/download` 下载 `gytv-tv-T<version>.apk`，校验大小后调起系统安装器（Android 7+ 通过内置 `ApkProvider` 授权 content:// URI，Android 8+ 引导开启未知来源安装权限）。以后版本推送全部走服务器 OTA。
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
| 应用名 | `GYTV-T` |
| `app/build.gradle` → `versionName` | `T2.4.10`（TV 端固定 `T2.x.y`） |
| `app/build.gradle` → `versionCode` | `22` |
| Git tag | `T2.4.10` |
| 安装包命名 | `gytv-tv-T2.4.10.apk` |
| 发布签名证书 | `CN=GYTV TV`（SHA-256 `79:6B:5E:22:D3:DE:05:D3:7C:A5:CB:CA:24:F4:D0:C3:FD:D1:BE:57:2B:2A:CD:77:3A:FF:8A:F3:57:D0:1F:4C`） |

手机端在 `GYTV-Mobile` 仓库独立维护自己的应用名（`GYTV-V`）/ `versionName`（固定 `V1.x.y`）/ `versionCode` / tag / 签名密钥；**两端主版本数字段互斥（TV `2.x`、手机 `1.x`），任何一端升级都不得复用另一端的数字段或前缀**。

## 云端构建环境

`.github/workflows/build.yml` 在 GitHub Actions 的 Ubuntu runner 上自动准备：JDK 17 + Android SDK（platform 35 / build-tools 35.0.0）+ Gradle 8.9，产出 `app-release.apk`：

- push 到 `main` / `pull_request`：仅构建并上传 artifact
- push tag `T*`（例如 `T2.3.2`）：构建后自动创建 GitHub Release，并上传资产 `gytv-tv-T<version>.apk`
- 发布签名：工作流从 Secrets 解码 TV 端固定发布密钥库后签名，并校验发布包证书为 `CN=GYTV TV`；未配置密钥的临时构建会回退调试签名（不会用于 tag 发布）

发布步骤：修改 `app/build.gradle` 的 `versionName`/`versionCode`（TV 端保持在 `T2.x.y` 线内递增）→ 提交 → `git tag T2.3.2 && git push origin T2.3.2`（TV 端版本号只由 TV 端自己递增）。

## 与服务端对接

- 服务端仓库：`1240882294/GYTV`（API 参考见 `docs/API.md`，OTA 见 `docs/OTA.md`，播放链路见 `docs/PLAYBACK.md`）
- 登录：`POST /api/login`（`{username,password}`），保存 `Set-Cookie: auth=...`，后续请求带 `Cookie: auth=<value>`
- 搜索/详情追加 `adfilter=server` 强制走服务端去广告代理
- 版本检查只认 `platform=tv`；TV 端安装包只发布在本仓库 Release 中，资产名 `gytv-tv-T<version>.apk`

## 本地构建

```bash
# 需 JDK 17 + Android SDK (platform 35, build-tools 35.0.0) + Gradle 8.9
gradle :app:assembleRelease
```

## 目录结构

```
app/src/main/java/com/gytv/tv/
  MainActivity.java      登录 / 首页 5 功能按键 + 竖版海报网格（6×2，圆角 + 评分角标）/ 设置 / 账号管理 / 更新入口
  SearchActivity.java    聚合搜索 + 联想搜索 + 点击搜索框弹出微信扫码投屏输入二维码
  RemoteInputServer.java 局域网远程文字投送服务（固定端口 8787，HTTP 页面 + /send）
  QrCode.java            自研二维码编码器（Byte 模式 + 纠错 M + 版本 1~5）
  QrCodeView.java        二维码绘制视图（白底圆角 + 黑色模块）
  LanAddress.java        获取电视局域网 IPv4 地址
  DetailActivity.java    节目信息(演职员/短评) + 详情与剧集列表
  PlayerActivity.java    原生播放 + 按原视频比例完整显示 + 择优起播 + 换源 + 15 秒记录防呆 + 缓冲模式
  AppSettings.java       本地设置（缓冲模式 / 海报缓存上限）
  HomeFeed.java          首页热门数据模型与解析
  ProgramInfo.java       节目信息/演职员/短评模型与解析
  AccountManager.java    本机登录账号列表 / 添加 / 切换 / 长按删除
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
