# NB B2 SVG 地圖與導航路網更新報告

日期：2026-11-11  
幾何參考：下載的 nb2f-floorplan.svg、專案 source-floorplan.json 與專案 source-floorplan.svg。

## SVG 與座標比對

- 外部 SVG 已讀取；其 viewBox 為 -2 -5.5 97 22，單位為公尺。
- 專案 MapImageCoordinateMapper 使用相同 viewBox，因此 SVG 座標、JSON map X/Y、PNG overlay 的比例一致。
- 原點是北側主牆／西牆交角；+X 向東、+Y 向南。
- 專案 source-floorplan.svg 額外含 JSON 產生的教室門 overlay；該 overlay 全部是 UNVERIFIED。未直接覆蓋專案 SVG，以免誤刪資料。
- SVG 已明示 P1-P9、Q3-Q5、樓梯、北側出入口、飲水機與女廁附近邊界；沒有提供男廁、女廁或東側電梯接入段的可通行淨寬與轉彎量測。

正式 SVG 路徑為 app/src/main/assets/maps/nb2f/source-floorplan.svg。

## 本次已採用的幾何修正

1. RouteSafetyReviewer 新增 Q3、Q4、Q5 柱子障礙物。
2. 北側牆由單一連續線改為閉合牆段；明確扣除 SVG 顯示的西側電梯、緊急出口、EXIT、東側電梯及男廁開口。
3. source-floorplan.json 記錄 SVG 參考、viewBox、單位與座標相容性。
4. 西／東側樓梯標為 BLOCKED；樓梯梯段不納入正式視障導航。

「牆上存在開口」只改善幾何模型，並不等於允許 A* 進入。需要已量測的走道中心線、最窄淨寬及轉彎空間，才可建立正式 edge。

## 正式路網狀態

正式 Graph 仍只使用 accessible=true 的 edge。三條已發現的舊 edge 維持留存但不供 A* 使用：

| Edge | 原因 | 狀態 |
|---|---|---|
| corridor_e ↔ elevator_e | 穿越 P9 | BLOCKED |
| water ↔ women_wc | 穿越東側牆模型 | BLOCKED |
| elevator_e ↔ men_wc | 穿越封閉北牆段 | BLOCKED |

北側主線仍為：

elevator_w → north_corridor_w → north_corridor_mid → north_corridor_e → water

- 距離：90.954 m。
- 相較保留的南側／樓梯旁備援：短 1.553 m。
- 模型最小淨距：0.26 m，最近為東側牆；不滿足 1.0 m 暫定淨距，維持 PENDING_ON_SITE_VALIDATION。

男廁、女廁與東側電梯的候選接入線已保存在 source-floorplan.json 的 UNVERIFIED 清單中，尚未加入正式 A*。因此男廁 → 女廁顯示無正式安全路線，而非使用穿柱／穿牆捷徑。

## 全路網測試

Nb2fAllRoutesAuditTest 會枚舉 13 個節點的 156 個不同有向起終點：

- 90 條 A* 路線存在，且中心線不和目前障礙模型相交。
- 66 條正確回傳無正式安全路線，涉及東側電梯、男廁或女廁隔離端點。
- 13 條相同起終點結果為 0 m。
- 未知節點結果為空路線。

完整矩陣和舊 edge 清單見 NB_B2_ALL_ROUTES_AUDIT.md。

## 仍需現場量測

1. 男廁、東側電梯、女廁各入口的走道側實際中心點。
2. 男廁／東側電梯到北側通道的平面接入線、最窄淨寬與轉彎空間。
3. 飲水機前方與女廁入口前方的實際牆面、門洞和安全轉向空間。
4. 北側通道全段淨寬，特別是飲水機末端的 0.26 m 模型距離。
5. 西／東樓梯平台、扶手、可平面通行邊界與國際會議廳入口旁斜坡。

## 修改檔案與測試

- app/src/main/java/com/example/indoorassist/map/Nb2fRouteSafetyReviewer.java
- app/src/main/assets/maps/nb2f/source-floorplan.json
- app/src/test/java/com/example/indoorassist/map/Nb2fRouteSafetyReviewerTest.java
- app/src/test/java/com/example/indoorassist/map/Nb2fClassroomDoorDataTest.java
- docs/NB_B2_MAP_UPDATE_REPORT.md

執行 ./gradlew assembleDebug testDebugUnitTest：BUILD SUCCESSFUL。

限制：未修改 SVG 圖形本身，因為外部 SVG 的可量測幾何與專案座標基準一致；直接覆蓋會移除專案保留的 UNVERIFIED 教室門 overlay，且 SVG 未提供可安全建立新廁所／電梯 edge 所需的淨寬資料。
