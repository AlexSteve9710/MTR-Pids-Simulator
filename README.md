# MTR PIDS 模擬器

以香港港鐵月台乘客資訊顯示屏（PIDS）為藍本的模擬器，提供 Windows 桌面版及 Android 版。  
可切換港鐵實時班次或離線模擬模式，顯示到站時間、月台、天氣、廣告及車廂載客情況。

## 畫面預覽

| 到站看板 | 車廂載客情況 |
|---|---|
| ![Windows 到站看板](Docs/screenshots/windows-board.png) | ![Windows 車廂載客情況](Docs/screenshots/windows-passenger-load.png) |

![Windows 設定面板](Docs/screenshots/windows-settings.png)

*Windows 版畫面（繁體中文、模擬模式）*

## 功能

- **到站看板**：四行列車到站資訊，顯示目的地、月台及倒數分鐘
- **廣告版面**：廣告、影片或車廂載客情況輪播，下方保留下一班列車
- **中英輪換**：每 45 秒切換繁體中文／英文，可自行關閉
- **實時天氣**：香港天文台氣溫、天氣圖示及警告圖示
- **特別廣播**：車門／幕門／閘門提示、歡迎乘搭、轉乘指引及緊急信息
- **兩種模式**：連接港鐵實時資料的實時模式，或無需網絡的模擬模式
- **全螢幕顯示**：適合在副屏或電視上長期展示
- **Android 版**：相同介面與功能，另支援自適應顯示、自訂尺寸及圓角

## 下載

前往 [最新版本](https://github.com/AlexSteve9710/MTR-Pids-Simulator/releases/latest) 下載：

- **Windows**：`MTR.PIDS-...-win-x64.zip`，解壓後執行 `MTR.PIDS.exe`（免安裝 .NET）
- **Android（含示範影片）**：`MTR.PIDS-...-android.apk`，約 37 MB
- **Android（不含影片）**：`-novideo-MTR.PIDS-...-android.apk`，約 14 MB

Android 安裝時需要允許「安裝未知來源應用程式」。

## 使用

- 按 **F2** 或左上角齒輪開啟設定
- 按 **F11** 進入全螢幕，按 **Esc** 離開
- 在設定中選擇路綫、車站、方向、語言及模式，然後按「套用／重新整理」
- 設定會自動保存，下次啟動時恢復

## 專案

- **Windows 版**：C# / .NET 8 / WPF
- **Android 版**：Kotlin / Jetpack Compose；建置方式見 [android/README.md](android/README.md)

## 關於

本專案為非官方模擬器，與港鐵公司無任何關係，亦未獲其授權或認可。  
港鐵名稱、標誌及實時班次資料均屬港鐵公司所有。

## 授權

- 程式碼：GNU GPL v3.0，見 [LICENSE](LICENSE)
- 文件與素材：CC BY-SA 4.0，見 [LICENSE-CONTENT.txt](LICENSE-CONTENT.txt)
- Myriad Pro 為 Adobe 商業字體、DFLiSongHK-W5 為 DynaComware 字體，均不在上述授權範圍內
