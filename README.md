# MTR.PIDS

Windows desktop MTR Passenger Information Display System (PIDS) simulator.

## Technology

- C# / .NET 8 / WPF, MVVM
- Bundled fonts: Myriad Pro Regular (embedded) for Latin/UI text; the PIDS display
  uses GenKiMin2 TW (the bold face, copied next to the executable) for Traditional
  Chinese, while the settings panel keeps the embedded Noto Serif TC. Simplified
  Chinese uses the system fallback fonts (Microsoft YaHei UI / SimSun).
- MTR Next Train API + local simulation mode
- Traditional Chinese / Simplified Chinese / English with automatic 45-second rotation
- Responsive layout: status bar, rows, fonts and spacing scale with the display height
  (no clipping or misalignment in full screen at any aspect ratio)
- Advertisement / promotion panel: passenger-load display, video and image rotation
  from the `Ads` folder, plus special announcements from the reference promo set

## Build

Requires Windows and the .NET 8 SDK. The project is self-contained and publishes as a
single file, so builds are RID-specific:

```powershell
dotnet restore
dotnet build -c Release -r win-x64     # output: bin\Release\net8.0-windows\win-x64\
dotnet run -c Release -r win-x64
```

## Release

Two independent builds live in this repository: the desktop app at the root and the
Android port in `android/` (see `android/README.md`).

```bash
# Windows — self-contained, no .NET install needed on the target PC
dotnet publish MTR.PIDS.csproj -c Release -r win-x64 --self-contained true -o dist/win-x64

# Android — signed release APK (debug key, see android/README.md)
cd android && ./gradlew assembleRelease
```

Pushing a `v*` tag runs `.github/workflows/release.yml`, which builds both and
publishes the Windows zip and the APK with checksums as a GitHub Release:

```bash
git tag v0.1.0
git push origin v0.1.0
```

## Using the display

- The application opens straight into the PIDS display and restores the last settings
  (defaults: simulation mode, Tsuen Wan Line, Tsuen Wan, UP, Traditional Chinese).
- **Settings**: click the gear at the top-left, or press **F2**.
- **Full screen**: **F11**, or the **Full Screen** button in settings. Press **Esc** to leave.
- In settings you can choose Real / Simulation mode, line, station, direction and
  starting language, toggle the 45-second Chinese/English rotation, toggle
  advertisements and the passenger-load display, choose a special announcement,
  show or hide the 模擬 / LIVE mode label, choose the simulated weather icon, then
  press **Apply / Refresh**.
- Settings are stored in `%LOCALAPPDATA%\MTR.PIDS\settings.json`. Set the
  `MTR_PIDS_SETTINGS_DIR` environment variable to use a different folder (portable
  installs / isolated test runs).

## Weather

Live weather comes from the Hong Kong Observatory open data API
(`rhrread`, the real-time report for Hong Kong):

- the temperature is the Observatory station's reading, falling back to the first
  station in the report;
- the icon code returned by the API (`icon`, e.g. `50`) is looked up directly in the
  bundled HKO icon set in `Weather_icon/`;
- the most severe active warning comes from `dataType=warnsum` and its icon
  (`Weather_icon/{code}.png`, e.g. `WFIRER` for the red fire danger warning) is shown
  to the left of the weather icon; cancelled warnings are skipped;
- active warnings (e.g. the Fire Danger Warning) are also shown in the settings panel;
- it refreshes every 10 minutes, and the request follows the display language
  (`tc` / `sc` / `en`).

Turn it off with **Use live weather from the Hong Kong Observatory** in the settings
page. Without it — or when the device is offline at start-up — the display falls back
to the simulated 26 °C and the icon chosen in **Fallback weather icon**. A failed
refresh keeps the last live reading on screen.

## Fonts

The PIDS display keeps each script and the numbers on separate faces, assigned
explicitly per element rather than through one composite family:

- **Latin text** — Myriad Pro Semibold (`Resources/Fonts/MyriadPro-Semibold.otf`),
  requested as `FontWeight="SemiBold"` so it matches that face exactly and nothing is
  emboldened synthetically. The family is only accepted once WPF resolves a glyph
  typeface that really comes from that file — a name it cannot find would silently
  render the text in the system CJK font (Microsoft YaHei UI).
- **Digits** — the same face and weight, for the arrival minutes, platform badge,
  clock and temperature.
- **Traditional Chinese** — GenKiMin2 TW (the bold face,
  `Resources/Fonts/GenKiMin2TW-B.otf`); **Simplified Chinese** uses the system faces.
  Chinese keeps its own weight, unaffected by the Latin setting.

`Resources/Fonts/MyriadPro-Regular.otf` is only the fallback when the Semibold file is
missing.

The font files are copied next to the executable and loaded from their file URI —
WPF's `./Resources/Fonts/#Name` lookup does not resolve these CFF/OTF family names;
keep them with the application when redistributing. The settings panel deliberately
keeps the previous font (embedded Myriad Pro + Noto Serif TC). The Noto Serif TC and
GenKiMin2TW licences are included in `Resources/Fonts/OFL-NotoSerifTC.txt` and
`Resources/Fonts/OFL-GenKiMin2TW.txt`. Myriad Pro (Adobe) is a commercial font
supplied by the project owner — confirm the licence before redistributing the built
application.

In full screen, the arrival-time block and the platform badge are auto-fitted with a
down-only Viewbox so two-digit values (e.g. “12 分鐘”, platform 10+) are never clipped.

## Language rotation

Every 45 seconds the whole board switches between the selected Chinese variant
(Traditional or Simplified) and English: destination names, the
“Arriving / 即將抵達 / 即将抵达” label and the “min / 分鐘 / 分钟” unit.
The display language selector offers 繁體中文, 简体中文 and English; the auto
rotation always alternates English with the Chinese variant that was selected.
Disable it with “Rotate 中文 / English every 45 seconds”.

## Advertisements and promotions

The normal promotion rotation is:

1. **Passenger-load display** (simulated car occupancy, 10 seconds)
2. Videos from `Ads`, in file-name order, each played until it ends
3. Images from `Ads`, in file-name order, 10 seconds each

The rotation then loops. Supported media: `.jpg .jpeg .png .bmp` and
`.mp4 .wmv .avi`. If promotions are switched off in settings, the display shows the
four-train board instead. While a promotion is shown, the single next-train row below
it uses the light-blue row colour (`#C8EBFA`).

### Passenger load

The MTR Next Train API does not expose per-car occupancy, so the pax-load screen is
simulated. It shows the reference train layout (head car plus eight normal cars, or 7
for AEL / 3 for SIL and DRL / 9 for EAL) with green, orange and red load levels.
On the East Rail Line the First Class car (4 / 6 depending on direction) is labelled
頭等 / First Class. The pattern is stable for the current line, station and direction.
Turn it on/off with “Show passenger-load display (simulated)”.

### Special announcements

The **Special announcement** setting replaces the normal rotation with one of:

- 請勿靠近車門 / Stand back from the train doors
- 請勿靠近幕門 / Stand back from the platform doors
- 請勿靠近閘門 / Stand back from the platform gates
- 歡迎乘搭港鐵 / Welcome to the MTR
- 紅磡屯馬綫轉乘 / Hung Hom Tuen Ma transfer
- 緊急信息 / Emergency — full-screen “請立即離開本站 / Please leave the station immediately”

Choose “Normal rotation” to return to ads and passenger load.

Promo assets live in `Promo/` (pax-load cars, welcome background, transfer train icon,
emergency artwork). The static promo pages 1–4 were rendered from the reference SVGs
and added to `Ads/`; 0, 2, 5 and 6 were already image ads.

## Data

- Real mode calls `https://rt.data.gov.hk/v1/transport/mtr/getSchedule.php`
  with `line`, `sta` and `lang` (`TC` / `EN`; Simplified Chinese requests `TC` and
  translates the names locally).
- Schedule data is fetched every 10 seconds; the countdown is updated locally every second.
- API time is converted from the API's unzoned Hong Kong clock to the local clock, so
  countdowns stay correct outside UTC+8.
- Network / HTTP / API errors are reported in the settings panel while the last valid
  train list stays on screen (`DATA UNAVAILABLE`).
- The circle next to each destination shows the **platform** number (route-coloured),
  falling back to the train sequence when the API supplies no platform.
- Simulation mode rolls a four-train board with stable arrival times, so the countdown
  advances between refreshes.

## Station catalog

`Config/stations.json` contains all MTR lines and stations with their line colours and
Traditional Chinese / Simplified Chinese / English names, generated from the official
MTR open data. Station and line codes match the MTR Next Train API. The file is copied
to the output directory on build and can be edited; a small built-in catalog is used if
it is missing or invalid.

## Project layout

```
MTR.PIDS/
├── Models/          TrainInfo, StationInfo/LineInfo, PidsConfig, ScheduleResult
├── Services/        MtrApiService, TrainDataService, StationCatalogService,
│                    SettingsService, AdvertisementService, WeatherService
├── ViewModels/      MainViewModel, PidsViewModel, SettingsViewModel, ObservableObject
├── Views/           PidsView, SettingsView
├── Converters/      HeightScaleConverter, HeightThicknessConverter
├── Resources/Fonts/ Embedded Myriad Pro + Noto Serif TC; GenKiMin2TW-B.otf copied to output
├── Resources/       mtr-logo.ico (exe icon) + mtr-logo.png (window icon), both from mtr-logo.png
├── Ads/             Advertisement images / videos (copied to output on build)
├── Promo/           Passenger-load cars, welcome, transfer and emergency artwork
├── Weather_icon/    HKO weather / warning icons (copied to output on build)
├── Config/          stations.json
├── PidsFonts.cs     Embedded font family definitions
├── MainWindow.xaml  display host, settings overlay, full-screen handling
└── App.xaml
```

## Current scope

Phase 1 foundation plus the first parts of the Phase 2 visual/advertising work.
Weather is live from the Hong Kong Observatory on both the desktop and Android builds.

## Licence

- **Source code** — the WPF desktop app, the Kotlin/Compose app in `android/` and the
  build scripts are licensed under the **GNU General Public License v3.0**:
  see [LICENSE](LICENSE).
- **Documentation and artwork** — this README, `Docs/`, `Promo/`, `Weather_icon/` and the
  launcher/application icon generated from `mtr-logo.png` are licensed under
  **Creative Commons Attribution-ShareAlike 4.0 International (CC BY-SA 4.0)**:
  see [LICENSE-CONTENT.txt](LICENSE-CONTENT.txt).

Neither licence covers the following, which keep their own terms:

| Item | Terms |
|---|---|
| `Resources/Fonts/MyriadPro-*.otf`, `android/app/src/main/res/font/myriad_pro_semibold.otf` | Commercial Adobe font. **Not** redistributable under the GPL or CC BY-SA — hold your own licence or swap in an open font before publishing. |
| `Resources/Fonts/GenKiMin2TW-B.otf`, `Resources/Fonts/NotoSerifTC-Regular.ttf` | SIL Open Font Licence 1.1 — see `Resources/Fonts/OFL-*.txt` |
| MTR name, emblem and Next Train API data | Owned by MTR Corporation; not licensed by this project |

This is an unofficial simulator built for demonstration and study. It is not affiliated
with, endorsed by or licensed by MTR Corporation.

