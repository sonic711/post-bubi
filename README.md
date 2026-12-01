# Post Bubi

Post Bubi 是可部署於離線主機、免登入使用的 API 測試工具。後端使用 Java 17 與 Spring Boot，前端使用 Vue 3 與 Vite，正式產物會整合成單一 executable JAR。

目前支援：

- HTTP GET、POST、PUT、PATCH、DELETE
- Query params、multi-value headers、JSON、raw、form-urlencoded、multipart form-data
- HTTP 測案專屬 Cookies，可逐筆啟用、遮蔽值並使用 Environment 變數；見 [Cookies 操作說明](docs/HTTP_REQUEST_COOKIES.md)
- gRPC unary，支援 server reflection 或已上傳 proto
- gRPC 可選 UTF-8 定長欄位組包，固定 Label 搭配使用者自訂 Text，避免中文造成後續欄位錯位；見 [定長組包說明](docs/GRPC_FIXED_WIDTH.md)
- 獨立「電文格式」頁管理 Text，可獨立 ZIP 匯出匯入、同名自動改名；測案選取固定 Label + Text 快照後只填值或從 Body 帶入，見 [格式庫操作](docs/GRPC_FORMAT_LIBRARY.md)
- gRPC BUR 固定格式組包、TBConvert 轉碼、payload preview 與 response 解碼
- Collection、Folder、Request 保存、排序、複製與 ZIP 匯入匯出
- Request history、JSON 語法上色、base64 response 欄位解碼
- 每筆 Request 自訂欄位規則：名稱、顏色、標示、遞增與台灣今日 DD；支援 HTTP JSON Pointer、gRPC UTF-8 byte 範圍及 BUR Basic Label，Batch 可選擇停用
- 一般 gRPC 回應依 `charsets=BUR` 自動以內建 CodeTable 轉為 UTF-8，Body 回填明碼並標示原始 Base64
- HTTP、gRPC unary 與 gRPC BUR 預設 30 秒 timeout、可調整並可取消送出中的請求
- HTTP、gRPC unary 與 gRPC BUR 單一 Request Batch 執行，支援並行、回應後間隔與完成期限模式
- Batch Run 歷程依 Request 保存，可切換、取消、匯出目前 Run 為 CSV，並清除已完成記錄
- Batch 總筆數沒有產品層固定的 100 筆上限；最大同時執行數仍為 100，實際批次規模受 Java 整數範圍、H2 儲存空間與主機資源限制
- HTTP Request 轉換為 Bash/zsh 或 PowerShell `curl.exe` 指令
- 命名 Environment、`{{variable}}` 執行期替換與 ZIP 匯入匯出
- Light / Dark 工作台、可搜尋的 Collections、可調整 Sidebar / Response 與窄版導覽抽屜

本次介面改版與驗收方式見 [UIUX 改版規格](docs/UIUX_REDESIGN.md)。
欄位規則、舊 BUR 設定相容與回應解碼見 [Request 欄位規則](docs/REQUEST_FIELD_RULES.md)。

## 環境需求

- Java 17
- 線上首次建置需要可取得 Gradle、Node.js 與 Yarn 依賴
- 離線建置需先準備 Gradle Maven repository 與 Yarn cache，詳見 [離線建置指南](docs/java-gradle-offline-maven-repo-task.md)

## 專案結構

```text
post-bubi/
  post-bubi-api/       Spring Boot API、資料存取與整合測試
  post-bubi-ui/        Vue 3 工作台與 UI resource JAR
  data/CodeTable/      兩個必要 BUR CodeTable，會打入 executable JAR
  data/TBConvert.jar   BUR 轉碼函式庫，會打入 executable JAR
  data/proto/          gRPC proto 樣本與 import root 測試資料
  gradle/              Gradle wrapper 與離線 Maven repository task
  docs/                規格、進度與專題文件
```

`data/files/`、`data/protos/`、H2 database、logs、build、dist、node_modules 與 IDE 設定都是本機執行資料或可重建產物，不納入 Git。

## 建置與啟動

建立正式 JAR：

```bash
./gradlew clean :post-bubi-api:bootJar
```

產物：

```text
post-bubi-api/build/libs/post-bubi.jar
```

啟動：

```bash
java -jar post-bubi-api/build/libs/post-bubi.jar
```

預設網址：

```text
http://localhost:18080
```

正式部署時，CodeTable 與 TBConvert 已包含在 JAR 內，不需要另外複製。使用者上傳的 proto、Collection 與執行資料會寫在 JAR 執行目錄下的 `data/`。

## 開發指令

完整自動化測試：

```bash
./gradlew :post-bubi-api:test
```

後端開發模式：

```bash
./gradlew :post-bubi-api:bootRun -Pprofile=local
```

前端開發模式：

```bash
cd post-bubi-ui
yarn
yarn dev
```

前端 production build：

```bash
./gradlew :post-bubi-ui:yarn_build_prod
```

## 離線建置

產生 Maven layout 離線依賴包：

```bash
./gradlew zipOfflineMavenRepo
```

使用離線 repository 建置：

```bash
./gradlew --offline \
  -PofflineRepo=/path/to/offline-maven-repo \
  :post-bubi-api:bootJar
```

`data/proto/common/*.proto` 使用 `proto/common/...` import path，因此直接解析樣本檔時 include root 是 `data`。一般使用者可從 UI 上傳 proto，系統會保存到本機 `data/protos/`。

## Maven POM

Gradle publication POM、Spring BOM 展開方式，以及產生 compile、runtime、test、Gradle buildscript 固定版本 POM 的操作，請參閱 [完整 Maven POM 指南](docs/MAVEN_FULL_DEPENDENCY_POM_GUIDE.md)。

## Log

預設輸出至 JAR 同層：

```text
logs/post-bubi.log
```

關閉檔案 log：

```bash
java -jar post-bubi.jar --post-bubi.logging.file.enabled=false
```

指定位置：

```bash
java -jar post-bubi.jar --post-bubi.logging.file.name=/path/to/post-bubi.log
```

## 文件

- [開發規格](docs/DEVELOPMENT_SPEC.md)：產品範圍、架構、API、資料模型與驗收條件
- [開發進度](docs/DEVELOPMENT_PROGRESS.md)：目前完成狀態、驗證方式與已知限制
- [gRPC BUR 功能](docs/GRPC_BUR_COMPOSER_FEATURE.md)：組包、轉碼、API 與部署細節
- [離線 Maven repository](docs/java-gradle-offline-maven-repo-task.md)：離線依賴包製作與驗證

## Git 規範

- 推送遠端前必須先取得使用者明確同意。
- Commit 訊息必須使用繁體中文並清楚描述異動。
- 不提交 IDE 設定、runtime data、cache、build output、壓縮備份或原始分析 notebook。
