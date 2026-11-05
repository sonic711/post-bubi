# HTTP Raw Headers 批次匯入

規格日期：2026-11-05。先更新規格再實作；未經另行授權不 commit / push。

## 操作與範圍

- 僅 HTTP Request 的 Headers 標題列新增 ClipboardPaste icon，tooltip / accessible name 為「匯入 Raw Headers」，收合時仍可開啟。
- 對話框提供 Raw Headers 多行文字輸入、解析預覽、有效 / 略過 / 錯誤數量、合併 / 取代全部模式及確認匯入；貼上後不立即更動 Request。
- 預設合併：刪除與本次有效輸入同名的既有 Header（不分大小寫），保留其他既有列及 enabled 狀態，再依貼上順序加入新列。貼上內容內的重複名稱保留，不自行以逗號合併。
- 取代全部：確認按鈕明確標示「取代全部」，以全部有效輸入取代既有列；未確認前、取消、Escape 或點擊灰底皆不改動 Request。
- 任一無效列存在或沒有有效 Header 時禁止確認，不部分匯入；錯誤顯示行號與原因，不把憑證等原始 value 放進錯誤訊息。
- 匯入後每列預設啟用、使用新 row ID、展開 Headers 並標記未儲存；不自動儲存或發送。沿用既有排序、啟用 / 刪除、保存、送出前自動儲存、Environment、Batch、cURL 與 ZIP 流程。
- Raw 草稿只在對話框開啟期間保留，關閉後清除。除使用者明確匯入後的 Header 值外，不寫入 local storage、後端、History、log 或 ZIP；不自動讀取剪貼簿、不新增外部依賴。
- 對話框沿用焦點圈限、背景 inert、Escape 與返回觸發按鈕焦點，初始焦點放在文字區。拖選文字後於灰底放開不關閉，只有完整灰底點擊才關閉。

## 解析合約

- 支援 CRLF、LF、CR、空白列、貼上內容最前端的 BOM，以及可選的一列 HTTP request line（如 `POST /api HTTP/1.1`），後者只略過，不改 method / URL。
- 每個普通欄位以第一個冒號分隔 name / value；去除兩側空格 / tab，保留 value 內其他冒號、等號、分號、引號、大小寫及 Environment 模板。允許空 value。
- name 必須符合 HTTP token，欄位名稱前不可有空白縮排；value 拒絕除 tab 外的 ASCII 控制字元與 DEL。非 `name: value`、空 name、非法 name、多行延續及 Response status line 顯示行號錯誤。
- HTTP/2 / HTTP/3 的 `:method`、`:scheme`、`:authority`、`:path` 等冒號開頭 pseudo-header 略過，不當普通 Header 發送，也不覆寫目前請求的 method / URL。
- 下列欄位略過並在預覽列出名稱、行號、原因：`Host`、`Content-Length`、`Connection`、`Proxy-Connection`、`Keep-Alive`、`Transfer-Encoding`、`TE`、`Trailer`、`Upgrade`、`Accept-Encoding`。前述路由 / framing / 連線欄位交給既有 HTTP client，編碼由 client 支援能力決定，避免複製瀏覽器的 br / zstd 後讀不到明碼。此政策只適用本次匯入，不改既有手動 Header 的執行行為。
- Authorization、Cookie、Origin、Referer、User-Agent、Sec-* 及其他有效 Header 保留；Cookie 不以分號或等號拆開。敏感資訊只在目前輸入與預覽顯示，使用者取消後不保留。
- 空值 Header 在既有 HTTP client 維持空字串；cURL 匯出需使用 `--header 'Name;'`，而不是會讓 curl 移除該欄位的 `Name:` 語法。Bash / PowerShell 共用相同處理，既有非空 Header 不變。

HTTP token / 欄位名稱不分大小寫依 [RFC 9110](https://www.rfc-editor.org/rfc/rfc9110.html#section-5.1)；pseudo-header 與連線欄位區分依 [RFC 9113](https://www.rfc-editor.org/rfc/rfc9113.html#section-8.2)。

## 驗證與驗收

1. 單元測試：各換行、空 value、Cookie / Bearer / URL / 帶冒號值、重複名稱、合併 / 取代、不修改來源、pseudo-header / framing 略過、行號、控制字元與無效輸入。
2. 隔離 H2 / storage 的瀏覽器測試：貼上 / 預覽 / 合併 / 取代、取消不改值、未儲存狀態、Headers 收合後匯入、拖曳排序、保存後重新整理與 ZIP roundtrip。
3. 使用真實本機 HTTP 接收端確認順序、重複欄位及 Cookie / Authorization / 空值可送達；cURL 與 Batch 使用同一份匯入資料。只向本機 fixture 發送，不使用真實 Token 或外部服務。
4. 桌面與手機 Light / Dark 的對話框不水平溢位；長 Raw、預覽與錯誤在對話框內捲動，確認按鈕可達。焦點 / Escape / 灰底拖選及取消測試。
5. 重新建置單一 JAR，結果與待確認事項記錄於 `DEVELOPMENT_PROGRESS.md`；Windows 真實瀏覽器剪貼簿操作仍需使用者驗收。

## 使用方式

1. 在瀏覽器開發者工具的 Network，選擇請求並複製 Request Headers 的 Raw 內容。
2. 在 Post Bubi 選擇 HTTP 測案，切到 Headers，按標題列右側剪貼簿 icon「匯入 Raw Headers」。
3. 貼入 Raw 文字，確認有效列與略過原因。若有錯誤，先依行號修正；Cookie、Token 等內容須確認可用於目前目標。
4. 選「合併」或「取代全部」，按確認。匯入只修改目前編輯器，可繼續排序、停用或刪除；按儲存或送出時，才沿用既有流程保存。

## 開發端執行

```bash
node --test post-bubi-ui/src/raw-headers.test.mjs
node --test post-bubi-ui/src/*.test.mjs
./gradlew :post-bubi-api:test :post-bubi-api:bootJar --offline
```

瀏覽器測試沿用 `UIUX_REDESIGN.md` 的隔離 H2 / storage 流程，使用與 Playwright 相容的 Node，設定 `UIUX_TEST_DATABASE=isolated`、`UIUX_BASE_URL`、`PLAYWRIGHT_MODULE` 及必要時的 `CHROME_EXECUTABLE`，執行 `node post-bubi-ui/tests/raw-headers.e2e.mjs`。不得指向正式資料庫；測試會建立並清除自己的 Collection / Environment。

2026-11-05 已完成後端 63 項、前端 69 項、瀏覽器 38 組驗證與正式 JAR 建置。Raw Headers 新增 7 組瀏覽器情境，使用真實本機 HTTP、Bash cURL 及 Batch，不模擬傳輸回應；含原生瀏覽器剪貼簿與桌面 / 手機 Light / Dark 截圖。Windows 原生剪貼簿及 PowerShell 的實機執行尚未驗收，詳細結果見 `DEVELOPMENT_PROGRESS.md`。
