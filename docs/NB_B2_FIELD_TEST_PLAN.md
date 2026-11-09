# NB B2 現場測試計畫 — 2026-11-11

裝置：Pixel 6 Pro。地點：實踐大學 NB 大樓 B2。  
原則：此計畫採集資料與驗證原型，**不指示任何人依 App 獨立行走**；持續使用既有行動輔具與同伴協助。任何定位/追蹤不確定時停止移動並記錄結果。

## 出門前（20 分鐘）

- 建置並在 Pixel 6 Pro 安裝目前 debug APK；確認使用的是 `/Users/PaulLiu/AndroidStudioProjects/IndoorAssist`。
- 帶：USB-C 充電器/行動電源、傳輸線、筆記或量尺/雷射測距儀（如有）、列印或離線儲存 NB B2 平面、貼紙/可辨識地標、QR001/QR002 測試碼、耳機（可選）、清潔鏡頭用品。
- 確認可用儲存空間、電量 80% 以上、相機/麥克風權限、Google Play Services for AR 可啟動；記錄 App 版本、手機 OS、時間、光線與網路狀態。
- 不要把 NB B2 空的 QR resource 當作可定位功能；明天若量測 QR 位置，只記錄資料，回家後再加入 JSON。

## 優先順序

| 優先 | 目的 | 為何必須在現場 |
|---|---|---|
| P0 | 主線與樓梯區幾何、終點轉向空間、Pixel ARCore tracking/Pose、可用地標及採集資料、APK/權限 | 都依賴 NB B2 實際場景，回家無法補測。 |
| P1 | ORB/RANSAC 各光線辨識、資料保存/重載、TTS/STT、地圖 UI | 有助於後續整合，可用現場環境取得有價值樣本。 |
| P2 | `home_test` QR scanner、離線模式、靜態 route instruction preview、全 UI 操作 | 可部分在校外或回家補測。 |

## A. 地圖與路線（P0，25–35 分鐘）

**目的**：確認 JSON 主線與海報／實景一致，並取得尚缺的幾何資料。

- App 操作：首頁 →「NB B2 地圖」→ 保持起點「西側電梯口」、終點「飲水機」→「顯示路線」→縮放查看每個 waypoint。
- 位置：西側電梯口、北側柱列走道中段、東端飲水機前。
- 器材：手機、平面圖、捲尺或雷射測距儀、筆記；同行協助者。
- 記錄：西側電梯中心/可安全出入口、P1–P9 面向走道邊緣、北牆至柱列的實際淨寬（至少西/中/東三處）、`x=67.4` 的實際參照物、飲水機前最後轉向可用空間、固定障礙/門扇/堆物、照片與測量基準。
- 預期：黃色路線位在北側牆與柱列間，不穿過柱或牆；到飲水機前才轉向。
- 成功：人工以量測和照片確認四個 JSON route segment 都在可通行區；終點可接近但不碰撞。
- 失敗：路線跨越實體、走道過窄、終點轉彎不可行，或 `map.png` 視覺對不上。保留全景、近景、尺規照片、實測座標與偏差方向；不要在現場臆改 JSON。

## A-1. 樓梯區域、平台與平面通行量測（P0，35–50 分鐘）

**目的**：把 NB B2 兩個既有樓梯區域附近的「平面可通行處」、「樓梯梯段／障礙或禁止處」與未確認處分開記錄，供後續地圖資料建模。這不是將樓梯加入目前單層 A* 導航。

- 位置：現有平面圖標示的西側樓梯區與東側樓梯區；每個樓梯的入口、平台、相鄰主走道、樓梯下方或凹入空間（如實際存在且可安全接近）。
- 器材：Pixel 6 Pro、捲尺或雷射測距儀、離線平面圖、直尺／高度量測工具（若要量淨高）、筆記與同行協助者。
- 操作：
  1. 從主走道向每個樓梯入口接近，但不要以 App 指引行走。
  2. 對每個入口與平台建立一筆量測紀錄，拍攝「從主走道看樓梯」及「從樓梯看主走道」兩個方向。
  3. 量可平面行走區的長度、寬度與最窄淨寬；以牆角、柱邊或現有 map 座標可對應的固定物作為基準。
  4. 描出不可通行邊界：第一階起始線、梯段邊、扶手、柱子、突出的消防／設備／家具、門扇和禁入標示。
  5. 量樓梯第一階／平台與主導航走道中心線或明確走道邊界的距離；如有樓梯下方平面空間，量最低淨高及量測位置。
- 每一區必記欄位：區域 ID、樓梯 ID、照片檔名、量測基準、map x/y（或可重建的相對量測）、長度、寬度、最窄淨寬、最低淨高（適用時）、邊界 polyline／角點、障礙類型、實體通行狀態、導航規劃狀態、量測者、時間與不確定性。
- 預期：可清楚指出哪一塊是可平面通行的連接／平台、哪一塊是梯段或其他障礙、哪些還不能判定。
- 成功：西側與東側樓梯各有入口、平台、最窄處、主走道距離及完整照片／尺寸；所有未量測部分維持 `UNVERIFIED`。
- 失敗／中止：現場封閉、過度擁擠、無法安全接近、量測基準不明或照片不足。不要猜測尺寸；記錄原因、可見邊界、照片與後續需補測項目。

### 後續地圖資料規格建議（僅建議，明天不修改正式 JSON）

每個區域須有兩個獨立欄位，絕不能只用一個 `blocked` 取代兩種意義：

```json
{
  "id": "stair_w_landing_01",
  "kind": "landing",
  "physicalStatus": "WALKABLE",
  "navigationPlanningStatus": "BLOCKED",
  "verification": "MEASURED",
  "geometry": {"polygon": [["measured x", "measured y"]]},
  "measurements": {
    "lengthMeters": "measured",
    "widthMeters": "measured",
    "minimumClearWidthMeters": "measured",
    "minimumHeadroomMeters": "measured when applicable"
  },
  "obstacles": ["handrail", "first_riser"],
  "evidence": {"photos": ["filename"], "measuredAt": "timestamp"}
}
```

- `physicalStatus` 只可為 `WALKABLE`、`BLOCKED`、`UNVERIFIED`：表示人在現場能否**平面**通行；梯段、牆柱、封閉區或危險突出物通常為 `BLOCKED`，未量測就是 `UNVERIFIED`。
- `navigationPlanningStatus` 也獨立記錄 `WALKABLE`、`BLOCKED`、`UNVERIFIED`：表示目前導航系統是否可以把此區放入 route graph。
- 現階段樓梯**梯段**必為 `navigationPlanningStatus: BLOCKED`，不加入正式 A*。若實體上可供人走，仍可如實寫 `physicalStatus: WALKABLE`，並以 `kind: stair_flight` 保留其未來跨樓層屬性；不可誤寫成永久封閉。
- 平台／樓梯旁的平面走道只有在量測確認後才可標 `physicalStatus: WALKABLE`；在定位、安全緩衝與跨樓層策略完成前，可仍將 `navigationPlanningStatus` 保持 `BLOCKED` 或 `UNVERIFIED`。
- `BLOCKED` 必附原因（例如 `wall`、`pillar`、`handrail`、`first_riser`、`temporary_obstacle`、`restricted_access`）及照片。不要捏造 polygon、尺寸或狀態。

## B. ARCore 相機追蹤與 Pose（P0，20–30 分鐘）

**目的**：確認 Pixel 可啟動 ARCore、NB B2 光線下是否長時間維持 TRACKING，並量化相對 pose 漂移/重置現象。

- App 操作：首頁 →「AR 追蹤」→允許相機／ARCore 安裝→站定 10 秒→沿主線在同伴陪同下短距離移動、停下、轉身、回到同一點；每段都截圖 tracking state、position、heading、failure reason。
- 位置：西電梯口、北側走道中央、飲水機前；另取一個低光／反光位置。
- 器材：Pixel 6 Pro、行動電源、紙筆；不可依畫面行走。
- 記錄：每段起終點、距離（量測）、AR tracking state/failure reason、pose/relative heading 截圖、開始/結束時間、手機持握高度/方向、光線、是否被人遮擋。
- 預期：畫面出現 TRACKING 與相對 pose；失去追蹤時顯示 PAUSED/原因。
- 成功：每個代表位置能進 TRACKING，且相同站點短時間重複量測不頻繁 reset；這不代表 map 定位成功。
- 失敗：無法安裝/啟動、長時間 PAUSED、camera unavailable 或 pose 跳動。保留截圖、螢幕錄影、Logcat（篩 `ARCore`、`IndoorAssist`）、環境描述。

## C. 視覺地標教學與影像採集（P0/P1，45–60 分鐘）

**目的**：建立可重現的 NB B2 離線樣本庫，為後續 marker/localization 設計提供資料；不是立即定位。

- App 操作：首頁 →「視覺地標」→「教學模式」。每個固定、非反光、長期存在的候選地標建立一個物件；對固定地標，僅在 map x/y/heading 已量測時勾選「已量測」。每個候選拍 10–20 張不同距離/角度／方向；再用首頁「視覺採集」建立相對 AR pose 樣本（8 個相對方向為目標）。
- 位置：西側電梯口、P1/P4/P7 附近、走道中段、飲水機前；優先選標誌、消防栓、固定門牌或高紋理物件，避免純白牆/可移動物。
- 器材：Pixel、量尺/平面、標籤表；必要時小型補光燈但須標記。
- 記錄：地標名稱、實際位置、面向、map x/y/heading 的量測方法與誤差、每張樣本距離/角度/光線、app 的 brightness/blur/ORB keypoints、tracking state、capture reason、照片檔名。
- 預期：樣本保存，`valid_for_recognition` 可為 true；定位候選只在座標＋heading 已量測且 tracking/品質合格時才可為 true。
- 成功：至少 3 個固定候選、每個 10+ 可辨識樣本；每個預定站點盡量有 8 向資料，並能在重開 App 後看到物件/樣本。
- 失敗：`CAMERA_IMAGE_UNAVAILABLE`、`TRACKING_UNAVAILABLE`、`FEATURE_INSUFFICIENT`、儲存失敗。保留 debug 畫面、原始 JPEG/descriptor/log，勿因失敗刪除診斷樣本。

## D. 光線與辨識（P1，30–45 分鐘）

**目的**：用真實 NB B2 的光照、角度、距離評估 ORB+RANSAC 候選辨識。

- 前置：完成 C，至少有一個 10+ 樣本的物件。
- App 操作：首頁 →「視覺地標」→「辨識模式」；依序在明亮、一般、低光、逆光/反光（若安全）位置測同一地標，切換 CLAHE，必要時勾 TTS。
- 位置：各地標原位置；每條件至少 5 次真目標與 5 次非目標/相似背景。
- 器材：Pixel、測試紀錄表、補光燈（可選）。
- 記錄：距離、視角、亮度情境、CLAHE、query keypoints、good matches、RANSAC inliers、accepted、穩定三連次與 TTS 是否發生；辨識 log。
- 預期：同一物件在可接受條件下三次穩定 accepted 才顯示／播報；不應把背景當位置。
- 成功：整理各條件成功率與 false positive；結果可重開後在本機 log 查看。
- 失敗：false positive、完全無特徵、TTS 重複／不播報。保留辨識 log、截圖/錄影與樣本 ID。

## E. QR Code 定位（NB B2：暫時無法測試；P2 home_test：10–15 分鐘）

**原因**：`assets/maps/nb2f/qr_points.json` 為空，掃到任何 QR 都不會產生 NB B2 node 定位。

- 可做的 home_test 煙霧測試：準備 `QR001` / `QR002` 可掃描影像；首頁「QR 測試」或「一般導航 V1」→掃碼，確認 scanner 回傳、`home_test` 的 QR 可解析到 A/C。
- NB B2 現場可採集：選擇未遮擋、固定、可安全接近的 QR 安裝候選點；量測 map x/y、牆面 heading、貼放高度、預計 node ID、掃碼距離／角度與光線。只記錄，回家後才寫入 JSON。
- 失敗時保留：scanner error、QR 照片、尺寸、距離、Logcat。不要把 home_test 成功誤記為 NB B2 定位成功。

## F. 語音輸入與 TTS（P1，15–20 分鐘）

**目的**：檢查裝置權限、台灣繁中 TTS、噪音下 STT；不是 NB B2 導航驗收。

- App 操作：首頁「視障輔助導航」→允許麥克風→依提示說 home_test 已有別名（例如「入口」、「客廳」、「開始」）；另以地圖/視覺辨識頁確認 TTS。
- 位置：較安靜區與典型走道人流噪音區。
- 器材：Pixel、耳機（可選）、分貝/噪音主觀紀錄。
- 記錄：說話詞句、辨識文字/是否選對節點、重試次數、TTS 音量/可懂度、網路狀態、背景噪音。
- 預期：可聽見繁中提示、流程可到 AR marker scanner。
- 成功：安靜環境連續 5 次命令可完成目的地＋開始流程；噪音結果另記。
- 失敗：permission denied、recognizer unavailable、TTS unavailable 或誤判。保留畫面、Logcat、時間與噪音條件。

## G. 導航整合（暫時無法測試為真正導航）

目前不存在 NB B2 QR/marker → map pose → confidence → route progress → TTS/haptic → deviation/replan 的整合。不得把 A* 地圖預覽或 AR relative pose 當作整合導航測試。

可做的 P2 靜態展示：在 NB B2 地圖頁選西側電梯口→飲水機，確認 A* route 90.954 m；`NavigationEngine` 的純 Java 測試已驗證靜態轉向文字生成。這不是現場安全導航驗收。

## 現場資料回收與備份（10 分鐘）

1. 回到宿舍前，將 Pixel 的 `Android/data/com.example.indoorassist/files/Pictures/visual_landmarks/` 與視覺採集 export ZIP 複製到電腦與另一份備份。
2. 匯整照片、影片、**樓梯區域量測表**、Logcat 與測試時間線；檔名含日期、站點、方向、條件。
3. 將「量測事實」與「推定值」分開標記；未量測資料維持 `UNVERIFIED`。
