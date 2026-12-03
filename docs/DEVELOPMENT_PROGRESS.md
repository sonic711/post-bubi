# Post Bubi 開發進度

最後整理日期：2026-12-01

本文只記錄目前可用狀態、驗證方式與已知限制。歷史異動由 Git commit 保存，不在此重複累積逐輪開發日誌。

## 整體狀態

Post Bubi 已達到可供單人日常使用的 HTTP、gRPC unary 與 gRPC BUR 測試工具階段，可打包成單一 JAR 並部署到離線主機。現有功能以穩定、維護與使用者體驗為優先，暫不擴充新的協定類型。

| 領域 | 狀態 | 驗證依據 |
| --- | --- | --- |
| Java 17 + Spring Boot + Vue 3 專案 | 完成 | `:post-bubi-api:bootJar` |
| 單一 executable JAR | 完成 | UI、TBConvert、CodeTable 均包含於 JAR |
| H2 持久化 | 完成 | Workspace 整合測試 |
| Collection / Folder / Request | 完成 | CRUD、Collection 排序與改名、跨 Collection Request 移動、複製、刪除整合測試 |
| HTTP request | 完成，Cookies 與 Raw Headers 待使用者實機驗收 | GET/POST、headers 與 Raw 批次匯入、Cookies、body、form-data、history、timeout 與取消整合測試 |
| gRPC unary | 完成 | reflection、本機 proto、timeout、取消與可選 `payload.data` UTF-8 Base64 編碼整合測試 |
| gRPC UTF-8 定長組包 | 自動化與 JAR 完成，待實際目標驗收 | Z2401 / 676 bytes、逐欄編輯、preview / 嚴格帶入、中文 byte padding、decimal、規則、單次 / Batch / CLI；見 `GRPC_FIXED_WIDTH.md` |
| Label / Text 電文格式庫 | 自動化與 JAR 完成，待使用者操作驗收 | 獨立格式頁、H2 CRUD / 複製 / 版號衝突、單一 Text ZIP 匯出匯入與同名改名、固定 Label 44 欄 / 168 bytes、Text 快照選取與填值、舊配置明確拆分；見 `GRPC_FORMAT_LIBRARY.md` |
| gRPC BUR | 自動化完成，TOTA BOX 待真實目標驗收 | MCS / TOTA BOX、可選 TCPIP packed BCD 長度、preview、單次 / 三種 Batch、TBConvert、內建 CodeTable 與取消機制 |
| Proto 管理 | 完成 | upload、list、inspect、ZIP import/export 測試 |
| Workspace / Collection / Request ZIP | 完成 | schema v3、單一 Request 最小封存、指定位置匯入、資源與 Proto ID 重映射、舊版相容 |
| Response 工具 | 完成 | JSON 上色、headers、info、history、base64 decoded、BUR 解碼與本次瀏覽暫存 |
| Light / Dark 與響應式 UI | 改版完成，待使用者驗收 | 全域列、緊湊工具列、搜尋樹、窄版抽屜、分頁鍵盤操作、對話框焦點管理、Sidebar / Response 調整與捲動回歸；見 `UIUX_REDESIGN.md` |
| Environment variables | 完成 | CRUD、`{{variable}}`、獨立 ZIP 匯入匯出與複製 Environment |
| JAR 同層 log 與關閉開關 | 完成 | bootJar 與啟動參數驗證 |
| 離線 Maven repository task | 完成 | `zipOfflineMavenRepo` 與 `--offline` 流程 |
| Maven POM 產生 | 完成 | `maven-publish`、`generatePomXml` 與離線 POM 產物驗證完成 |
| 完整依賴 POM | 完成 | compile、runtime、test 與 Gradle buildscript POM；總 task 與 Maven 離線驗證完成 |
| HTTP / gRPC / gRPC BUR 批次執行 | 自動化與 JAR 驗收完成，待目標系統使用者驗收 | 三種協定皆有 H2 Batch Run / Item、三種模式、總筆數無固定 100 筆上限、依 Request 與協定分隔的可選擇歷程、CSV 匯出（包含每筆發送與完成時間）、完成記錄清除、項目結果分頁、期限/手動取消；最大併發仍為 100 |
| HTTP 轉 cURL 匯出 | Bash 實測完成，待 Windows 實機驗收 | Bash/zsh 實際執行測試、PowerShell 格式與跳脫測試、Environment 模板/已解析值、form-data file placeholder 與本機剪貼簿複製 |
| Headless gRPC CLI Phase 1 | 完成 | `run-grpc` 讀取匯出 ZIP、精確選取一般 gRPC unary Request、Environment / `--var`、archive proto、JSON output 與非 Web `java -jar` 執行 |
| Request 自訂欄位規則（A） | 還原完成，待使用者驗收 | HTTP JSON Pointer、gRPC UTF-8 byte、BUR 字元範圍、顏色 / 標示 / 遞增 / 今日 DD、Batch 停用、舊旗標相容、保存 / 複製 / ZIP / CLI |
| 一般 gRPC BUR Response（B） | 還原完成，待使用者驗收 | `charsets=BUR` Base64 bytes → TBConvert UTF-8、Body 回填與原始值 tooltip、Decoded 個別錯誤、Batch 保存 |

## 下一階段

2026-12-03 已依 GRPC_FIXED_WIDTH.md 完成「從 Body 帶入」來源 UTF-8 / BUR 選擇；BUR 依轉回的 BUR bytes 切分，僅改匯入、不改送出。隔離驗證使用者 Z2402 原始 BUR 510 bytes 轉成 514-byte UTF-8 明碼，搭配使用者提供的全 CHAR Text 格式成功帶入 62 欄，NAME / BRNAME / ADDR / TYPE / MAIL 正確；原始檔與測案不修改、不連目標。原測案快照的 BCSSNO 為 NUMBER，原始值為空白，會拒絕帶入，需使用者確認欄位型態與目標規格，不自動補零。後端 84 項、前端 85 項、10 支瀏覽器腳本共 70 組檢查通過；離線 JAR 成功。下一步請使用者選 BUR 從 Body 帶入並確認欄位；送出仍為 UTF-8，真實目標 / Windows 待驗收。本次已取得使用者提交及推送授權；後續新異動仍須另行取得同意。

2026-12-01 已完成單一 Text 格式 ZIP 匯出匯入，僅攜帶 schema、不帶 value / Label / 來源 id，重名自動改為「匯入 N」，既有快照不變。畫面導覽、無障礙名稱、文件與測試已由「組包格式」更名為「電文格式」，網址不變。全量後端 83 項、前端 85 項、9 支瀏覽器腳本共 66 組檢查通過，正式 JAR 已以 --offline 重建；新增 6 項後端整合、7 組瀏覽器驗收，涵蓋實際 ZIP 下載 / 重複匯入、大小與結構界線、型態 / 欄位驗證、匯入原子性、Unicode 同名改名、草稿保護、測案快照隔離與 Light / Dark 跨尺寸畫面。驗證皆使用隔離 H2 / 本機 fixture，未對真實目標發送。下一步請使用者到「電文格式」，選取已儲存格式後按匯出 icon，再用左側匯入 icon 驗收；整庫分享與跨版本遷移不在本次範圍。本輪已取得使用者 commit / push 授權，範圍為單一 Text 格式分享與電文格式更名；後續新異動仍須另行取得同意。

本輪停機備份為 `build/backups/post-bubi-before-text-sharing-20261201.mv.db`（忽略、不提交）。分享功能未變更 H2 schema 或既有 Request ZIP 格式，本機 Z2401 格式與測案均不自動改寫；新 ZIP 僅建立獨立 Text 格式。

2026-12-01 依使用者更正：Z2401..I 為一般使用者 Text，不是產品內建格式。已從本機既有測案擷取 38 欄 / 508 bytes 的純 schema 存入 H2，未改寫測案或保存值；內建 / 唯讀 UI、preset API 與執行期資源皆已移除，只有 Label 固定內建。重新驗證後端 77 項、前端 85 項、8 支瀏覽器腳本共 59 組檢查通過，含新環境空格式庫、Z2401 直接編輯 / 刪除後不重建、舊快照 / Batch / ZIP / CLI。以 clean + --offline 重建並檢查正式 JAR，確認不含 Z2401 資源，編譯後 UI 也不含寫死的 Z2401。下一步由使用者刷新「電文格式」頁驗收一般格式操作；真實目標 / Windows 仍待確認。本次已取得使用者 commit / push 授權，提交範圍包含格式庫與 Z2401 資料定位更正；後續新異動仍須另行取得同意。

2026-12-01 已依 [GRPC_FORMAT_LIBRARY.md](GRPC_FORMAT_LIBRARY.md) 完成「格式設計」與「測案填值」拆分。全量後端 77 項、前端 85 項、8 支瀏覽器腳本共 59 組檢查通過，正式 JAR 以 `--offline` 重建。格式頁保存無 value 的 Text schema；測案採固定 Label 44 欄 / 168 bytes + Text 快照。已驗證 CRUD / 複製 / 排序、版號衝突、未儲存提示、改版或刪除不影響測案、嚴格 Body 帶入、舊 Label byte-for-byte 拆分、ZIP / Batch 回歸與不查格式庫的 CLI 真實 bytes。桌面 / 平板 / 手機 Light / Dark 已截圖檢查。下一步請使用者從「電文格式」新增 Text，再回測案選取、填值及從 Body 帶入；舊測案需明確拆分，不會自動改寫。真實 NIS、Windows 仍待驗收。本次已取得使用者 commit / push 授權；後續新異動仍須另行取得同意。

本機資料庫在停機後已備份至 `build/backups/post-bubi-before-format-library-confirmed-20261201.mv.db`（忽略、不提交），新版會自動新增 grpc_text_formats 表。部署其他主機前也應停機備份既有 data 目錄；不能以本機驗證取代正式環境備份與目標連線驗收。

新版預覽已啟動於 `http://127.0.0.1:18080/#/formats`，health 與靜態 UI 檢查正常；既有中文定長測案仍保留 39 欄原快照。另以不保存、不連目標的本機 API 比對舊配置與 82 欄拆分配置，組包結果同為 676 bytes 且逐 byte 一致。

2026-12-01 原始定長版本曾提供 Z2401..I 的 39 欄 / 676 bytes preset（現已改為使用者資料並移除產品預設）。當時後端 73 項、前端 82 項、7 支瀏覽器腳本共 52 組檢查通過，正式 JAR 已以 `--offline` 重建。已驗證真實本機 gRPC bytes、單次 / 三種 Batch / CLI、序號預留、變數保存、複製 / ZIP，以及原始中文 ZIP 的唯讀候選修正 byte-for-byte 往返；瀏覽器亦驗證不可達目標失敗不回退。真實目標與 Windows 待使用者驗收；不修改 NIS、tx-control、Gateway。原始定長與 Cookies 異動已授權推送至 origin、bt；此次授權提交格式庫與後續更正；後續推送仍須另行取得同意。參考專案、資料庫與本機匯出的測案不納入提交。

2026-11-16 新增 HTTP 測案專屬 Cookies。後端 64 項、前端 76 項、6 支瀏覽器腳本共 45 組檢查通過；`--offline` JAR 建置成功。使用隔離 H2 與本機接收端驗證單次、Batch、Bash cURL、同／跨 origin redirect、遮蔽、測案複製與 Request ZIP 往返；使用者可依 [Cookies 操作說明](HTTP_REQUEST_COOKIES.md) 驗收，Windows PowerShell 與真實目標仍待確認。此次異動於 2026-12-01 取得使用者提交及推送授權，與定長組包功能一併提交。

2026-11-05 已完成 HTTP Raw Headers 批次匯入，操作與解析政策見 `HTTP_RAW_HEADERS.md`。已驗證前端解析 / 預覽 / 合併及取代、保存、排序、真實 HTTP / Batch / Bash cURL 與 Request ZIP，並修正 cURL 空值 Header 被當作刪除的問題。後端 63 項、前端 69 項、瀏覽器 38 組通過，正式單一 JAR 已重建；下一步為使用者以實際瀏覽器 Raw 內容驗收，Windows 原生剪貼簿與 PowerShell 執行仍待確認。使用者已授權此次 commit 並推送至所有 remote（`origin`、`bt`）；後續新異動仍需另外取得同意，不修改或提交 `fsap-gateway/`。

2026-10-20 已完成 TOTA BOX 電文及可選 TCPIP 長度自動更新，規格與 A98 / A99 FIX 設定步驟見 `GRPC_BUR_COMPOSER_FEATURE.md`。已驗證單次 / 三種 Batch、保存 / 複製 / Request ZIP、Environment、舊 MCS 相容與正式 JAR；下一步由使用者建立兩筆測案，驗收真實 Gateway / Runtime 的請求與回應。兩份 FIX notebook 本身亦記錄 CANCEL，此次不宣稱修復回程。Windows / 真實目標仍待確認；使用者已授權此次 commit 並推送至 `origin`、`bt`，後續新異動仍需另外取得同意，不修改或提交使用者加入的 `fsap-gateway/`。

三種 Request 已改為正式發送前先更新並保存 +1 / 今日 DD；Batch 開始前預留 N 筆，避免重複加值及晚到回應覆蓋 UI。依 `REQUEST_FIELD_RULES.md` 完成實作與測試，已於 2026-10-16 授權後提交並推送至 `origin`、`bt`（`d0487da`），真實業務資料驗收仍待使用者執行，後續新異動仍需另外取得同意。

JSON 上色 / 原文座標不一致及 cURL 未套用 HTTP 欄位規則已於使用者授權後提交並推送至 `origin`、`bt`（`c7c9937`）；後續新異動仍需另外取得推送同意。

依 `REQUEST_FIELD_RULES.md` 還原 A 全部欄位規則及 B 一般 gRPC BUR 回應解碼，已合併新版 UIUX 與送出前自動儲存；C Windows 離線建置內容不還原。該基準已提交並推送至兩個 remote（`2b5d855`）；後續送出前更新 UI 已另以 `d0487da` 提交，不包含此次 TOTA BOX 擴充。

本次 UIUX 改版已完成實作與正式打包，待使用者依 `UIUX_REDESIGN.md` 驗收。改版前本機 Tag 為 `pre-uiux-redesign-20261015`；該 Tag 不含本次還原的 A/B。本輪不新增協定，因功能還原包含 Java / DTO / CLI 異動，但不修改 H2 schema。

1. 以實際目標系統驗收 HTTP、gRPC unary 與 gRPC BUR Batch 執行、歷程切換、CSV 匯出與已完成記錄清除。
2. 取得 Windows 主機後，將 PowerShell 產生的 `curl.exe` 指令複製並實際執行；目前開發主機沒有 `pwsh`、`powershell` 或 `curl.exe`，不能替代該驗收。
3. 在實際 Linux 主機以匯出的 Collection ZIP 驗收 Headless gRPC CLI，確認目標網路、TLS、Environment 與 proto import dependency。
4. 目前沒有排定新增協定；後續依使用者驗收回饋處理修正，或從既有文件的後續版本候選功能中排定工作。

## 已完成功能

### Workspace

- Collection、Folder、Request 新增、修改與刪除。
- Collection 可由左側拖拉排序，並可由水平三點選單重新命名。
- Folder 與 Request 同層拖拉排序。
- Request 可拖拉至其他 Collection 根層、Folder，或其他 Request 前方；移動後會更新所屬位置與排序。
- Request 複製。
- 未保存內容切換提示。
- HTTP、gRPC unary 與 gRPC BUR 按「送出」時，先在本機準備規則、更新 UI、儲存，再正式執行；支援新 Request 建立與既有 Request 更新並保留排序。準備 / 儲存失敗或內容在等待期間再次變更時停止送出；正式發送失敗、逾時或取消不回退預留值。HTTP History 保留來源動作，不因執行快照的 `NONE` 而遺失遞增設定。
- Workspace ZIP 匯入與匯出，包含 uploaded files 與實際引用的 protos；新版 schema v3 不包含 Environment，仍可匯入 schema v1 / v2 既有封存檔。
- Collection 三點選單可匯出單一 Collection ZIP；匯入後若同名，自動使用「原名稱 匯入 N」，不覆蓋既有 Collection。
- Request 三點選單可匯出單一 Request ZIP，僅保留該 Request、其最小來源 Folder 階層、實際引用的 file / proto；不包含其他 Request、Environment、Response 或 Batch 資料。
- Workspace 匯入 Request ZIP 時會建立來源 Collection 並還原最小 Folder 階層；從 Collection／Folder 三點選單匯入時，Request 會直接加入指定位置，不建立多餘的 Collection 或 Folder，成功後自動開啟該 Request。
- 匯入時會重建 file ID 與 proto ID，Request 的 form-data 與 gRPC / gRPC BUR proto 引用會改為新資源 ID。
- Environment 可獨立匯出與匯入 ZIP，並可複製既有 Environment 後指定新名稱；Collection 與 Request ZIP 不會包含 Environment value。

### HTTP

- Settings 自訂 JSON Pointer scalar 欄位規則；數字字串 / 整數遞增、字串今日 DD、僅標示，規則隨保存 / 複製 / ZIP / HTTP History 載入。JSON array 規則暫不支援。
- GET、POST、PUT、PATCH、DELETE。
- Query params。
- 多列 header key/value、啟用切換、可見拖曳把手與放置提示排序；可由標題旁圖示收合且偏好保存在 browser local storage；列數過多時只有清單內捲動、新增按鈕保持可見，Response Body 不會被推離工作台。
- Headers 標題列提供 ClipboardPaste icon，貼上瀏覽器 Request Headers Raw 後先預覽，有效 / 略過 / 錯誤分開顯示；可合併（同名不分大小寫，以新資料為準）或取代全部，保留輸入順序、重複名稱與空值。HTTP 偽標頭及 Host / framing / 連線 / Accept-Encoding 等由 client 管理的欄位略過並顯示原因。非法列禁止整批匯入，取消不改資料，確認後只更新未儲存編輯器；完整政策見 `HTTP_RAW_HEADERS.md`。
- Cookies 分頁可新增、逐列啟用或刪除，值預設遮蔽並支援 `{{variable}}`。啟用列會組成單一 Cookie header，取代本次執行的同名手動 Headers，但不修改原設定；未啟用時沿用手動 Header。隨測案保存、複製與 ZIP；無跨測案 Cookie Jar，明碼保存與分享注意事項見 `HTTP_REQUEST_COOKIES.md`。
- none、JSON、raw、x-www-form-urlencoded、multipart form-data。
- File upload 與 form-data file reference。
- Timeout 預設 30 秒，可於 Settings 調整為 1 至 300 秒；redirect、忽略 SSL certificate verification。
- 送出後可按取消；前端會停止等待，後端同步關閉對應 HTTP client。
- HTTP 工具列提供批次執行 icon，可設定並行、回應後間隔或完成期限模式；Response 的 Batch 分頁顯示已排程、已送出、進行中、成功、失敗、取消、未送出、總耗時與平均/最快/最慢回應時間，可取消進行中批次並查看項目的發送時間、完成時間、headers/body preview。項目結果每頁最多 100 筆，提供起訖筆數與前後頁切換。
- 已儲存 HTTP Request 的 Batch 分頁會載入同一 `requestId` 的歷程；預設顯示最新一筆，可切換任何已保存 Run 並以前後頁瀏覽，切換至其他 Request 不會混入前一測案結果。未儲存 Request 的批次結果只保留於本次瀏覽。
- 已儲存 HTTP Request 的 Batch 歷程可匯出目前選取 Run 為 UTF-8 BOM CSV，包含每筆項目的 HTTP 結果與保存的 response preview；可清除目前 Request 的所有已完成 Run，進行中的批次會保留。
- HTTP 工具列提供 cURL icon，可產生 Bash/zsh 或 PowerShell 指令並複製到剪貼簿。輸出保留啟用中的 Params、Headers 排序、redirect、HTTPS 憑證設定、timeout 與 Body；form-data file 使用 `@/path/to/file` placeholder。
- cURL 預設保留 `{{variable}}`；若輸出含模板，畫面會提示 Linux shell 不會自動替換，必須套用目前 Environment 或自行替換後才能執行。套用 Environment 時會提示可能包含敏感值。產生與複製完全在瀏覽器內進行，不寫入後端 log、History 或 Batch Result。
- cURL 空值 Header 使用 `Name;`，避免 `Name:` 被 curl 當成移除欄位；Bash 與 PowerShell 格式共用，已用本機接收端實際驗證 Bash 與 HTTP 直接送出的空值一致。
- 新建 HTTP Request 預設略過 HTTPS 憑證驗證；已保存 Request 保留原設定。
- 執行紀錄與歷史 request 載入。

### gRPC unary

- 可選 UTF-8 定長欄位組包（預設關閉），CHAR 按 UTF-8 byte 長度補空白、NUMBER 按整數位 / 小數位補零；超長、非法字元、精度或欄位邊界錯誤會拒絕。獨立「電文格式」頁在 H2 管理 Text schema，可新增、排序、複製或從既有測案另存，格式中不含 value。只有 Label 內建固定，Text（含 Z2401..I）都是可編輯 / 刪除的使用者資料，不隨 JAR 提供或啟動補建。Body 可切換欄位 / JSON，Label / Text 分組填值、搜尋、預覽與嚴格從 Body 帶入；Z2401 範例共 82 欄 / 676 bytes，舊扁平配置相容。測案保存完整快照，格式更新 / 刪除不影響既有測案 / ZIP / CLI。單次與 Batch 共用組包和欄位規則準備流程，原始 envelope 與未受規則修改的模板保持不變。BUR / BIG5 組包與 Java VO 自動匯入不在此版範圍，見 `GRPC_FIXED_WIDTH.md`、`GRPC_FORMAT_LIBRARY.md`。
- Settings 自訂 `payload.data` UTF-8 byte 範圍、名稱、顏色及動作；不可切開多位元字元，執行順序為 Environment → 規則 → 可選 Base64；Headless CLI 同樣支援。
- `payload.*.charsets=BUR` 自動用 TBConvert / CodeTable 解碼為 UTF-8，成功時 Body 回填並保留原始 Base64 tooltip，Decoded 及 Batch 保存個別成功 / 錯誤結果。
- Plaintext 與 TLS。
- TLS certificate verification 關閉選項。
- Metadata。
- JSON request body。
- Timeout 預設 30 秒，可於 Settings 調整為 1 至 300 秒。
- Settings 可選擇將 Body 的 `payload.data` 字串以 UTF-8 標準 Base64 編碼後送出；保存的 Body 保留原始明碼，Environment 變數先解析再編碼。欄位不存在或非字串時阻止送出並回傳結構化錯誤；此選項不影響 gRPC BUR。
- 啟用 Base64 編碼時，Request JSON editor 對 `payload.data` 顯示警示色外框、底色與不佔文字版面的 `BASE64` 標示；tooltip 說明此值送出時會被 UTF-8 Base64 編碼，且不影響文字選取、複製或游標位置。
- 送出後可按取消；後端會關閉對應 gRPC channel。
- 使用 server reflection 取得 descriptor。
- 指定 `protoId` 時使用已上傳 proto，不依賴 target server reflection。
- Proto inspect 後可直接套用 service、method 與 request type。
- 目前只支援 unary method，不支援 client/server/bidirectional streaming。

### gRPC BUR

- 獨立 `GRPC_BUR` request type。
- Target host、port、metadata、TLS 與 timeout（預設 30 秒，可調整）。
- gRPC 與 gRPC BUR Port 可使用 `{{variable}}`；送出前解析為數字並由後端驗證範圍。
- 送出後可按取消，沿用 gRPC channel 中止機制。
- Settings 可選 `TCPIP + MCS + Label + Text` 或 `TCPIP + TOTA BOX + Label + Text`；舊測案預設 MCS，不靜默改寫 Header、Label 或規則。
- TOTA BOX 使用 6-byte Hex 原樣串接；可使用 Environment。TCPIP 長度自動更新預設關閉，開啟時依最終 bytes 更新 6 碼 packed BCD 長度、驗證 Header 識別碼及 999999-byte 上限。
- A98 / A99 FIX 可使用 35 字元 Label 與 15 / 6 bytes Text，Preview 分別為 68 / 59 bytes，沒有 MCS；設定隨保存、複製、ZIP 與 Batch snapshot 保留。
- Settings 改為自訂 Basic Label 字元範圍規則（名稱、顏色、啟用、僅標示 / 遞增 / 今日 DD）；舊 8-14 遞增、37-46 標示、88-89 DD 相容轉換。三種協定 Batch 均可停用欄位規則；BUR 停用時不回退舊旗標，也不前推編輯器。
- 固定長度檢查與右補空白。
- UTF-8/BUR 雙向轉碼。
- Payload hex 與 decoded preview。
- 呼叫 `com.bot.fsap.model.grpc.common.Service/rpcPeriphery`。
- 解析 `PeripheryResponse.payload` 並顯示 BUR 明碼。
- `TBConvert.jar` 與 CodeTable 包入 executable JAR，部署時不需要外部 CodeTable。

### UI/UX

- 品牌色 `#AB005F`、logo 與使用 Post Bubi 圖像的瀏覽器分頁 icon。
- Light / Dark Theme，偏好保存在 browser local storage。
- Request/Response 工作區、狀態摘要與語意色。
- JSON request/response key/value 語法上色與自動排版；Request Body 上色層與文字輸入層採相同字型度量及可捲動範圍，選取、複製與高對比反白行為一致。
- Response JSON path base64 decoded 設定，成功時可在 Body 原欄位直接顯示明碼。
- Collection、Folder、Request 水平三點操作選單。
- Collection tree 提供拖曳把手、來源淡化、放置目標高亮與插入提示，提升拖拉可辨識性。
- Collection 可個別收合與展開，狀態保存在 browser local storage；收合後仍可作為 Request 拖拉目標。
- 側欄樹狀列改用一致的語意圖示：Collection 箱體、Folder 資料夾、Request 文件；主要動作、選單與列編輯操作統一使用 Lucide icon system。
- Request tree 依類型顯示不同圖示與語意色：HTTP 網路地球、gRPC 服務通訊塔、gRPC BUR 二進位資料。
- Post Bubi Logo 已放大，並在窄版維持不擠壓 Theme 切換的尺寸。
- Desktop sidebar 可拖拉調整 220–520px 寬度，縮至 180px 以下自動收合為 64px；收合後向右拖曳分隔列即可展開，無額外收合按鈕。860px 以下維持既有單欄工作台，不顯示桌面拖曳控制。
- 上傳 Proto 後，Proto 側欄預設收合為檔名或數量摘要；展開偏好保存在 browser local storage。
- 使用精細指標的桌面版 Request editor 與 Response viewer 間可拖拉分隔列調整 Response 高度，依實際工作區高度計算範圍且不受瀏覽器縮放影響，設定保存在 browser local storage；觸控窄版維持固定區塊高度。
- Response 以固定標題列與 tabs 加可捲動內容列呈現；Body、Headers、Info、Decoded、History 的長內容只在內容區內捲動。
- Request 的 Params、Headers、Body、Settings 與 gRPC BUR 組包欄位同樣使用 tab 內部捲動；內容過長不會裁切、推開 Response 或依賴整頁捲動。
- gRPC BUR Decoded tab 使用滿版 payload 結果清單；成功解碼的 `payload.*.data` 會回填至 Response Body，保留 decoded 標示與原始 base64 tooltip。
- 已儲存 Request 的最新 Response、錯誤或取消結果會在本次瀏覽期間暫存；切換後可恢復 Response 與最後瀏覽的 Response tab，不寫入 H2、ZIP 或 browser local storage。
- 1280、620、390px 無非預期水平溢位。
- Focus、disabled、reduced motion 與長文字處理。
- Environment 選擇、變數 key/value 管理與送出時模板替換。
- 任一 Request 送出後，Response 自動切換至 Body tab。
- 取消送出後，Response 摘要會顯示「已取消」，Body 保留取消結果，避免使用者誤認請求仍在執行。

### Environment variables

- 可建立、修改、刪除及切換命名 Environment。
- 變數使用 `{{variable}}` 語法，保存 Request 時保留模板，送出時才解析。
- HTTP、gRPC、gRPC BUR 的可輸入字串欄位皆可替換。
- 不存在或循環引用的變數會阻止送出並顯示變數名稱。
- 可獨立匯出與匯入單一 Environment；ZIP 會含 variable value，匯出前必須確認可安全分享。
- 可複製既有 Environment 以快速建立新環境，且不自動切換目前使用中的 Environment。
- 新版 Workspace / Collection / Request ZIP 不會包含 Environment；仍可匯入 schema v1 / v2 舊封存檔中的 Environment。
- 匯入名稱重複的 Environment 會新增副本，不覆蓋既有資料。

## 自動化測試

2026-11-05 HTTP Raw Headers 驗證（目前程式）：

- 後端全套 63 項通過，前端全套 69 項通過；新增 8 項 Raw 解析 / 合併測試及 1 項 cURL 空值格式測試，既有實際 Bash 傳輸測試亦補驗空值 Header。涵蓋 CRLF / LF / CR、BOM、HTTP request line、Cookie / Bearer / 引號 / 冒號值、重複 / 空值、模板、協定 / client 管理欄位略過、錯誤行號與控制字元、500 筆不截斷、合併 / 取代不改來源。
- `tests/raw-headers.e2e.mjs` 7 組通過：原生瀏覽器剪貼簿貼上、預覽與略過、非法列整批阻擋、收合入口、焦點與 Escape、取消後草稿清除、合併 / 取代、未儲存狀態、拖曳排序、送出前自動儲存、重新整理、Environment 與 Request ZIP。真實本機 HTTP、Bash cURL 與 2 筆 Batch 均確認順序、重複 Header、Cookie、Authorization、空值、disabled 與模板解析一致。
- 既有工作台 10 組、欄位規則 8 組、送出前準備 7 組及 TOTA BOX 6 組亦通過；合計 38 組，零 browser error。已檢查 1440 / 390 / 375px、Light / Dark、120 筆長輸入與預覽，對話框內捲動、確認按鈕可達且無水平溢位；灰底拖選放開不關閉，完整點擊才關閉。
- 單一 JAR 以 `:post-bubi-api:bootJar --offline` 成功重建；僅前端與文件異動，Java / API / H2 / ZIP schema、函式庫版本及離線依賴不變。測試僅使用獨立 H2、假 Token 與本機接收端，不向外部系統發送、不修改既有測案。Windows 實機剪貼簿與 PowerShell 仍待使用者驗收；此次提交與推送已取得使用者授權。

2026-10-20 TOTA BOX 擴充驗證（目前程式）：

- 後端全套 14 類共 63 項通過，前端 60 項通過；新增兩種結構、A98 / A99 實際長度、BUR / UTF-8 byte 差異、非零 TOTA BOX、packed BCD、無效格式、超長及短 Label 越界規則驗證。
- 本機 gRPC 接收端使用真正的 protobuf `bytes` 欄位，驗證 A98 / A99 單次及並行 / 回應後間隔 / 完成期限三種 Batch：無多餘 MCS、TOTA BOX 原樣、長度正確、逐筆序號正確且收到回應。既有取消、期限及 CLI 測試亦通過。
- 新增 `tests/grpc-bur-layout.e2e.mjs` 6 組瀏覽器情境；驗證 Settings、Preview、保存後重新整理、Environment、送出前保存、短 Label 規則、Batch 開關、複製與單筆 Request ZIP 匯入匯出，以及舊 MCS 預設與規則相容。瀏覽器單次使用模擬 execute Response 驗證 UI 快照，Batch 使用真實 API 及不可連線的本機測試 port，正確記錄失敗；實際 bytes 傳輸 / 成功回應由 Java 測試覆蓋。
- 搭配送出前更新 7 組、既有欄位規則 8 組及工作台 10 組，共 31 組瀏覽器情境通過，零 browser error。已檢查桌面 / 手機 Light、Dark 截圖與 Settings 捲動，沒有水平溢位。
- `:post-bubi-api:bootJar --offline` 成功，正式 UI 與 Java 已打入單一 JAR；H2 / ZIP schema、函式庫版本、離線建置方式及 Headless CLI 支援範圍不變。所有自動化 fixture 使用獨立 H2 / storage，不修改使用者測案。Gateway / Runtime CANCEL、Windows 及真實業務資料仍待使用者驗收；此次提交與推送已取得使用者授權。

2026-10-16 送出前更新 UI 驗證（目前程式）：

- 後端 58 項、前端 60 項通過；新增 HTTP / gRPC prepare 僅計算規則、不連線且不記 History 的驗證；真實 HTTP / gRPC 正式發送不重複加值，gRPC Base64 仍只做一次。
- 瀏覽器新增 7 組延遲回應 / Batch 時序情境，搭配既有工作台 10 組與規則 8 組，共 25 組通過，零 browser error。三種協定均在目標回應前完成 UI / H2 更新，重複 HTTP 送出持續遞增；失敗 / 取消不回退，BUR 晚到回應不覆蓋新編輯內容。
- HTTP 延遲、500 及取消使用真實測試接收端；一般 gRPC / BUR 使用真實 prepare / preview、儲存及 Batch API，單次正式回應以延遲 DTO 驗證 UI 時序。gRPC 實際傳輸 / Base64 防重複由 Java 整合測試驗證，真實業務目標仍待驗收。
- 三協定 Batch 在開始前保存第 N 筆值，原始起始值與規則作為批次 snapshot，不多加一次；停用、儲存 / 建立失敗、準備期間編輯 / Environment 切換、Batch 參數與筆數快照一致性均有測試。
- Java / DTO / API 有相應異動（prepare 及 HTTP History `sourceFieldRules`），H2 schema、CLI 執行規則、cURL 不消耗 UI 值的行為及離線建置依賴不變；正式單一 JAR 重建，本輪提交與推送已取得使用者授權。Windows 與實際目標系統仍待驗收。

2026-10-15 JSON / cURL 整合修正驗證（歷史基準）：

- 後端 56 項、前端 43 項、瀏覽器 18 組情境通過，零 browser error；正式 JAR 已重建。Java / API / H2 schema 不變。
- 新增原文 JSON source renderer 及測試：壓縮 / Tab / CRLF / 尾端換行、Unicode escape、多個 UTF-8 範圍、超大整數與重複 key。自動排版只改空白，不丟失數字精度或重寫 escape。
- 瀏覽器以原生快捷鍵實際複製選取內容，確認壓縮、跳脫與長 JSON 捲到底部後，上色原文、選取結果及兩層 scrollTop 一致；桌面 / 手機 Light、Dark 與既有工作台回歸通過。Windows 原生字型 / 選取仍待實機驗收。
- `curl-command` 實際 Bash 傳送及 UI 產生的 Bash 指令驗證：啟用規則後輸出與單次 HTTP 送出一致；Environment 先解析、數字字串加 1、台灣今日 DD、大整數不失真、僅標示不改值、不改寫原始 Body。未解析的規則目標會提示並停用複製；PowerShell 共用相同 Body，原生 PowerShell 執行仍待 Windows 主機驗收。
- 新增固定依賴 `jsonc-parser@3.3.1`（MIT），隨前端打入 JAR，無 CDN；Yarn lock 及本機 mirror 已更新，`yarn install --offline --frozen-lockfile --ignore-scripts` 成功。其他主機使用舊離線 cache 時須補此套件，不涉及 C 類 Windows / Gradle 擴充。

2026-10-15 A/B 還原時驗證（歷史基準）：

- 後端 13 個測試類別，共 56 項、0 失敗；涵蓋規則邊界 / 溢位 / JSON Pointer、真實 gRPC 與 BUR Preview / Batch、Base64 順序、CLI Environment 後套用規則及普通 gRPC BUR 回應與 Batch 保存。
- 前端單元測試：cURL 3、送出前儲存 9、工作台 helper 10、欄位規則 9，共 31 項；包含三協定 Batch opt-out、舊設定遷移、多範圍 UTF-8 上色、跳脫路徑與 HTTP History 規則還原。
- 正式 JAR 的 `tests/workspace.e2e.mjs` 10 組回歸與 `tests/field-rules.e2e.mjs` 5 組還原情境通過，零 browser error。後者實測 Settings 編輯、HTTP 實際送出 / Batch 開關、Request 複製、單筆 ZIP 往返；gRPC 傳輸 / 轉碼由 Java 整合測試驗證，瀏覽器以相同 DTO 驗證 Body 回填、tooltip 與 Decoded 個別錯誤。
- 桌面 / 手機 Light、Dark 截圖檢查及正式 `bootJar` 完成。所有自動化 fixture 使用獨立 H2，不修改既有測案；Windows 實機及實際業務系統仍待使用者驗收。
- 確認 `build.gradle`、離線 Gradle task、Windows 工具腳本未變更，沒有還原 C 類內容；保留新版 UIUX 與先儲存再送出。

2026-10-15 UIUX 改版驗證：

- 後端 11 個整合測試類別，共 43 項、0 失敗；未修改 Java、API 或 H2 schema。
- 前端 cURL 3 項、送出前儲存 8 項、工作台 helper 10 項，共 21 項、0 失敗。
- Playwright 的 10 組工作台回歸情境於 Vite 及正式 JAR 均通過、零 browser error，涵蓋真實 HTTP / 自動儲存 / Environment / 取消 / Batch / CSV、三協定編輯與 Batch 選項、Headers / Settings / Response 捲動、JSON 底部捲動對齊、側欄與 Response 調整、對話框焦點與灰底拖曳。
- Light / Dark 於 1440、1024、768、390、375px 截圖檢查；三協定工具列無裁切，兩主題的主要 / 次要 / 輔助文字與 surface / sidebar 對比均至少 4.5:1。
- `./gradlew :post-bubi-ui:yarn_build_prod :post-bubi-api:bootJar` 成功，正式產物 `post-bubi-api/build/libs/post-bubi.jar` 已直接啟動並跑過相同瀏覽器回歸。
- Windows 實機、實際目標系統與個人操作偏好仍待使用者驗收；本次不宣稱完整 WCAG 認證。

| 測試 | 覆蓋範圍 |
| --- | --- |
| `WorkspaceApiIntegrationTest` | Collection、Folder、Request CRUD、Collection 改名與排序、跨 Collection / Folder Request 移動、複製、錯誤格式 |
| `HttpExecuteIntegrationTest` | 本機 HTTP GET、history、invalid URL、執行中 HTTP 取消 |
| `HttpBatchIntegrationTest` | HTTP 批次併發、超過 100 筆的項目結果第 2 頁、回應後間隔、完成期限取消、手動取消、CSV 匯出與 Request 歷程隔離清除 |
| `curl-command.test.mjs` | Bash cURL 實際執行、query、Header 順序、單引號/多行 JSON body、PowerShell 轉義與模板辨識 |
| `FileUploadIntegrationTest` | multipart upload、HTTP form-data file |
| `WorkspaceArchiveIntegrationTest` | Workspace / Collection / Request ZIP、巢狀 Folder 最小封存、指定 Collection／Folder 匯入、file/proto reference、舊版 Environment schema v2、schema v1 相容與 zip slip |
| `ProtoIntegrationTest` | Proto upload、list、inspect、rpc parsing |
| `GrpcExecuteIntegrationTest` | reflection unary、本機 proto unary、JSON 錯誤、執行中 gRPC 取消、`payload.data` UTF-8 Base64 編碼與欄位驗證 |
| `GrpcTextFormatIntegrationTest` / `GrpcFixedWidthCodecTest` / `GrpcFixedWidthIntegrationTest` | 格式 CRUD / 版號衝突 / 無 value、固定 Label 防修改、byte-exact 拆分、中文 / 小數組包、真實單次 / Batch / CLI bytes、無格式庫依賴的匯出快照 |
| `GrpcTextFormatArchiveIntegrationTest` / `tests/format-sharing.e2e.mjs` | 單一 Text ZIP 往返、同名 / Unicode 改名、純 schema、重新建立 id、非法檔案及解壓限制、失敗不新增、未保存草稿保護、實際瀏覽器下載匯入與快照隔離 |
| `format-library.test.mjs` / `tests/format-library.e2e.mjs` / `tests/fixed-width.e2e.mjs` | 格式快照隔離、保存 / 刪除、未保存提示、測案另存 schema、固定 Label / Text 填值、預覽 / 嚴格帶入、保存 / ZIP / Batch 與跨尺寸捲動 |
| `GrpcBurExecuteIntegrationTest` | BUR payload preview、固定長度、timeout 範圍、JAR 內建 CodeTable、Basic Label 交易代號遞增、台灣當日 DD 與 Batch 序號 offset |
| `GrpcBatchIntegrationTest` | reflection unary Batch、`payload.data` Base64 Batch snapshot、protocol 歷程隔離、item body preview、CSV 匯出、gRPC BUR 組包失敗保存 |
| `RequestFieldRuleServiceTest` | BUR / gRPC UTF-8 / HTTP Pointer 規則、重疊 / 溢位 / 型別 / metadata / array 驗證 |
| `GrpcBurResponseIntegrationTest` | 真實 gRPC BUR 回應轉 UTF-8 與普通 gRPC Batch 解碼結果保存 |
| `field-rules.test.mjs` / `tests/field-rules.e2e.mjs` | 規則遷移、三協定 Batch 開關、HTTP History、上色、Settings / HTTP 送出 / ZIP 往返、BUR Decoded UI 與響應式回歸 |
| `json-source.test.mjs` / `http-field-rules.test.mjs` | 嚴格 JSON source parser、原文字面 / UTF-8 offset、無精度損失排版、cURL 規則 / 型別 / 溢位 / 陣列 / 模板驗證 |
| `EnvironmentIntegrationTest` | Environment CRUD、變數名稱驗證、複製與獨立 ZIP 匯入匯出 |
| `request-save-send.test.mjs` | 三種協定先儲存再送出、新 Request 位置與 ID、排序與變數模板保留、儲存失敗或資料不完整時停止送出、儲存中編輯及重複點擊防護 |
| `FieldRulePrepareIntegrationTest` | prepare 無目標網路 / History 副作用、UTF-8 邊界、正式執行僅加值一次、History 保留來源規則 |
| `request-preparation.test.mjs` / `tests/send-preparation.e2e.mjs` | 準備 → UI → 保存 → 發送時序、固定快照、防雙重動作、非規則模板保留、失敗 / 取消不回退、三協定 Batch 預留 |
| `workspace-ui.test.mjs` | 搜尋名稱 / 協定 / 子 Folder 與祖先路徑、不修改來源、分頁方向鍵與 Home/End、剪貼簿與遠端 HTTP fallback |
| `tests/workspace.e2e.mjs` | 隔離測試資料、真實 HTTP / 自動儲存 / Environment / Batch / CSV / 取消，JSON 對齊、長 Headers、回應捲動、兩主題、側欄調整、對話框與各尺寸工具列 |

標準驗證：

```bash
./gradlew :post-bubi-ui:yarn_build_prod
node --test post-bubi-ui/src/request-save-send.test.mjs
node --test post-bubi-ui/src/request-preparation.test.mjs
node --test post-bubi-ui/src/workspace-ui.test.mjs
node --test post-bubi-ui/src/field-rules.test.mjs
node --test post-bubi-ui/src/json-source.test.mjs post-bubi-ui/src/http-field-rules.test.mjs
./gradlew :post-bubi-api:test
./gradlew :post-bubi-api:bootJar
```

2026-10-01 Headless gRPC CLI Phase 1 驗證結果：

- 新增 `java -jar post-bubi.jar run-grpc`，不啟動 Spring Web、H2 或既有 workspace；可讀取 UI 匯出的 Request / Collection / Workspace ZIP，並執行一筆一般 gRPC unary Request。
- CLI 支援 `--archive`、`--request`、可選 `--collection` / `--folder` / `--environment`、可重複 `--var key=value` 與 `--output`；選擇歧義、未定義變數與 archive path 異常會拒絕執行。
- ZIP 內 proto 會寫入 JVM 專用暫存目錄，以保存的 proto ID 供既有 resolver 使用；未指定 proto 時才使用 server reflection。process 結束時清除暫存目錄。
- `HeadlessGrpcCliIntegrationTest` 驗證 3 項、0 失敗：Environment 變數的 reflection unary gRPC、未開 reflection 時使用 ZIP 內 proto 的 unary gRPC，以及不含 Environment 的 Request ZIP unary gRPC。
- `java -jar post-bubi-api/build/libs/post-bubi.jar run-grpc --help` 已實測直接輸出 CLI 用法；不存在 ZIP 時輸出結構化 JSON 並回傳 exit code `2`，未出現 Web server 啟動訊息。
- 詳細操作與 exit code 見 `docs/HEADLESS_GRPC_CLI_FEATURE.md`。

2026-09-29 gRPC `payload.data` Base64 編碼驗證結果：

- 一般 gRPC Settings 新增「將 `payload.data` 編碼為 Base64 後送出」；Request 保存原始明碼與設定旗標。送出時先解析 Environment `{{variable}}`，後端才以 UTF-8 標準 Base64 取代精確路徑 `payload.data`。
- 啟用設定後，JSON editor 以不影響輸入文字流的警示色外框、底色與浮動 `BASE64` 標示標記 `payload.data`；游標、捲動、選取與複製仍由原始 textarea 維持對齊。
- 單次與 Batch 都使用 `GrpcExecuteService` 共用轉換流程；gRPC Batch snapshot 保留設定旗標並套用到每一筆 item。gRPC BUR 明確傳送 `false`，維持其既有 BUR 組包與轉碼流程。
- `payload.data` 缺失或非字串時，API 回傳 `400 GRPC_PAYLOAD_DATA_BASE64_INVALID`，不會發出未轉碼的 gRPC 呼叫；已經是 Base64 的內容仍會視為文字再次編碼。
- `./gradlew --no-daemon :post-bubi-api:test --tests com.postbubi.web.GrpcExecuteIntegrationTest --tests com.postbubi.web.GrpcBatchIntegrationTest` 的測試報表為 10 項、0 失敗；涵蓋 UTF-8 中文編碼、未啟用時保留原文、欄位驗證與每個 Batch item 的轉換。
- `./gradlew --no-daemon :post-bubi-ui:yarn_build_prod :post-bubi-api:bootJar` 成功，已產生最新 `post-bubi-api/build/libs/post-bubi.jar`。

2026-09-29 gRPC BUR Basic Label 自動化與 Port 變數驗證結果：

- gRPC 與 gRPC BUR 的 Port 改為一般文字欄位，支援 `{{variable}}`；Environment 解析後仍由既有後端驗證 Port 範圍。
- gRPC BUR Settings 新增第 8-14 碼交易代號遞增與第 88-89 碼台灣當日 `DD`。單次與 Preview 預設先加 1；Batch 各 item 使用自身 sequence number，並在 Batch 成功建立後將編輯器前推至最後預定序號。
- gRPC BUR Batch 視窗可選擇是否套用 Basic Label 自動化，預設勾選以維持既有行為；未勾選時，該批次快照會停用交易代號遞增與日期覆寫，且不會前推編輯器 Basic Label。
- 啟用遞增或日期設定時，Basic Label 編輯器分別以酒紅色標記第 8-14 碼、藍色標記第 88-89 碼；第 37-46 碼則固定以綠色標示。欄位下方會顯示對應標籤，並保留原生文字選取、複製、游標與捲動行為。
- `GrpcBurExecuteIntegrationTest` 驗證 5 項、0 失敗，涵蓋 UTF-8/BUR 組包、交易代號加 1、台灣日期、Batch sequence offset 與 Port JSON 字串相容性。
- `./gradlew --no-daemon :post-bubi-api:test --tests com.postbubi.web.GrpcBurExecuteIntegrationTest :post-bubi-ui:yarn_build_prod :post-bubi-api:bootJar` 成功。

2026-07-10 清理後驗證結果：

- 從無 `node_modules`、dist 與 build output 的狀態執行 `./gradlew --offline clean :post-bubi-api:test :post-bubi-api:bootJar` 成功。
- 修正同時指定 `test` 與 `bootJar` 時前端 production build 被錯誤略過的 Gradle task 判斷。
- Executable JAR 包含 UI resource JAR、`TBConvert.jar`、`TB_UCS2_BUR.bin` 與 `TB_BUR_UCS2.bin`。
- `zipOfflineMavenRepo` 成功產生 Maven layout repository 與 zip。
- 實際啟動 JAR 後，首頁回應 HTTP 200，`/api/health` 回應 `UP`。
- Environment UI 實測建立、選擇與 `{{baseUrl}}` 替換成功；未定義變數不會送出網路請求。

2026-07-13 文件與實作核對結果：

- `./gradlew :post-bubi-ui:yarn_build_prod :post-bubi-api:test :post-bubi-api:bootJar` 成功。
- 8 個整合測試類別均無失敗或錯誤；gRPC BUR 已驗證 timeout 範圍錯誤會回傳 `GRPC_TIMEOUT_INVALID`。

2026-07-21 Collection / Environment 封存驗證結果：

- `./gradlew :post-bubi-api:test` 成功，8 個整合測試類別均無失敗或錯誤。
- `WorkspaceArchiveIntegrationTest` 已驗證 schema v3 Workspace ZIP 不含 Environment、單一 Collection ZIP 只含目標內容、同名 Collection 使用「匯入 N」、file / proto 引用重映射，以及 schema v1 / v2 匯入相容。
- `EnvironmentIntegrationTest` 已驗證 Environment 複製、獨立 ZIP 匯出與同名匯入為「匯入 2」。
- `./gradlew :post-bubi-ui:yarn_build_prod :post-bubi-api:bootJar` 成功；以 JAR 啟動於 `18081` 後，`GET /api/health` 回應 `200` 與 `status: UP`。

2026-07-22 sidebar 調整驗證結果：

- `./gradlew :post-bubi-ui:yarn_build_prod :post-bubi-api:bootJar` 成功。
- 以 JAR 實測桌面工作台：sidebar 縮至 180px 以下會自動收合為 64px；收合後向右拖曳分隔列可展開至最小可用寬度，中央工作台未重疊。分隔列平時可見，hover 或拖曳時以品牌色強調。
- 以 860px viewport 實測：sidebar 保持完整單欄內容，桌面版拖曳分隔列與收合控制均不顯示。

2026-07-24 Maven POM 產生驗證結果：

- `./gradlew generatePomXml --offline` 成功，產生 `build/maven-poms/pom.xml` 與 API、UI 子模組 POM。
- 根 POM 為 `pom` packaging 並列出 `post-bubi-api`、`post-bubi-ui`；API POM 含 Spring Boot BOM 與 runtime 相依；UI POM 對應前端資源 JAR。
- `./gradlew publishToMavenLocal --offline` 成功，根專案、API、UI 的 POM 與 JAR 均已發布至本機 Maven repository。
- `./gradlew :post-bubi-api:generateResolvedRuntimePom --offline` 成功，產生列出所有 Gradle runtime Maven module 與固定版本的 POM。
- `mvn -o -f post-bubi-api/build/maven-poms/post-bubi-api/resolved-runtime-pom.xml validate` 成功，確認最終 POM XML 與 Maven model 有效。
- `generateAllResolvedDependencyPoms` 成功，產生 buildscript、compile、runtime、test 四份固定版本的依賴 POM；首次以隔離 Gradle user home 執行時，也完成前端正式建置。
- 四份 POM 均以 `mvn -o -B -ntp -f <pom> validate` 驗證成功；依賴數依序為 buildscript 21、compile 70、runtime 89、test 114，且每一個 `<dependency>` 都有固定 `<version>`。
- 即使四份 POM 已補齊 Maven 類型的 buildscript plugin，仍不可只用 POM 填滿新的 Maven `.m2` 後期待 Gradle 離線打包成功；Gradle plugin marker、wrapper distribution 與 Node / Yarn / npm 前端資源仍須依既有離線交付流程提供。完整結論已記錄於 `MAVEN_FULL_DEPENDENCY_POM_GUIDE.md`。
- 2026-07-26 以全新 Maven repository（由四份 POM 從 Maven Central、Gradle Plugin Portal 下載）及全新 `GRADLE_USER_HOME` 實測 `:post-bubi-api:bootJar --rerun-tasks --offline`。補入 Node Plugin DSL marker POM 後，仍在 `org.nodejs:node:18.17.0` 無 Gradle cache 時失敗，證實 Maven repository 無法單獨完成此專案的 Gradle 離線打包。

2026-08-07 HTTP 批次執行後端驗證結果：

- （2026-08-07 當時版本）`POST /api/http/batch-runs` 可建立最多 100 筆的 HTTP-only 批次；`GET /api/http/batch-runs/{id}` 輪詢摘要，`GET /api/http/batch-runs/{id}/items` 取得分頁結果，`POST /api/http/batch-runs/{id}/cancel` 取消整批。
- `GET /api/http/batch-runs?requestId={requestId}` 可取得已儲存 HTTP Request 的最近 Batch Run；Batch UI 會以此還原重新整理前的結果。
- H2 保存 Batch Run / Item 狀態、response headers、最多 4000 字元的 response body preview 與錯誤原因；批次子 Request 不寫入既有 HTTP Request History。
- `./gradlew :post-bubi-api:test --tests com.postbubi.web.HttpBatchIntegrationTest` 成功，驗證併發模式、回應後間隔模式、完成期限取消、手動取消與 history 隔離。
- （2026-08-07 當時版本）`./gradlew :post-bubi-api:test --tests '*' --rerun-tasks` 成功，9 個整合測試類別共 28 個測試均無失敗或錯誤；`./gradlew :post-bubi-api:bootJar` 成功產生 `post-bubi-api/build/libs/post-bubi.jar`。
- 前端以實際 JAR 驗證 HTTP 批次設定、發送、輪詢、完成摘要與項目結果；桌面與 390px viewport 均無水平溢位，窄版 Modal 可完整操作。

2026-08-10 gRPC Batch 執行後端驗證結果：

- `POST /api/grpc/batch-runs` 與 `POST /api/grpc-bur/batch-runs` 分別保存 gRPC unary、gRPC BUR 快照，並沿用 HTTP Batch 的並行、回應後間隔、完成期限與取消語意。
- Run / Item 資料保存於獨立 `grpc_batch_runs`、`grpc_batch_items` 表，保留 HTTP Batch 的既有 H2 表與歷程資料；gRPC 與 gRPC BUR 以 protocol 分隔，不能互相讀取或清除。
- gRPC item 保存 status code、status description、metadata、body preview；gRPC BUR 另保存已解碼 payload。CSV 為 UTF-8 BOM，包含 protocol、metadata、body preview 與 BUR decoded payload。
- `./gradlew :post-bubi-api:test --tests com.postbubi.web.GrpcBatchIntegrationTest` 成功：reflection unary Batch 實際完成 3 次呼叫並驗證 CSV / protocol 歷程隔離；BUR Batch 組包驗證錯誤會保存為失敗 item。
- `./gradlew :post-bubi-api:test --rerun-tasks` 成功，10 個整合測試類別共 32 個測試、0 失敗；`./gradlew :post-bubi-api:bootJar` 已產生最新 `post-bubi-api/build/libs/post-bubi.jar`。
- 使用最新 JAR 啟動於 `18084`，`GET /` 與 `GET /api/health` 均回傳成功；實際呼叫 `/api/grpc-bur/batch-runs` 後，BUR 組包驗證失敗已正確保存為 `FAILED` item，確認既有 H2 資料庫可自動新增 gRPC Batch 表。

2026-08-10 Batch 與 cURL 驗收執行結果：

- `./gradlew :post-bubi-api:test --tests com.postbubi.web.HttpBatchIntegrationTest` 成功，確認 HTTP 的並行、回應後間隔、完成期限、手動取消、歷程隔離、CSV 與清除功能。
- `./gradlew :post-bubi-api:test --tests com.postbubi.web.GrpcBatchIntegrationTest` 成功，確認 gRPC unary 的並行、回應後間隔、完成期限、手動取消、歷程、CSV、清除，以及 gRPC BUR 的回應後間隔、組包失敗保存與取消。
- `./gradlew :post-bubi-api:test :post-bubi-api:bootJar --rerun-tasks` 完成，10 個整合測試類別共 33 個測試、0 失敗；JAR 已重新產生。
- 實際 JAR 的 `POST /api/http/batch-runs` 對自身 `/api/health` 執行 3 筆並行 Request，Run 為 `COMPLETED`、3 筆 item 均為 `SUCCESS`，且保存 response headers/body preview 與耗時統計。
- `node --test src/curl-command.test.mjs` 在允許 loopback 的環境中 3 項全數通過。Bash 測試會真的以產生的多行 cURL 呼叫本機 HTTP server，驗證 query、Header 順序、單引號及多行 JSON body；PowerShell 測試驗證 `curl.exe` 與單引號跳脫規則。
- 開發主機為 macOS，未安裝 Windows PowerShell 或 `curl.exe`，因此尚未進行 Windows 實機複製與執行；此項維持待驗收，不將格式測試視為 Windows 實機通過。

2026-08-11 Batch item 時間記錄改善：

- HTTP、gRPC unary、gRPC BUR 的 Batch item 均保存既有 H2 `started_at`、`completed_at`；CSV 現在統一輸出 `itemStartedAt`（實際發送）與 `itemCompletedAt`（回應、失敗、取消或期限結束的完成時間）。CSV 時間固定為台灣時區 `Asia/Taipei`，格式為 `yyyy-MM-dd HH:mm:ss.SSS +08:00`。
- Batch 項目詳細結果直接顯示「發送」與「完成」時間，並固定使用台灣時區，不需要下載 CSV 才能檢視。
- `./gradlew :post-bubi-api:test --tests com.postbubi.web.HttpBatchIntegrationTest --tests com.postbubi.web.GrpcBatchIntegrationTest :post-bubi-api:bootJar` 成功；9 個相關整合測試、0 失敗，HTTP、gRPC unary、gRPC BUR CSV 均驗證包含 `+08:00`，並重新產生含前端調整的 JAR。

2026-08-12 彈出視窗背景關閉互動改善：

- Batch、cURL、Environment 管理、Collection 改名與 Environment 複製視窗改為只有 pointer 按下與放開均在灰底背景時才關閉；從視窗內容拖曳到灰底放開不會誤關閉。

2026-08-07 HTTP 轉 cURL 驗證結果：

- `./gradlew :post-bubi-ui:yarn_build_prod` 成功。
- `./gradlew :post-bubi-api:test --tests '*' --rerun-tasks` 成功，既有後端整合測試皆通過。
- HTTP 工具列可開啟 cURL 對話框；Bash/zsh 使用 `curl`，PowerShell 使用 `curl.exe`，並以適合各 shell 的單引號規則輸出多行指令。
- 產生器會納入啟用的 Params 與 Headers（維持 Header 順序）、`--location`、`--insecure`、`--max-time`、`--data` 或 `-F`。form-data file 一律輸出 `@/path/to/file`，不會洩漏上傳時的本機路徑。
- cURL 預覽與複製不呼叫 API；Environment 解析僅在使用者勾選後執行，找不到或循環引用變數時會在對話框顯示錯誤。

2026-08-07 Batch 歷程與 Linux cURL 驗證結果：

- Batch 分頁改用 `GET /api/http/batch-runs?requestId={requestId}&page={page}&size=20` 載入歷程。實際 JAR 以 `測試Headers` 驗證兩筆已保存 Run 皆可顯示，且切換歷程選單後會載入對應的統計與項目結果。
- 修正切換 HTTP Request 時停留在 Batch 分頁卻未顯示歷程的問題：切換前會保留 Batch 分頁狀態，載入目標 Request 後立即依新的 `requestId` 查詢歷程。實際 JAR 以「測試Headers -> 測試Headers 複本 -> 測試Headers」驗證，兩個測案均直接顯示各自的 Batch 結果。
- `node --test src/curl-command.test.mjs` 成功。測試啟動本機 HTTP server 並由產生的 Bash 多行 cURL 指令實際呼叫，確認 query、Header 順序、含單引號與多行 JSON body 均正確傳送；同時驗證 PowerShell 使用 `curl.exe` 與模板辨識。

2026-08-10 Batch 筆數上限、CSV 匯出與記錄清除驗證結果：

- `GET /api/http/batch-runs/{id}/export.csv` 以 UTF-8 BOM attachment 輸出 Run 與所有 Item。`DELETE /api/http/batch-runs?requestId={requestId}` 只清除同一 Request 的非 `RUNNING` Run 與 Item；進行中的批次不受影響。
- 移除總批次筆數的 100 筆產品限制；總筆數改為正整數，最大同時執行數與結果分頁大小仍各自維持 100。
- `./gradlew :post-bubi-api:test --tests com.postbubi.web.HttpBatchIntegrationTest` 成功，驗證 CSV 的 content type、檔名、BOM、內容，以及清除不影響其他 Request 的 Batch 記錄。
- `./gradlew :post-bubi-api:test --rerun-tasks` 成功，9 個整合測試類別共 30 個測試均通過；`./gradlew :post-bubi-ui:yarn_build_prod :post-bubi-api:bootJar` 成功。
- 以總筆數 101、最大併發 10 的批次實際驗證，101 筆均完成且成功；API 第 1 頁回傳序號 1 至 100，第 2 頁回傳序號 101。前端總筆數輸入已移除 `max=100`，最大併發輸入仍保留 `max=100`，Batch 分頁可切換項目結果前後頁。
- 以隔離 H2 記憶體資料庫啟動最新 JAR 實測：UI 第 1 頁顯示 `1-100 / 101 筆`，按下一頁後顯示唯一的 `#101` 項目，上一頁可用、下一頁正確停用；不會影響既有使用者資料。
- 以最新 JAR 實測 Batch 歷程頁面，CSV 下載與清除記錄 icon 均可見；未執行清除操作，以保留既有使用者資料供人工驗收。
- 修正建立新 Batch 後歷程只顯示當次 Run 的問題：已儲存 Request 會在 Batch 建立成功後強制依新的 Run ID 重新載入第 1 頁歷程，舊有 Run 會立即出現在選單，不需切換其他 Response tab。

目前已知限制：Batch 總筆數沒有產品層固定上限，但後端會先將每筆 Item 保存至 H2，實際可執行規模仍受 Java `Integer` 範圍、H2 儲存空間、網路、timeout / deadline 與主機 CPU、記憶體限制；最大同時執行數為 100，Batch Run 與 Item 查詢每頁最多 100 筆。

前端正式建置：

```bash
./gradlew :post-bubi-ui:yarn_build_prod
```

離線驗證：

```bash
./gradlew --offline \
  -PofflineRepo=/path/to/offline-maven-repo \
  :post-bubi-api:test \
  :post-bubi-api:bootJar
```

## 部署狀態

正式部署最少只需要：

```text
post-bubi.jar
```

第一次執行會在工作目錄產生 runtime data：

```text
data/post-bubi.mv.db
data/files/
data/protos/
logs/post-bubi.log
```

這些檔案包含使用者資料，不可當作 build artifact 任意刪除，也不提交 Git。

建置環境仍需保留：

```text
data/TBConvert.jar
data/CodeTable/TB_UCS2_BUR.bin
data/CodeTable/TB_BUR_UCS2.bin
```

Gradle 會把它們放入 executable JAR。`data/proto/` 是開發與 proto import 測試資源，不是 runtime 上傳目錄。

## 已知限制

- HTTP 欄位規則暫不支援 JSON array；僅單一 Request 自有規則，不提供跨 Request 模板。
- gRPC 僅支援 unary method。
- 未提供 `protoId` 時，target server 必須支援 server reflection。
- Proto method 套用後 request body 預設為 `{}`，尚未依 message schema 自動產生完整欄位範本。
- gRPC BUR 已完成自動化組包與轉碼驗證；實際目標系統成功回應仍取決於正確業務資料與可連線環境。
- A98 / A99 FIX notebook 亦記錄 CANCEL；支援 TOTA BOX 不代表已修復 Gateway / Runtime 回程，需比對真實 Runtime 回應與 Gateway exception。
- 本專案是單人離線工具，不包含登入、權限、雲端同步與多人協作。
- 新版 Workspace / Collection / Request ZIP 不含 Environment；分享 variable value 時必須使用 Environment ZIP，並確認其中沒有不應分享的敏感資訊。
- Folder 僅支援同 Collection、同父層級排序；跨 Collection 移動 Folder 不在目前範圍。
- 多 Request Collection Runner 與 gRPC streaming RPC 仍不在目前範圍。

## 近期人工驗證重點

1. 以水平三點選單重新命名 Collection，拖拉 Collection 或 Request 後重新整理，確認名稱、位置與順序皆保留。
2. 收合任一 Collection 或 Proto 區塊後重新整理，確認收合狀態保留；收合 Collection 仍可作為 Request 拖拉目標。
3. 在長 JSON Request Body 從頂端捲至最底端後選取並複製文字，確認上色內容、游標位置與複製結果仍對齊；送出長 JSON Response 時，確認僅 Response 內容區捲動，標題與 tabs 保持可見；gRPC BUR 成功解碼時，Body 的 `payload.*.data` 顯示明碼與 `decoded` 標示。
4. 送出已儲存 Request 後切換到其他 Request 再切回，確認 Response 與最後的 Response tab 還原；重新整理或刪除 Request 後確認暫存清除。
5. 在 Light/Dark、桌面與窄版確認品牌列、Theme、搜尋、Request toolbar 與 Response 無裁切；窄版可由左上導覽圖示開啟抽屜，桌面仍以分隔線拖曳收合 / 展開。測試未儲存提示、Headers 收合及 Response 自動換行與原始內容複製。
6. 選擇已有完成 Batch 的已儲存 HTTP Request，在 Batch 歷程按下載 icon，確認 CSV 能以 Excel 開啟且包含項目結果；按垃圾桶 icon 後確認提示，接受後只清除目前 Request 的完成記錄，其他 Request 與進行中的 Batch 不受影響。
7. 建立已儲存 gRPC unary 或 gRPC BUR Request，按工具列的時計 icon，分別以並行、回應後間隔與完成期限執行；確認 Batch tab 的歷程、CSV、取消與清除只顯示目前 Request 與目前協定。gRPC BUR 成功回應時，展開 item 後確認 decoded payload 也會顯示。
8. 依 `REQUEST_FIELD_RULES.md` 的人工驗收步驟測試三類規則、舊 BUR 測案、Batch 開關及普通 gRPC BUR 回應；確認原 Body / 匯出資料保留明碼設定，成功解碼欄位可辨識且可查看原始 Base64。
9. 貼上壓縮、Tab 或含 `\\u` escape 的 JSON，不切出 Body 即選取複製，並以長 JSON 捲到底部重試；規則及 Base64 標示不可讓原文錯位。HTTP 啟用規則後產生 cURL，確認加 1 / 今日 DD 已套用；含變數的目標需先勾選套用 Environment 才能複製。

10. 依 `GRPC_BUR_COMPOSER_FEATURE.md` 建立 A98 / A99 TOTA BOX 測案，確認 35 字元 Label、Text 不補到 151、Preview 為 68 / 59 bytes、開關前後長度欄位差異與保存 / Batch 行為。使用對應的 proto / host / port；若仍出現 CANCEL，提供 Gateway 同筆 Runtime Response 與 exception，不以反覆重送代替回程調查。

11. HTTP Headers 標題列按剪貼簿 icon，貼上瀏覽器 Request Headers Raw，確認 Cookie / Bearer 等值、略過原因與行號；分別測試合併及取代、取消不改值、匯入後未儲存提示、保存與送出。Windows 原生貼上及 PowerShell cURL 執行仍待實機驗收，測試 Token 不可直接分享或匯出給無權限者。

## 維護規則

- 每個功能變更都需同步更新本文件或對應專題文件。
- 完成功能後至少執行相關整合測試與 `bootJar`。
- UI 變更需驗證 Light/Dark 與桌面、620px、390px。
- 不提交 `.idea`、cache、node_modules、build、dist、runtime data、zip 備份或 notebook。
- 推送遠端前必須取得使用者明確同意，commit 訊息使用繁體中文並清楚描述異動。
