# IndoorAssist 功能盤點

更新：2026-11-10（明日 2026-11-11 NB B2 現場測試前）  
依據：目前 `main` 工作目錄的 Java/XML/JSON、Git 狀態與 `./gradlew testDebugUnitTest`。沒有 `README.md`；不可將海報或規格視為已完成證據。

## 結論

本專案已有可編譯的地圖、A*、ARCore 診斷、離線視覺地標、QR 掃描與語音原型；它們尚未組成 NB B2 的即時、安全、可獨立使用導航系統。最近 NB B2 路線修改尚未提交。JVM 測試 45/45 通過，但沒有 UI instrumentation、實機或現場安全驗證證據。

狀態定義：**已完成** = 程式的該範圍已實作且有適當單元測試；**部分完成** = 可進入原型/診斷流程但有重要缺口；**未完成** = 找不到實作；**無法確認** = 程式庫無法證明實機結果。

## 專案與版本狀態

- 正式工作目錄：`/Users/PaulLiu/AndroidStudioProjects/IndoorAssist`
- 分支／遠端：`main` / `origin`，`HEAD` = `b433645 Update indoor navigation features`
- 最近提交：`b433645`（視覺地標、NB 2F 平面資產）、`a90d818`（視覺地圖採集）、`04e68b8`（導航功能更新）。
- 目前有 11 個未提交檔案：`AGENTS.md`，以及 NB B2 的 manifest、map JSON、floor-plan metadata、地圖 Activity/View、安全 reviewer、strings 與 3 個測試檔。
- 技術：Java 11、XML、minSdk 24、target/compile SDK 36、ARCore、OpenCV、Google Code Scanner、Android SpeechRecognizer / TextToSpeech。Kotlin 檔案數為 0。

## 功能表

| # | 功能與程式位置 | 目前狀態／如何進入 | 測試／實機狀態 | 已知問題與明日需求 |
|---|---|---|---|---|
| 1 | 首頁與導航 UI：`activity/MainActivity.java`、`activity_main.xml` | **部分完成**。啟動 App 後可進一般導航、視障語音、QR、NB B2 地圖、AR 追蹤、視覺採集／地標頁。 | 無 UI 單元測試；實機 **無法確認**。 | 多數按鈕是原型入口，明天 P2 驗證所有入口與權限。 |
| 2 | 語音輸入目的地：`BlindNavigationActivity.java` | **部分完成**。首頁「視障輔助導航」→ TTS 提問→ SpeechRecognizer 聽目的地與「開始」。 | 無 STT 單元／實機測試；實機 **無法確認**。 | 僅載入 `home_test`，別名是入口／走道／客廳／目的地；不能選 NB B2 飲水機。明天僅測麥克風與辨識，不測 NB B2 導航。 |
| 3 | TTS 提示：`speech/TtsManager.java`、`BlindNavigationActivity.java`、`GeneralNavigationV1Activity.java` | **部分完成**。偏好台灣繁中、0.9 倍速；語音流程及視覺辨識可播報。 | 無直接 TTS 單元／實機測試；實機 **無法確認**。 | 沒有 live-navigation 安全提示節流策略。明天 P1 測音量、繁中、耳機/外放。 |
| 4 | JSON 地圖匯入／解析：`MapParser.java`、`MapRepository.java` | **已完成（資料解析範圍）**。讀 manifest、map、QR points。 | `MapParserTest`、`Nb2fMapIntegrationTest`；JVM 通過。 | 不支援壓縮安裝、版本遷移或 schema 驗證。明天不需現場驗證。 |
| 5 | NB B2 地圖顯示：`Nb2fMapActivity.java`、`Nb2fMapView.java`、`assets/maps/nb2f/` | **部分完成**。首頁「NB B2 地圖」載入 PNG 與 route overlay。 | map package／座標測試；實機 **無法確認**。 | package ID 仍是歷史命名 `nb2f`；需要現場比對平面、柱子和終點。P0。 |
| 6 | 地圖縮放與平移：`Nb2fMapView.java` | **部分完成**。雙指縮放、單指拖曳、雙擊／按鈕重設。 | 無手勢 UI 測試；實機 **無法確認**。 | 不保證無障礙手勢可用性。P2。 |
| 7 | 起點／終點選擇：`Nb2fMapActivity.java`、`activity_nb2f_map.xml` | **部分完成**。兩個 Spinner 可選 map node，預設西側電梯口→飲水機。 | 路徑整合測試；實機 **無法確認**。 | 所有 node 都暴露給使用者，含非目的地節點；沒有可讀的 POI 搜尋。P1。 |
| 8 | A* 路徑規劃：`AStarPathFinder.java`、`Graph.java`、`Route.java` | **已完成（靜態圖路徑範圍）**。以 edge 距離與 Euclidean heuristic 搜尋。 | `AStarPathFinderTest`、`Nb2fMapIntegrationTest`、`PathFinderTest`；JVM 通過。 | 不支援動態障礙、可近用偏好、轉彎代價或即時重規劃。明天 P0 驗證 NB B2 資料是否符合實景。 |
| 9 | 地圖節點與障礙物：`nb2f/map.json`、`source-floorplan.json`、`Nb2fRouteSafetyReviewer.java` | **部分完成**。路網 node/edge 與柱、樓梯、兩段牆的 advisory rectangle 檢查存在。 | NB B2 safety／floor-plan tests；JVM 通過。 | 障礙物不是 Graph 的通用可走區模型；未涵蓋動態障礙、使用者寬度和完整牆面。P0 現場量測。 |
| 10 | QR Code 掃描與定位：`QrScanActivity.java`、`QrLocationResolver.java` | **部分完成**。Google Code Scanner 可回傳 QR 字串；`home_test` 的 `QR001→A`、`QR002→C` 可解析。 | `QrLocationResolverTest`、一般流程測試；實機 **無法確認**。 | NB B2 `qr_points.json` 是空陣列，故不能在 NB B2 定位。明天 NB B2 QR 定位為**暫時無法測試**；可 P2 測 home_test scanner。 |
| 11 | ARCore 即時相機追蹤：`ARCameraPreviewRenderer.java`、`ArTrackingTestActivity.java` | **部分完成**。會請求 ARCore/相機、啟動 Session、顯示 TRACKING/PAUSED。首頁「AR 追蹤」。 | formatter 單元測試；實機 **無法確認**。 | 無裝置相容、長時間穩定或 NB B2 實測證據。P0。 |
| 12 | ARCore Pose：`ArTrackingTestActivity.java`、`ArTrackingDisplayFormatter.java` | **部分完成**。讀 camera pose 與相對 heading。 | `ArTrackingDisplayFormatterTest`；實機 **無法確認**。 | 明確是相對 ARCore 值，非 NB B2 map coordinate / 羅盤 heading。P0 採集 reset/漂移資料。 |
| 13 | 視覺地標教學與影像採集：`LandmarkTeachingActivity.java`、`VisualMapCollectionActivity.java`、`LandmarkRepository.java`、`VisualMapRepository.java` | **部分完成**。ARCore CPU image 可保存 JPEG、ORB descriptor、品質與 metadata；視覺採集可存 AR pose 資料。 | repository／coverage tests；實機 **無法確認**。 | 固定地標必須明確填入已量測 map x/y/heading 才可定位候選；還未連到定位。P0/P1 取得現場資料。 |
| 14 | ORB 特徵：`OpenCvLandmarkEngine.java`、`OrbFeatureSet.java` | **部分完成**。OpenCV 初始化、JPEG→ORB descriptors，選用 CLAHE。 | 沒有直接 engine 成功率單元測試；實機 **無法確認**。 | 特徵數與閾值尚未針對 NB B2 校正。P1。 |
| 15 | RANSAC 幾何驗證：`OpenCvLandmarkEngine.compare()`、`RecognitionSettings.java` | **部分完成**。BF/Hamming、Lowe ratio、homography RANSAC、inlier 判定。 | `RecognitionStabilizerTest` 僅測穩定器，不直接測 OpenCV/RANSAC；實機 **無法確認**。 | 不等同位置確認；P1 以真／假目標、不同角度測 false positive。 |
| 16 | 視覺地標辨識：`LandmarkRecognitionActivity.java`、`RecognitionStabilizer.java` | **部分完成**。每約 700 ms 取 frame，比對本機教學樣本，三次連續 accepted 才顯示／可 TTS。 | stabilizer 與 repository tests；實機 **無法確認**。 | 僅回傳 image candidate，不更新位置或導航。P1。 |
| 17 | 即時位置更新 | **未完成**。沒有 `LocationState`、indoor location manager 或 marker→map transform。 | 無。 | **暫時無法測試**為導航位置更新；明天只採集日後建立此功能所需資料。 |
| 18 | 導航路線進度更新 | **未完成**。沒有 current segment、arrival 判定或位置驅動 UI。 | 無。 | **暫時無法測試**。 |
| 19 | 轉彎提示與語音導航：`NavigationEngine.java`、`NavigationInstruction.java` | **部分完成**。可從靜態 Route 產生 START／直行／左右轉／U-turn／ARRIVED「預覽」文字。 | `NavigationEngineTest`；JVM 通過。 | 未接 TTS、位置、方向或 NB B2 live flow；不可作實際行走指令。明天僅可 P2 核對紙上預覽。 |
| 20 | 偏離路線偵測 | **未完成**。找不到 route deviation / confidence / STOP_FOR_SAFETY 實作。 | 無。 | **暫時無法測試**。 |
| 21 | 重新規劃路線 | **未完成**。可手動再次呼叫 A*，但沒有偏離後重規劃流程。 | 無 integration test。 | **暫時無法測試**。 |
| 22 | 離線使用：assets、`LandmarkRepository.java`、`VisualMapRepository.java` | **部分完成**。地圖與地標資料可本機讀寫；ARCore、SpeechRecognizer、Google scanner 仍依裝置服務。 | repository tests；實機 **無法確認**。 | 不可宣稱全 App 離線。P2 測飛航模式下地圖／已存地標。 |
| 23 | 資料保存與重新載入：`LandmarkRepository.java`、`VisualMapRepository.java` | **部分完成**。external app files 下保存 objects、樣本、features、logs；visual samples 可 export ZIP。 | `LandmarkRepositoryTest`、`VisualMapRepositoryTest`；JVM 通過。 | 尚未以實機重啟驗證與檢查 export 檔。P0/P1。 |
| 24 | Android 手機實機執行 | **無法確認**。專案可 JVM 編譯／測試。 | 45 JVM tests 通過；沒有 instrumentation/Pixel 6 Pro 執行證據。 | 明天 P0：安裝 debug APK、授權 camera/mic、開啟 ARCore。 |

## NB B2 路線核對

### 目前資料與計算結果

`app/src/main/assets/maps/nb2f/` 存在、manifest version 為 1.1，JVM 整合測試可以解析。它是專案內唯一對應海報 NB B2 平面的包，雖然 package ID / manifest name 仍沿用 `nb2f` / `NB 二樓`。

| 項目 | 程式實際內容 | 判定 |
|---|---|---|
| 起終點 | `elevator_w` `(0.0, 1.7)` → `water` `(90.84, 2.285)` | 符合需求。 |
| 主線 | `north_corridor_w` `(1.5,1.7)` → `north_corridor_mid` `(67.4,1.7)` → `north_corridor_e` `(89.4,1.7)` → 飲水機 | 與海報的北側直行、末端轉向意圖一致。 |
| A* | `AStarPathFinder` 從 graph 邊計算，不是 hard-coded；主線 90.954 m。 | 測試已確認。 |
| 備援 | 舊南側 `corridor_w → stairs_w → corridor_mid → exit_mid → corridor_e → water` 邊仍在。 | 保留，92.507 m。 |
| 不必要繞路 | 新主線比備援少 1.553 m，且前三段共線；末段朝飲水機轉向。 | 資料層面無額外繞路。 |
| 比例／座標 | 公尺座標與 image mapper 均有 JVM test；平面尺寸 92.3×13.96 m。 | 對 JSON/SVG 內部一致；不等於實景量測已驗證。 |
| 障礙 | P1–P9、兩座樓梯、北側主牆、東側牆在 reviewer 中。 | 僅 advisory geometry，不是完整安全模型。 |

### 安全界線

已確認的是「北側走道區域可通行」，不是視障導航安全認證。模型對新路線未測得與 modeled obstacle 的相交；但末端最小 modeled clearance 為 **0.26 m**（東側牆）。尚缺走道淨寬、飲水機前轉向空間、使用者/輔具包絡、臨時堆物、人流、定位誤差與標記穩定性。

## 測試現況

2026-11-10 執行：`./gradlew testDebugUnitTest` → **BUILD SUCCESSFUL**，45 JVM 測試。測試集中於純 Java 邏輯、資料解析與 repository；沒有 Android UI、相機、ARCore、OpenCV 實際影像、TTS/STT 或實機自動化測試。

## 回家後的主要開發缺口

1. 為 NB B2 加入經量測的 QR 或 AR marker map pose/heading，建立 marker→map 定位。
2. 建立 `LocationState`/confidence、tracking loss、relocalization、route deviation、`STOP_FOR_SAFETY`。
3. 建立 `MapArTransform`、AR reposition/recalibration，之後才考慮 AR arrow。
4. 將 NB B2 路徑與 `NavigationEngine`、TTS 接到可信位置／朝向；不能直接將預覽變成行走指令。
5. 將現場數據變成 JSON/測試 fixtures，並補 Android instrumentation／實機回歸測試。
