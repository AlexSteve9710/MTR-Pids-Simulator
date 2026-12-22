# MTR.PIDS — Android 版

Kotlin + Jetpack Compose 原生重写，与仓库根目录的 WPF 桌面版并存（桌面版不受影响，
`MTR.PIDS.csproj` 已通过 `DefaultItemExcludes` 排除 `android/`）。

## 目录结构

```
android/
├── settings.gradle.kts
├── build.gradle.kts              AGP 8.9.1 / Kotlin 2.1.20
├── gradle.properties
├── local.properties              sdk.dir（已指向 %LOCALAPPDATA%\Android\Sdk）
└── app/
    ├── build.gradle.kts          compileSdk 36 / minSdk 24
    └── src/main/
        ├── AndroidManifest.xml   横屏、无 ActionBar、常亮由代码设置
        ├── assets/
        │   ├── stations.json     与桌面版同一份线路/车站目录
        │   ├── ads/              广告图片与视频（打进 APK，改素材需重新构建）
        │   ├── promo/            乘客负载车厢图、欢迎底图、东铁转乘、紧急信息
        │   └── Weather_icon/     HKO 天气/警告图标
        ├── res/font/
        │   ├── myriad_pro_semibold.otf   英文 + 数字（SemiBold）
        │   └── dflisong_hk_w5.otf        繁中（DFLiSongHK-W5）
        ├── res/mipmap-*/                 启动图标：ic_launcher.png（旧式）+ ic_launcher_foreground.png
        ├── res/mipmap-anydpi-v26/        自适应图标（背景色 #AC2044 取自 MTR 徽标）
        ├── res/values/                   themes.xml / strings.xml / colors.xml
        └── java/hk/mtr/pids/
            ├── MainActivity.kt           沉浸式全屏、常亮、Compose 入口
            ├── data/
            │   ├── Models.kt             TrainInfo / LineInfo / PidsConfig 等
            │   ├── StationCatalog.kt     读 assets/stations.json（失败回退内置目录）
            │   ├── MtrApiClient.kt       Next Train API（含香港时间→本地时钟对齐）
            │   ├── TrainRepository.kt    真实 / 模拟两种数据源
            │   ├── SettingsStore.kt      SharedPreferences 持久化配置
            │   └── AdRepository.kt       assets/ads 轮播清单，视频拷到 cacheDir
            └── ui/
                ├── PidsViewModel.kt      1 s 时钟 / 10 s 刷新 / 45 s 语言轮换 / 广告轮播
                ├── PidsScreen.kt         状态栏 + 四行板 / 广告位 + 下一班
                ├── PromoPanel.kt         图片、视频、乘客负载、欢迎、提示、转乘、紧急
                ├── SettingsPanel.kt      线路/车站/方向/语言/模式/特别广播/天气图标
                ├── Theme.kt              字体与配色
                └── Assets.kt             资源图片加载、颜色解析
```

## 从桌面版沿用的逻辑

- 线路/车站/方向/语言/模拟模式/特别广播/天气图标的配置模型与默认值
- 10 秒拉取 Next Train API、每秒本地倒计时、API 时钟偏移对齐（非 UTC+8 也正确）
- 模拟模式：4 行板、3 分钟班距、稳定目的地序列、到站后从尾部补齐
- 45 秒中英文轮换（仅在「所选中文变体 ↔ English」之间切换）
- 广告轮播：乘客负载（10 s）→ 视频（播完为止）→ 图片（各 10 s）
- 乘客负载车厢数：AEL 7 / SIL·DRL 3 / EAL 9 / 其余 8；EAL 头等车 4 或 6
- 简化中文请求 `TC` 并在本地翻译站名

## 与桌面版的差异

| 项 | 桌面版 | Android 版 |
|---|---|---|
| 布局缩放 | `Viewbox` + 按高度比例换算 | 设计单位按屏幕**高度**缩放、画布横向**铺满**，四周再留 2.5% 屏高的黑边（圆角/摄像头挖孔不会遮挡内容）；极窄屏回落到 16:9 等比 |
| 返回键 | — | 关闭设置面板回到看板，不会退出应用 |
| 字体 | 从文件 URI 加载，需要猜字族名 | `res/font` 直接引用，不再有字族名问题 |
| 设置入口 | 右上齿轮 / F2 | 左上齿轮触摸，或设置面板 |
| 视频广告 | `MediaElement` | `VideoView`：按视频原始比例适配后放大 25%（超出部分裁切），列车行保留；播放结束/失败回调推进轮播 |
| 配置存储 | `%LOCALAPPDATA%\MTR.PIDS\settings.json` | `SharedPreferences("mtr.pids")` |
| 素材更新 | 直接替换输出目录文件 | 设备目录与内置素材**合并轮播**（可 `adb push`，同名覆盖内置） |
| 天气 | 香港天文台 API（默认开） | 同样走 HKO `rhrread`，图标取自 `assets/Weather_icon/{code}.png` |

## 构建（本机已实测通过）

前置：JDK 17–21（本机用 `C:\Program Files\Android\openjdk\jdk-21.0.8`，**不要用 PATH 里的
JDK 25**，AGP 8.9 不支持）。Android SDK 缺的 `platform 36` 和 `build-tools 35` 会在首次构建时
自动下载（`android-sdk-license` 已接受），无需手动装。

```bash
cd android

# 用本机已缓存的 Gradle 9.6.0（AGP 8.9.1 在它上面可正常构建）
JAVA_HOME="C:/Program Files/Android/openjdk/jdk-21.0.8" \
  "$HOME/.gradle/wrapper/dists/gradle-9.6.0-bin/*/gradle-9.6.0/bin/gradle" \
  --no-daemon assembleDebug

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n hk.mtr.pids/.MainActivity
```

产物：`app/build/outputs/apk/debug/app-debug.apk`（约 40 MB，其中广告视频约 24 MB、DFLiSongHK-W5 明體
约 9 MB）；release APK 约 37 MB（压缩前的旧素材版本约 75 MB）。
用 Android Studio 打开 `android/` 目录同样可以，它会自动生成 Gradle wrapper。

## 已验证（模拟器 API 37，2400×1080 横屏）

- 状态栏：天气图标、`26°C`、`模擬 / SIMULATION`、时钟
- 四行板与「广告位 + 下一班」两种布局；行底色浅蓝 `#C8EBFA`、线路色圆标
- 字体：繁中 DFLiSongHK-W5、英文与数字 Myriad Pro SemiBold、简中系统字体
- 乘客负载面板（8 车厢、绿/橙/红负载、车厢号）
- 图片广告轮播；45 秒中英轮换（`Tsuen Wan` / `3 min` / `SIMULATION`）
- 设置面板：全部复选框、特别广播/线路/车站三个下拉框，`stations.json` 解析与线路→车站联动
- 运行时广告目录的优先级（推入 `pick-*` 文件后看板改用它们）
- 系统 Photo Picker 可正常唤起；车厢行缩放修复后 8 节车厢完整居中
- 实时天气：HKO `rhrread` 取到 24°C / 图标 50 / 1 条警告，看板状态栏同步显示

## 天气

与桌面版一致，默认从香港天文台开放数据取实时读数（`data.weather.gov.hk` 的 `rhrread`）：

- 温度取「香港天文台」站点，其余地区站点作兜底；
- 图标用 API 返回的 `icon` 代码（如 `50`）直接对应 `assets/Weather_icon/50.png`；
- 警告图标取自 `dataType=warnsum` 的 `code`（如 `WFIRER`），按严重程度取一个，显示在天气图标左侧；
- 现行警告（如火灾危险警告）显示在设置面板；
- 每 10 分钟刷新一次，请求语言跟随显示语言（`tc` / `sc` / `en`）。

设置面板的 **Use live weather from the Hong Kong Observatory** 默认开启；关闭或启动时离线则回落
到模拟 26°C + **Fallback weather icon** 里选定的图标；运行中刷新失败会保留上一次成功的读数。

## 测试中发现并修掉的问题

| 问题 | 原因 | 修法 |
|---|---|---|
| 广告位黑屏、`FileNotFoundException: No content provider` | `VideoView.setVideoPath()` 在新 API 上走 ContentResolver，打不开 cache 文件 | 改用 `setVideoURI(Uri.fromFile(file))` |
| 视频只 prepare 不播放、被 watchdog 当成失败跳过 | `setVideoURI()` 只做 prepare，`VideoView` 不会自动开始播放 | `onPrepared` 里显式 `start()` |
| 乘客负载的车头比其它车厢矮一截 | 素材比例本身一致（车身都占画布高度 0.84）；`Image` 宽度无约束时 Compose 按位图宽度排版、高度由宽高比推导，忽略了 `height(150.dp)` | 按位图比例显式给出宽度，统一锁定 150dp 高 |
| 乘客负载页车厢行超出面板、首尾车厢被裁切（手机上表现为"错位"） | 8 节车厢按 150dp 高保持比例总宽约 1655dp，超过广告区 1200dp；`Row` 不会像桌面版 `Viewbox` 那样自动缩小 | 新增 `ScaledToFit`（`SubcomposeLayout` + 只缩不放），整行等比缩到面板内 |
| 视频无解码器时黑屏最长 10 分钟 | 只监听 `onPrepared`，而缺 codec 时文件仍能 prepare | 改为探测播放进度（`isPlaying && currentPosition > 0`），约 7 秒无进展就跳过 |
| 板面贴左上角、右侧大片黑边 | `BoxWithConstraints` 默认 TopStart 对齐 | 显式 `contentAlignment = Center` |

真机实测（OnePlus MT2110 / Android 16 / API 36）：安装、看板渲染、乘客负载、图片广告、
运行时目录推入的图片与 H.264 MP4 视频播放、设置面板触摸与滚动、45 秒中英轮换均正常。

## 运行时广告目录（现场换广告）

设备上的应用私有外部目录，**不需要存储权限**，`adb push` 直接可写：

```
/sdcard/Android/data/hk.mtr.pids/files/ads/
```

- 目录内的素材与 APK 内置的 `assets/ads` **合并轮播**（运行时文件在前、同名覆盖内置）；目录为空时只用内置素材。
- 支持 `.jpg .jpeg .png .bmp` 与 `.mp4 .wmv .avi`；先播全部视频、再做图片轮播，各自按文件名排序。
- 换完素材在设置面板点 **Apply / Refresh** 就会重新扫描（不必重启应用）；设置面板会显示当前生效的目录与文件数。
- 视频直接从该目录播放；只有内置 assets 里的视频才会先拷到 `cacheDir`。

```bash
adb push advert1.jpg /sdcard/Android/data/hk.mtr.pids/files/ads/
adb push promo.mp4   /sdcard/Android/data/hk.mtr.pids/files/ads/
```

### 从相册选择轮播素材（最多 10 个）

设置面板 → **Choose images / videos from gallery (max 10)**，调用系统 Photo Picker（Android 13+
原生、低版本自动回退到文档选择器，**都不需要存储权限**）。选好后：

- 文件被**复制**到上面的运行时目录，命名为 `pick-01.jpg` … `pick-10.mp4`，因此**重启后依然有效**，
  也不依赖 content:// 读取授权；
- 每次选择会先删除上一次导入的 `pick-*` 文件（`adb push` 进来的文件不受影响）；
- 立即重建轮播，不用点 Apply；设置面板会显示「Imported N advert(s)」与当前目录、文件数；
- 支持 `jpg / jpeg / png / webp / bmp` 与 `mp4 / mov / m4v / 3gp / webm / mkv / wmv / avi`；
- **Clear picked** 删除导入的文件，轮播回落到剩下的素材（没有则用内置 assets）。

轮播顺序与桌面版一致：先播全部视频（按文件名），再轮流显示图片（各 10 秒）。

## 签名

debug 与 release 统一使用仓库内的 `android/keystore/mtr-pids-release.jks`（别名 `mtr-pids`，口令
`mtrpids`，提交到仓库是刻意的——否则本地与 CI 各自生成 debug key，每次发布的 APK 签名不同，升级会报
`INSTALL_FAILED_UPDATE_INCOMPATIBLE`）。这只是一个演示密钥，上架应用商店前请替换为本机私有 keystore 并改掉口令。

> 早期版本（≤ v0.3.2 的 GitHub Release）用的是各机器自带的 debug key，签名与现在不同；从旧版升级到本版之后的
> APK 需要**先卸载一次**。

## 授权提醒

本仓库**代码**以 GPL-3.0 发布，**文档与素材**以 CC BY-SA 4.0 发布，详见根目录 README 的 Licence 一节。

**`dflisong_hk_w5.otf` 为 DynaComware 字体**，字体内嵌授权声明仅允许在单台机器安装、不可出售或分发给他人，
随 APK 分发前请确认已取得相应授权。
**`myriad_pro_semibold.otf` 是 Adobe 商业字体**，随 APK 分发需要对应的嵌入授权——发布前请确认授权范围，
或替换为开源字体（只需替换 `res/font/myriad_pro_semibold.otf` 这一个文件，代码无需改动）。

## 尚未做的（建议下一步）

1. 设置面板的线路/车站列表在长列表下需要滚动优化，触摸手感待真机验证。
2. 广告素材目前从 APK assets 读取；若要在现场换广告，应改为读取 `filesDir/ads` 并加一个导入入口。
3. 可选 kiosk 化：`android:lockTaskMode`、开机自启、PIN 保护的设置入口。
4. 未做深浅色、字体大小无障碍适配——固定设计画布是有意为之，保证比例与桌面版一致。
