# MTR 路線標誌色（Hex 色碼參考）

> 用途：MTR.PIDS 模擬器的線路識別色、設定頁面及路線標籤\
> 整理日期：2026-11-24\
> 色碼性質：**依港鐵官方路線圖的顏色呈現整理的近似數碼色值，並非港鐵公布的正式品牌色碼規範。**

## 1. 路線顏色總表

  ----------------------------------------------------------------------------------------
  路線                 English      API /       標誌色描述   Hex         RGB
                                    常用代碼                             
  -------------------- ------------ ----------- ------------ ----------- -----------------
  機場快綫             Airport      AEL         青綠色 /     `#00888A`   `0, 136, 138`
                       Express                  Teal                     

  迪士尼綫             Disneyland   DRL         粉紅色 /     `#F173AC`   `241, 115, 172`
                       Resort Line              Pink                     

  東鐵綫               East Rail    EAL         淺藍色 /     `#5EB6E4`   `94, 182, 228`
                       Line                     Light Blue               

  港島綫               Island Line  ISL         深藍色 /     `#0072CE`   `0, 114, 206`
                                                Blue                     

  觀塘綫               Kwun Tong    KTL         綠色 / Green `#00A94F`   `0, 169, 79`
                       Line                                              

  南港島綫             South Island SIL         黃綠色 /     `#B5BD00`   `181, 189, 0`
                       Line                     Lime Green               

  將軍澳綫             Tseung Kwan  TKL         紫色 /       `#7B2D8E`   `123, 45, 142`
                       O Line                   Purple                   

  荃灣綫               Tsuen Wan    TWL         紅色 / Red   `#E2231A`   `226, 35, 26`
                       Line                                              

  屯馬綫               Tuen Ma Line TML         棕色 / Brown `#9A3820`   `154, 56, 32`

  東涌綫               Tung Chung   TCL         橙色 /       `#F7943E`   `247, 148, 62`
                       Line                     Orange                   

  輕鐵                 Light Rail   ---         黃色 /       `#E6B422`   `230, 180, 34`
                                                Yellow                   

  高速鐵路（香港段）   High Speed   XRL         金米色 /     `#B8A58A`   `184, 165, 138`
                       Rail                     Gold Beige               
  ----------------------------------------------------------------------------------------

## 2. 顏色預覽

  ----------------------------------------------------------------------------------------------------------------
  路線                                顏色
  ----------------------------------- ----------------------------------------------------------------------------
  Airport Express                     []{style="display:inline-block;width:24px;height:14px;background:#00888A"}
                                      `#00888A`

  Disneyland Resort Line              []{style="display:inline-block;width:24px;height:14px;background:#F173AC"}
                                      `#F173AC`

  East Rail Line                      []{style="display:inline-block;width:24px;height:14px;background:#5EB6E4"}
                                      `#5EB6E4`

  Island Line                         []{style="display:inline-block;width:24px;height:14px;background:#0072CE"}
                                      `#0072CE`

  Kwun Tong Line                      []{style="display:inline-block;width:24px;height:14px;background:#00A94F"}
                                      `#00A94F`

  South Island Line                   []{style="display:inline-block;width:24px;height:14px;background:#B5BD00"}
                                      `#B5BD00`

  Tseung Kwan O Line                  []{style="display:inline-block;width:24px;height:14px;background:#7B2D8E"}
                                      `#7B2D8E`

  Tsuen Wan Line                      []{style="display:inline-block;width:24px;height:14px;background:#E2231A"}
                                      `#E2231A`

  Tuen Ma Line                        []{style="display:inline-block;width:24px;height:14px;background:#9A3820"}
                                      `#9A3820`

  Tung Chung Line                     []{style="display:inline-block;width:24px;height:14px;background:#F7943E"}
                                      `#F7943E`

  Light Rail                          []{style="display:inline-block;width:24px;height:14px;background:#E6B422"}
                                      `#E6B422`

  High Speed Rail                     []{style="display:inline-block;width:24px;height:14px;background:#B8A58A"}
                                      `#B8A58A`
  ----------------------------------------------------------------------------------------------------------------

> 若 Markdown 閱讀器不支援 HTML 色塊，請直接使用 Hex 欄位。

## 3. 非港鐵路線的地圖參考色

港鐵官方網絡圖亦可能以灰色表示深圳地鐵網絡或其他外部鐵路連接。這些不是港鐵營運路線，不應加入
MTR 路線選擇清單。

  項目           建議參考色   Hex         備註
  -------------- ------------ ----------- ----------------------------
  深圳地鐵網絡   灰色         `#A6A6A6`   僅供地圖背景或外部連接標示

## 4. MTR.PIDS 程式使用建議

建議在 `Config/line-colors.json` 集中管理線路顏色，不要將色碼散落在 XAML
或 ViewModel 中。

``` json
{
  "AEL": {
    "name": "Airport Express",
    "nameZh": "機場快綫",
    "color": "#00888A"
  },
  "DRL": {
    "name": "Disneyland Resort Line",
    "nameZh": "迪士尼綫",
    "color": "#F173AC"
  },
  "EAL": {
    "name": "East Rail Line",
    "nameZh": "東鐵綫",
    "color": "#5EB6E4"
  },
  "ISL": {
    "name": "Island Line",
    "nameZh": "港島綫",
    "color": "#0072CE"
  },
  "KTL": {
    "name": "Kwun Tong Line",
    "nameZh": "觀塘綫",
    "color": "#00A94F"
  },
  "SIL": {
    "name": "South Island Line",
    "nameZh": "南港島綫",
    "color": "#B5BD00"
  },
  "TKL": {
    "name": "Tseung Kwan O Line",
    "nameZh": "將軍澳綫",
    "color": "#7B2D8E"
  },
  "TWL": {
    "name": "Tsuen Wan Line",
    "nameZh": "荃灣綫",
    "color": "#E2231A"
  },
  "TML": {
    "name": "Tuen Ma Line",
    "nameZh": "屯馬綫",
    "color": "#9A3820"
  },
  "TCL": {
    "name": "Tung Chung Line",
    "nameZh": "東涌綫",
    "color": "#F7943E"
  },
  "LR": {
    "name": "Light Rail",
    "nameZh": "輕鐵",
    "color": "#E6B422"
  },
  "XRL": {
    "name": "High Speed Rail",
    "nameZh": "高速鐵路",
    "color": "#B8A58A"
  }
}
```

### WPF 使用方式

可以透過 `ColorConverter` 將 Hex 轉為 WPF `Color`：

``` csharp
using System.Windows.Media;

Color lineColor = (Color)ColorConverter.ConvertFromString("#E2231A")!;
Brush lineBrush = new SolidColorBrush(lineColor);
```

建議將線路顏色用於： - 設定頁面的線路選擇標籤。 - PIDS
顯示中的線路識別元素。 - 車站資訊及路線圖。 - 模擬模式的線路主題色。

參考圖中的 PIDS
列車資訊列仍應保留白色／淺藍色交替背景，不要直接將整行替換成線路色。

## 5. 資料來源與準確性說明

港鐵官方網站提供系統路線圖及各路線的顏色圖例，但本文件未找到港鐵公開發布、包含每條路線精確
RGB / HEX 數值的正式色彩規範。因此：

1.  路線名稱與顏色分類以港鐵官方系統路線圖及官方網絡資料為依據。
2.  本文件的 Hex 是供軟體介面使用的近似值，並非可宣稱為 MTR
    官方指定色碼。
3.  不同年份的路線圖、PDF 匯出、螢幕顯示及印刷可能產生色差。
4.  若需要像素級還原某一版官方路線圖，應指定該版官方 PDF /
    圖片，再從原始圖檔取樣確認，而不是把本表當成官方色彩標準。

### 官方參考資料

-   [MTR 官方系統路線圖（System
    Map）](https://www.mtr.com.hk/en/customer/services/system_map.html)
-   [MTR 官方鐵路網絡介紹（Railway
    Network）](https://www.mtr.com.hk/en/corporate/operations/detail_network.html)
-   [MTR 2025 年網絡圖例（官方公司資料
    PDF）](https://www.mtr.com.hk/archive/corporate/ch/investor/im/202507_MTR_Preblackout.pdf)
-   [MTR 官方乘車資訊及系統路線圖
    PDF](https://www.mtr.com.hk/archive/ch/pdf/fam2024/MTR_FAMLeaflet2024_CSC_information_web_L1337_v4.pdf)

------------------------------------------------------------------------

**建議檔案位置：** `MTR.PIDS/Docs/MTR-Line-Colors.md`\
**建議設定位置：** `MTR.PIDS/Config/line-colors.json`
