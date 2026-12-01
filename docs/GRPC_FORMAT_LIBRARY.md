# 電文格式庫與填值工作台

規格日期：2026-12-01。此規格接續 GRPC_FIXED_WIDTH.md，取代「直接在測案中設計欄位」的新版操作；不修改 tx-control、NIS、Gateway。

## 頁面與資料責任

- 新增獨立 `#/formats` 頁面，從全域導覽「電文格式」進入；管理 Text 格式的新增、改名、說明、編輯欄位、排序、複製與刪除。欄位只保存 key、名稱、CHAR / NUMBER、整數位 / byte 長度與小數位，不保存測案 value 或 Environment。
- 格式庫保存至 H2 新增的 grpc_text_formats 表，含版號及更新時間；同名不分大小寫拒絕，過期版號修改回報衝突。未保存編輯離頁、切換格式、關閉分頁須提示；保存失敗保留草稿。
- 每個 Text 格式 1 至 200 欄；key 唯一且遵守既有英數字 / 底線 / 句點規則。每欄及整包 byte 上限、小數位上限沿用 GRPC_FIXED_WIDTH.md。
- Text 全部是使用者資料，沒有內建或唯讀的業務格式。新環境格式庫為空，不自動建立 Z2401..I；可由空白新增，或從既有測案「另存 Text 格式」，傳遞的僅為 schema，不含值。只有 Label 固定隨 JAR 提供。
- Z2401..I 是本機使用者的一般 Text 格式，38 欄 / 508 bytes，不含 Label，可直接編輯、改名、複製、刪除。此次從既有測案擷取 schema 一次性存入本機 H2，不修改原測案，也不隨 JAR 配送或在啟動時補建。測試資料僅放 src/test/resources，不包入執行 JAR。
- 格式庫與 Request 解耦。選取格式時，測案保存完整 schema 快照、名稱及來源 id / 版號；日後格式改名、改欄位或刪除，不影響既有測案、Batch、ZIP 或 CLI。重新選取需確認，僅在 key / type / length / decimal 一致時保留原值，其他欄位清空。不同主機匯入的來源 id 僅供參考，不自動重新綁定。
- Request / Collection / Workspace ZIP 仍攜帶 Request 完整快照，不需要同機格式庫即可執行。另提供單一 Text 格式 ZIP 匯入匯出；不變更既有 Request ZIP schema，不自動同步或綁定測案快照。

## Text 格式分享

- 「電文格式」頁的匯出 icon 下載目前已儲存格式；草稿或有未儲存修改時停用，需先儲存，避免匯出內容與畫面不一致。匯入 icon 選取一個 ZIP，成功後選取新格式；若有未儲存草稿，先確認才執行匯入，取消或失敗均保留草稿。
- ZIP 只包含根目錄 `text-format.json`：`schemaVersion=1`、`archiveType=TEXT_FORMAT`、`exportedAt` 及 `format`。format 只含 name、description、有序 fields；每欄只含 key、label、type、length、decimal。
- 不包含 Label、value、Environment、動作規則、Request、Response、來源 id / version 或其他資源。由目標主機提供固定 Label，匯入只建立新的 H2 Text 格式，不修改任何既有格式或測案。
- 同名不分大小寫，自動使用「原名稱 匯入 1」、「原名稱 匯入 2」等可用名稱；必要時縮短名稱前段以符合 200 字元上限，不切開 surrogate pair。新資料有獨立 id / 版號，不信任來源識別值。
- 匯入在同一交易內完成，沿用格式 CRUD 的欄位型態、長度、保留前綴、重複 key 與總長驗證。檔案及解壓後 JSON 各上限 2 MiB；必須只有一個 text-format.json，拒絕其他 entry、路徑、重複 entry、錯誤版本 / 類型、非法或多份串接 JSON；失敗不新增任何格式。
- 此階段一次分享一個 Text 格式，不提供整個庫的批次匯出，也不包含固定 Label 定義。UI 導覽更名為「電文格式」，既有 `#/formats` 與 API 路徑不改名。

## 固定 Label

- 依本次附件 RequestLabelFsap.java，固定 44 欄 / 168 bytes；TXAMT 為 11 整數位 + 2 小數位。不包含 RequestHeader 未標註的屬性及註解掉的欄位。
- 新測案使用 layout=FSAP_LABEL_TEXT_V1，Label key 為 LABEL.KINBR 等固定前綴；欄位順序、key、type、length、decimal 由後端驗證，UI 只能編輯 value。Text key 不得使用 LABEL. 前綴。
- Label 的 NUMBER 正常填值採既有數字補零規則；為保存真實舊電文，從 Body 拆出的「恰為該欄位 wire 寬度、且僅含 ASCII 數字 / 空白」值原樣保留（TXAMT 的隱含小數亦包含在 wire 值內）。這是 Label 專用相容政策，Text NUMBER 仍嚴格只接受數字，不把原有 Label 空白默默轉為零。
- 舊版以 LABEL 單一 168-byte CHAR 保存的測案不自動修改。明確「拆分固定 Label」後，按 UTF-8 byte 切成 44 欄，Text 與所有既有值 / 變數保留；短 Label 沿用舊 CHAR 的右補空白，超長、切開 UTF-8 字元、非法數字或未解析模板則拒絕，不猜測內容。拆分不送出、不儲存、不執行 +1 / DD。一般舊自訂格式仍可預覽 / 執行，不自動補進新 Label。

## 測案使用

1. 在獨立頁先保存 Text 格式，回到一般 gRPC 的定長模式。
2. 選取已保存的使用者 Text 格式；Body 只顯示 Label / Text 分組、欄位名稱、位置、長度與 value，不提供 schema 編輯 / 排序 / 刪除。Label 可收合，Text 預設展開；搜尋可跨兩組查找。
3. 自行填值（含 {{variable}}），或按「從 Body 帶入」依選定快照嚴格解析完整明碼 data；解析失敗不部分覆寫。組包預覽提供欄位位置、補值及總長。
4. 保存、先儲存再送出、規則、三種 Batch、取消與 CLI 沿用既有快照流程。啟用規則仍不得跨欄位；拆分舊 Label 後若原規則跨越新邊界，明確提示，不自行改規則。
5. 在格式頁與工作台往返保留未保存的 Request 編輯器；格式頁草稿離頁須確認。格式頁不改測案或 Environment，也不接觸目標系統。

## API 與驗收

- GET /api/grpc/fixed-width/label：固定 Label 定義。
- POST /api/grpc/fixed-width/migrate-label：拆分舊 LABEL 快照，不連目標。
- GET /api/grpc/text-formats、POST /api/grpc/text-formats、PUT /api/grpc/text-formats/{id}、DELETE /api/grpc/text-formats/{id}。
- GET /api/grpc/text-formats/{id}/export：單一 Text ZIP，檔名 post-bubi-text-format-{id}.zip。
- POST /api/grpc/text-formats/import：multipart file，成功 201 回傳新格式，重名自動改名。
- 移除 /fixed-width/presets/z2401 預設格式 API 及執行期業務格式資源；舊扁平測案的完整快照仍相容，不需要該 API。舊來源 id 缺省的快照不依同名自動綁定格式庫。
- 驗證格式 CRUD / 衝突 / schema 限制、Label 不可修改、舊資料 byte-for-byte 拆分、選取快照隔離、變數不被保存到格式、ZIP / CLI / Batch 相容、未保存提示、直連 / 返回導覽及桌面 / 窄版 Light / Dark。
- 真實 NIS、Windows 與新 H2 表部署備份仍需使用者驗收。進度與測試結果更新 DEVELOPMENT_PROGRESS.md；本次已取得使用者 commit / push 授權，範圍包含格式庫與 Z2401 資料定位更正；後續推送仍須另行取得同意，不提交參考專案或使用者測案。

## 已完成驗證

單一 Text 分享與介面更名完成後：全量後端 83 項、前端 85 項、9 支瀏覽器腳本共 66 組檢查通過，正式 JAR 離線建置成功。新增 `GrpcTextFormatArchiveIntegrationTest` 6 項與 `tests/format-sharing.e2e.mjs` 7 組檢查，驗證純 schema ZIP、跨資料來源建立新 id、同名 / Unicode 名稱保護、非法 JSON / ZIP 與解壓限制、草稿取消 / 失敗不遺失，以及匯入後不改 Request 快照。實際下載、重複選同一檔案匯入、重新載入後保存與手動選取新格式均已驗證；截圖位於 `/tmp/post-bubi-format-sharing`，含 1440 / 768 / 375px、Light / Dark。

2026-12-01：全量後端 77 項、前端 85 項、8 支瀏覽器腳本共 59 組檢查通過，正式單一 JAR 已離線建置。新增格式庫包含 3 項後端整合、1 項 codec、3 項前端單元、7 組瀏覽器檢查；既有定長瀏覽器驗收已改為 Label / Text 操作。CLI fixture 使用不存在的格式來源 id / 版號，仍成功傳送含中文的原始 bytes，確認不依賴 H2 格式庫。

同日更正 Z2401 資料定位後已重跑上述全量測試，驗證新格式庫為空、Z2401 是可編輯 / 刪除的普通記錄、刪除並重新載入後不會補建，以及無來源 id 的舊快照不自動綁定同名資料。以 clean 清除舊建置資源後重建，檢查 JAR 不包含 Z2401，前端 bundle 也無該寫死格式。

瀏覽器截圖在 `/tmp/post-bubi-format-library-screenshots` 與 `/tmp/post-bubi-fixed-width-screenshots`；格式頁 / 填值頁涵蓋 1440 / 768 / 375px、Light / Dark。自動化使用隔離記憶體 H2 及本機 fixture，不對真實目標送出。正式部署前先停止服務並備份 data 目錄；新 JAR 啟動時自動建立格式庫表，不會轉換現有 Request。

```bash
node --test post-bubi-ui/src/*.test.mjs
./gradlew :post-bubi-api:test :post-bubi-api:bootJar --offline
```

從曾含 Z2401 預設資源的版本升級打包時，先停止舊服務，再執行 `./gradlew :post-bubi-api:clean :post-bubi-api:test :post-bubi-api:bootJar --offline`，避免沿用舊輸出。H2 格式資料不在 build 目錄，clean 不會刪除 data。

瀏覽器使用 `tests/format-sharing.e2e.mjs`、`tests/format-library.e2e.mjs`、`tests/fixed-width.e2e.mjs`，隔離服務與環境變數沿用 UIUX_REDESIGN.md。下一階段為使用者以實際 Text 格式、原有測案、部署主機驗收；整庫批次分享、VO 自動匯入及其他編碼仍不在本次範圍。單一 Text 分享及更名的實作進度另記於 DEVELOPMENT_PROGRESS.md，本輪已取得使用者 commit / push 授權，範圍為單一 Text 格式分享與電文格式更名；後續新異動仍須另行取得同意。
