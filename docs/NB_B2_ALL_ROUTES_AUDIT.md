# NB B2 全路網 A* 稽核

稽核日期：2026-11-10。地圖包：nb2f v1.2。

## 結論

可選節點共 13 個：西側電梯口、北側柱列通道西／中／東、西側走廊、西側樓梯旁、中央走廊、中段緊急出口、東側走廊、飲水機、東側電梯、男廁入口、女廁入口。

全組合測試 Nb2fAllRoutesAuditTest 已窮舉 13 × 12 = 156 個不同有向組合：

- 90 條有 A* 路線；所有路段中心線均不與目前建模的牆、柱、樓梯矩形相交。
- 66 條正確回傳無正式安全路線；都涉及東側電梯、男廁或女廁端點。
- 13 條相同起終點回傳單一節點及 0 m；未知節點回傳空路線。

這是幾何不相交驗證，不是現場淨寬或視障安全認證。北側主線末端仍只有 0.26 m 的已建模最小淨距，低於 1.0 m 暫定門檻；整張圖仍為 PENDING_ON_SITE_VALIDATION。

## 全部有向組合矩陣

G = A* 有幾何不相交路線；— = 沒有符合目前正式安全圖網的路線；0 = 相同起終點。所有 G 的距離與 waypoint 由 A* 依 edge cost 計算，並在測試中逐一審查。

縮寫：EW 西側電梯、NW 北西、NM 北中、NE 北東、CW 西走廊、SW 西樓梯旁、CM 中央、EX 中段出口、CE 東走廊、WA 飲水機、EE 東側電梯、MW 男廁、WW 女廁。

| 起\\迄 | EW | NW | NM | NE | CW | SW | CM | EX | CE | WA | EE | MW | WW |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| EW | 0 | G | G | G | G | G | G | G | G | G | — | — | — |
| NW | G | 0 | G | G | G | G | G | G | G | G | — | — | — |
| NM | G | G | 0 | G | G | G | G | G | G | G | — | — | — |
| NE | G | G | G | 0 | G | G | G | G | G | G | — | — | — |
| CW | G | G | G | G | 0 | G | G | G | G | G | — | — | — |
| SW | G | G | G | G | G | 0 | G | G | G | G | — | — | — |
| CM | G | G | G | G | G | G | 0 | G | G | G | — | — | — |
| EX | G | G | G | G | G | G | G | 0 | G | G | — | — | — |
| CE | G | G | G | G | G | G | G | G | 0 | G | — | — | — |
| WA | G | G | G | G | G | G | G | G | G | 0 | — | — | — |
| EE | — | — | — | — | — | — | — | — | — | — | 0 | — | — |
| MW | — | — | — | — | — | — | — | — | — | — | — | 0 | — |
| WW | — | — | — | — | — | — | — | — | — | — | — | — | 0 |

## 代表性最短路線

| 起點 → 終點 | 節點順序 | 距離 | 結果 |
|---|---|---:|---|
| 西側電梯口 → 飲水機 | elevator_w → north_corridor_w → north_corridor_mid → north_corridor_e → water | 90.954 m | 不相交；最小淨距 0.26 m，待現場驗證 |
| 飲水機 → 西側電梯口 | water → north_corridor_e → north_corridor_mid → north_corridor_w → elevator_w | 90.954 m | 同上 |
| 西側電梯口 → 東側走廊 | elevator_w → north_corridor_w → north_corridor_mid → north_corridor_e → water → corridor_e | 98.346 m | 不相交；待現場驗證 |
| 男廁入口 → 女廁入口 | 無正式路線 | — | 不會以穿牆／穿柱 edge 假裝可導航 |

## 已排除的舊 edge

| Edge | 幾何問題 | 處理 |
|---|---|---|
| corridor_e ↔ elevator_e | 穿越 P9，x=83.69..84.78、y=3.0..3.7 | 保留紀錄，accessible=false |
| water ↔ women_wc | 穿越東側牆，x=91.1、y=2.0..3.1 | 保留紀錄，accessible=false |
| elevator_e ↔ men_wc | 沿／穿越北側封閉牆段 | 保留紀錄，accessible=false |

MapParser 現在會解析 type 與 accessible；Graph 因而不會將這些線段加入正式 A*。UI 仍可選端點，但無正式路線時會顯示找不到可通行路線。

## 路網取捨與待量測資料

- A* 未變更。edge cost 為 JSON 距離；heuristic 為歐氏距離，且目前 edge cost 不低於直線距離，因此仍可找出圖網最短路徑。
- 北側通道為主要通道。西側電梯到飲水機比保留的南側／樓梯旁備援少 1.553 m。
- stairs_w 是樓梯旁平面節點；沒有將樓梯梯段納入正式導航。
- 未新增男廁、女廁或東側電梯捷徑。這些接入段缺少已量測中心線、淨寬和轉彎空間，已在 source-floorplan.json 標成 UNVERIFIED 候選。

現場必測：男廁／東側電梯到北側通道的外側中心線；女廁可從走道側抵達的門洞與牆面開口；各接入段淨寬、轉彎空間、柱子扶手距離；北側通道和飲水機最終轉向的實際淨寬；樓梯旁平面走道邊界與扶手位置。

## 修改與測試

- assets/maps/nb2f/map.json：停用三條已證實不安全 edge。
- assets/maps/nb2f/source-floorplan.json：記錄排除原因與待量測候選接入段。
- assets/maps/nb2f/manifest.json：版本升為 1.2。
- map/MapParser.java：解析 type 和 accessible。
- test/.../Nb2fAllRoutesAuditTest.java：窮舉所有有向組合、相同起終點、未知節點及已停用 edge。

執行 ./gradlew assembleDebug testDebugUnitTest：BUILD SUCCESSFUL。
