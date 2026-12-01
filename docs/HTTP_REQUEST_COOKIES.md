# HTTP 測案 Cookies

規格日期：2026-11-16。

## 使用與保存

1. 選擇 HTTP 測案，切到 Request 的 **Cookies** 分頁，按「新增 Cookie」，填寫名稱與值。可逐列啟用、停用或刪除；空值會送出 `name=`，全空列不送出。
2. 值預設遮蔽，可切換顯示；切到其他分頁或測案時重新遮蔽。單次「送出」依既有流程先儲存，Batch 使用啟動當下的設定快照。
3. 按「儲存」後，Cookie 列（含停用列）保存在該 HTTP Request 的 `payloadJson.cookies`，隨測案複製以及 Request、Collection 或 Workspace ZIP 匯出／匯入。舊測案欄位缺省時視為空；不改 H2 或 ZIP schema。瀏覽器自身 Cookie 不會匯入，Response 的 `Set-Cookie` 不會回寫測案或供其他執行使用。
4. 遮蔽僅是畫面顯示。直接填入的值會出現在 Request 資料及其 ZIP；HTTP History 與 Batch 執行快照可能保留實際送出的 header，cURL 也會顯示該 header。分享前請確認沒有憑證，建議用 `{{sessionId}}` 儲存模板，Environment 值不隨 Request 或 Collection ZIP 匯出。

## 送出規則

- HTTP 單次、Batch 及 Bash／PowerShell cURL 共用組裝規則。依啟用列的原順序產生一個 `Cookie: name=value; other=value` header；同名 Cookie 依序保留。沒有啟用且有內容的列時，沿用 Headers 裡的 Cookie，包括 Raw Headers 匯入的值。
- 專屬 Cookies 生效時，取代本次送出的所有 `Cookie` headers（不分大小寫），但不覆寫或刪除原本的 Headers。兩個分頁都顯示優先順序提示。History 載入的是當時實際執行的 Headers，不把快照反推成 Cookies 設定。
- 名稱必須是 HTTP token。值使用 [RFC 6265 cookie-octet](https://www.rfc-editor.org/rfc/rfc6265.html#section-4.1.1)，接受空值、等號及外層雙引號，不自動 URL 編碼；分號、空白、控制字元等非法字元須先修正。值可用 `{{variable}}`，送出與 Batch 在解析後再驗證；cURL 保留模板時只檢查模板以外的內容。錯誤標示列與原因，不輸出 Cookie 值；停用列不參與驗證或變數替換。
- HTTP 執行器不會在跨 origin 的 redirect 轉送手動配置的 Cookie header。origin 以 scheme、host、port 比對；同 origin redirect 保留。cURL 產物使用一般 `--header` 與 `--location`，不用 `--location-trusted`，依 [cURL Header 行為](https://curl.se/docs/manpage.html#-H) 限制跨 origin 轉送。

## 驗收

- 單元測試涵蓋 Cookie 組裝、原 Header 優先順序、停用列、變數替換、空值、非法內容及 cURL。
- 以隔離 H2、本機 HTTP 接收端及瀏覽器 UI 驗證儲存、重開、測案切換、ZIP 匯入、單次、Batch、Bash cURL、舊 Raw Cookie 相容、同／跨 origin 轉向與桌面／窄版 Light／Dark 顯示。
- 正式 JAR 建置與結果見 `DEVELOPMENT_PROGRESS.md`。Windows PowerShell 與真實目標由使用者驗收。

```bash
node --test post-bubi-ui/src/*.test.mjs
./gradlew :post-bubi-api:test :post-bubi-api:bootJar --offline
```

瀏覽器腳本為 `post-bubi-ui/tests/request-cookies.e2e.mjs`，環境設定同 [瀏覽器回歸流程](UIUX_REDESIGN.md#開發端瀏覽器回歸)。
