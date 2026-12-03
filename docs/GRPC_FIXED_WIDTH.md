# gRPC UTF-8 定長欄位組包

規格日期：2026-12-01。僅修改 Post Bubi，不修改 tx-control、NIS 或 Gateway。

目前 UI 已依 [格式庫與填值工作台](GRPC_FORMAT_LIBRARY.md) 拆分格式設計及測案填值。本文描述共用組包規則；舊扁平配置仍相容。

## 第一階段範圍

- 一般 gRPC Request 可選擇 UTF-8 定長欄位模式，預設關閉；舊明碼、Base64、HTTP、gRPC BUR 行為不變。
- 每筆 Request 保存 `grpcFixedWidth`：`enabled`、配置名稱及有序 `fields`。每欄包含唯一 key、顯示名稱、CHAR / NUMBER、length、decimal 與字串 value；新版另有 `layout`、`textFormatId`、`textFormatVersion`。設定隨保存、複製、Workspace / Collection / Request ZIP 保留，不改 ZIP schema；Text 格式庫另存 H2 新表。
- 僅內建固定 REQ_LABEL_FSAP 44 欄 / 168 bytes，Text 為使用者格式，沒有預建業務格式。Z2401..I 是本機資料的範例：38 欄 / 508 bytes，加 Label 共 82 欄 / 676 bytes；原先 39 欄舊測案仍保留完整快照可執行。Z2401 schema 僅作測試 fixture，不包入 JAR、不啟動補建、不提供 preset API；本機格式由既有測案一次性另存至 H2。範例來自本次提供的目錄版本，不宣稱適用所有部署版本；order=69 明確固定為 BONDNO → NAME。不載入或執行使用者 Java，不加入 NIS / tx-control 依賴。
- 在獨立「電文格式」頁新增、刪除及上下移動 Text 欄位；測案只選取快照、填值，不直接改 schema。固定 Label 不可改定義。格式更新 / 刪除不改既有測案，不提供跨 Request 動作規則模板。
- 第一階段只支援 UTF8 + TEXT + 啟用 Base64。BUR / BIG5、帶正負號數字、VO 原始碼自動匯入與任意 posfg / array 結構列為後續候選，不在此版默默推斷。

## 操作

2026-12-03 已實作：從 Body 帶入可選 UTF-8（預設，既有行為）或 BUR。BUR 將明碼 data 無損轉回 BUR bytes，按欄位 byte 長度切分，再逐欄解碼；檢查整段字串轉碼往返、每欄 BUR bytes 往返及 UTF-8 表示是否可無損輸入。長度、邊界、轉碼或 NUMBER 不合法皆整筆拒絕，不覆寫草稿。Text NUMBER 空白不自動補零；固定 Label 的既有數字／空白 wire 相容政策保留。來源選擇僅作用本次帶入、不保存至測案，不改送出 UTF-8、Batch、CLI、原始 Body 或 charsets；BUR 帶入後的欄位若無法符合 UTF-8 組包長度，預覽與送出仍應明確拒絕。無法由文字證明其與未知原始 bytes 一致，只有字串轉碼往返檢查。詳細驗證與進度記於 DEVELOPMENT_PROGRESS.md。

1. 在一般 gRPC Settings 勾選「UTF-8 定長欄位組包」，同時啟用 Base64；Body 可切換「欄位」與「JSON」。JSON 保留整份 gRPC envelope，data 在執行時由欄位產生。
2. 先在「電文格式」新增並保存 Text，或從既有測案「另存 Text 格式」；Body 選取已保存的 Text 後，分 Label / Text 填值。欄位值支援 `{{variable}}`；欄位清單可搜尋，顯示起訖 byte，長清單在內容區捲動。格式庫不保存測案值。
3. 「從 Body 帶入」選 UTF-8 或 BUR 來源後，驗證現有 data 的總長、選定編碼的欄位邊界與 NUMBER 格式，全部正確才更新欄位；不得自動修剪或補整份錯誤電文。只匯入明碼，不嘗試猜測 Base64。
4. 預覽只呼叫本機組包 API，不連目標、不寫 History、不預留序號；顯示總 byte 數、每欄位置、原始使用量與補值量，以及組包後 data。
5. 單次送出沿用「準備 → 更新規則值 → 儲存 → 正式發送」；Batch 沿用預留 N 筆並送出原始快照，停用規則仍會組包。CLI run-grpc 讀取同樣配置。停用定長模式後沿用 JSON 原始 data，不自動把解析過的 Environment 寫回原始 Body。

### 將本次中文測案切換為定長模式

1. 先複製原測案，保留原始版本。以下只處理已確認的 `NIS-Z2401_TEST01_中文`，不是對所有電文通用的修復。
2. 在原 JSON `payload.data` 中，移除 NAME / BRNM 區塊之後、BRNO `027` 緊前方的兩個多餘空白。原始長度 678 bytes，修正候選為 676 bytes；不要刪除中文字或其他欄位的空白。
3. 先確認格式庫已保存使用者的 Z2401..I（沒有時由既有快照另存）。勾選定長組包，Body 選 Z2401..I，按「從 Body 帶入」。新版嚴格驗證並一次帶入 82 欄；Label 的數字 / 空白 wire 值原樣保留。舊 39 欄測案不自動修改，可明確按「拆分固定 Label」後再保存；Label 有未解析變數時拒絕拆分。
4. 按「預覽組包」，確認 676 bytes、NAME=測試零壹、BRNO=027，再儲存。之後修改中文只改欄位值，不再手動管理 data 的 padding。
5. 配置不代填目標 IP / port、gRPC service / method 或 pyheader，沿用原測案；Z2401 的 txcode_fmtid 為 Z2401..I。

開發驗證已以原 ZIP 的唯讀內容、記憶體中的候選修正，通過 import-body → preview byte-for-byte 往返；未更動原 ZIP、未送出至實際目標。

## 組包與驗證

- 後端為權威，單次、三種 Batch、preview、prepare、CLI 共用 codec。先解析 Environment → 逐欄 UTF-8 組包 → 套用 byte 欄位規則 → 驗證欄位邊界 / 型態 → Base64 一次 → Protobuf。前端不另建一套編碼器。
- CHAR.length 是 byte 數，右補 ASCII 空白。禁止控制字元與不完整 surrogate；超長拒絕、不截斷。例：NAME=測試零壹，UTF-8 為 12 bytes，補 68 bytes 至 80。
- NUMBER.length 是整數位數，decimal 是小數位數，總長 length + decimal。只接受非負十進位字串（不接受科學記號或逗號）；空字串視為 0，左補整數零、右補小數零、不輸出小數點。超出整數位或需捨入時拒絕。例：length=2、decimal=4，1.25 → 012500。數值計算不得使用浮點數。
- 固定 Label 的 NUMBER 額外允許恰為 wire 寬度、僅含 ASCII 數字 / 空白的原始值，以保留舊電文及 TXAMT 的隱含小數；Text NUMBER 不放寬此規則。
- 啟用的 byte 規則必須完整落在單一欄位內，不能改變總 byte 長度、切開 UTF-8 字元，或把 NUMBER 改成不合法內容。準備結果只回寫受變更規則影響的欄位值；其他欄位原本的 Environment 模板及 envelope 不變，避免把解析的秘密值保存到無關欄位。
- 執行快照不得重新組包覆蓋準備結果，也不得重複 +1。Batch 原始快照保留配置，逐筆組包並使用對應 sequenceNumber。
- 上限為 256 欄，每欄總長最多 65,536 bytes，總長最多 1 MiB；這些是定長資料安全界線，不是 Batch 次數限制。錯誤只描述欄位 key 與原因，不回顯 value 或記錄額外 request log。
- 輸入的 678-byte 中文測案多出 2 個空白；從 Body 帶入應明確拒絕，不猜測其屬於 NAME 或 BRNM。已另確認去掉 BRNO 前兩個空白後為 676 bytes，但不將這個特殊修復寫成通用規則。

## API

- 不提供預設 Text / Z2401 preset API；透過格式庫 API 管理使用者格式，固定 Label 定義仍由後端提供。
- `POST /api/grpc/fixed-width/preview`：接收 GrpcExecuteRequest，驗證配置並組包，不套用 +1 / DD。
- `POST /api/grpc/fixed-width/import-body`：嚴格依測案快照解析既有明碼 data；舊配置的 LABEL 仍為單一 CHAR，新配置按固定 44 欄解析，不推斷或改寫其業務值。
- 固定 Label / 格式庫 CRUD / 拆分 API 見 `GRPC_FORMAT_LIBRARY.md`。
- `POST /api/grpc/prepare`：既有 body 外增加可選 fixedWidth 準備結果，供 UI 儲存規則預留值。
- execute / Batch 的 GrpcExecuteRequest 增加可選 fixedWidth，缺省或 enabled=false 與舊版本一致。

## 驗收與未完成事項

- Codec：中文字、補值、decimal、溢位、UTF-8 邊界、設定界線、重複 key、模式驗證、Z2401 676-byte roundtrip。
- 真實本機 gRPC bytes fixture：單次與 Batch 取得原始 bytes，驗證 data 不是 Base64 的 ASCII、中文不移位、規則不重複套用、Batch opt-out 與錯誤前置驗證；CLI 同樣驗證。
- 瀏覽器：開關、Text 選取、填值 / 搜尋、嚴格帶入、預覽、送出前儲存、變數不外洩、複製 / ZIP、Light / Dark 與手機捲動；獨立格式頁的設計 / 排序 / CRUD / 快照隔離及既有工作台回歸。
- 建置單一 JAR，實際結果及剩餘驗收更新 DEVELOPMENT_PROGRESS.md。真實 NIS、Windows 與部署版本相容性需使用者驗收，不能以本機 fixture 代替。
- 未取得新授權前不 commit / push，不提交使用者的 ZIP、真實測案值、tx-control/ 或 fsap-gateway/。

最初定長版本以後端 73 項、前端 82 項、7 支瀏覽器腳本共 52 組檢查通過；新版格式庫結果以 DEVELOPMENT_PROGRESS.md 為準。本機 gRPC fixture 檢查真實 `bytes data`（單次、三種 Batch、CLI）；瀏覽器送出使用不可達的本機目標驗證失敗不回退與 UI 快照，不宣稱連通 NIS。截圖位於 `/tmp/post-bubi-fixed-width-screenshots`，涵蓋 1440 / 768 / 375px 的 Light / Dark。

```bash
node --test post-bubi-ui/src/*.test.mjs
./gradlew :post-bubi-api:test :post-bubi-api:bootJar --offline
```

瀏覽器驗收使用 `post-bubi-ui/tests/fixed-width.e2e.mjs`；環境設定沿用 `UIUX_REDESIGN.md` 的隔離 H2 / storage 流程。
