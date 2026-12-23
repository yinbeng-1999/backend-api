# 用這個專案學 CI/CD 與 AI

這個專案是 Java 25、Spring Boot 和 Maven 的後端 API。`.github/workflows/` 裡先放了三條 GitHub Actions 流程：

1. `ci.yml`：push 或 Pull Request 時啟動 PostgreSQL，執行 Maven `verify`。
2. `ai-pr-review.yml`：PR 更新時把文字 diff 送給 OpenAI，將程式碼品質、Bug 和安全建議貼回 PR。
3. `ai-ci-failure-analysis.yml`：CI 失敗後讀取該次執行紀錄，請 OpenAI 歸納原因並貼回 PR；若不是 PR 執行，分析會出現在這條 workflow 的摘要。

## 先理解每個 CI 部件

- **Workflow**：一個自動化流程，由 `.github/workflows/*.yml` 定義。
- **Event**：觸發流程的事件，例如 push、pull request 或另一個 workflow 完成。
- **Job**：一組執行步驟；每個 job 會在 GitHub runner 上執行。
- **Step**：單一動作，例如安裝 JDK、啟動資料庫或跑 Maven。
- **Runner/service**：runner 是工作環境；PostgreSQL service 是這次工作暫時使用的資料庫容器。
- **CI**：每次變更都自動建置、測試，及早回報錯誤。
- **CD**：把通過 CI 的版本部署到測試或正式環境。這個專案還沒有指定部署平台，因此先完成 CI 與 AI 輔助；選好部署目標後再加部署 job。

在這個 repo，`./mvnw --batch-mode --no-transfer-progress verify` 會透過 Maven Wrapper 編譯、執行現有測試並產生建置結果。Workflow 使用一次性的測試資料庫密碼與 JWT key，不應拿去當正式環境設定。應用程式從 `DB_PASSWORD` 讀取資料庫密碼，也要求 `JWT_SECRET`。本機用 PowerShell 啟動前，可在目前終端設定：

```powershell
$env:DB_PASSWORD = '<你的本機 PostgreSQL 密碼>'
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
$rng.Dispose()
```

## 啟用方式

1. 把此專案放進 Git repository，並推送到 GitHub。此工作資料夾目前沒有 `.git`，所以 workflow 尚未連到遠端、也不會自動執行。
2. 在 GitHub repository 的 **Settings → Secrets and variables → Actions → Secrets** 新增 `OPENAI_API_KEY`。
3. 可在同一頁的 **Variables** 新增 `OPENAI_MODEL`，填入你的 OpenAI API 專案可用的模型名稱。未設定時 workflow 使用 `gpt-6.3-astra`；若 API 回報模型無權限或不存在，請改成帳號可用的模型。
4. 先 push workflow 到預設分支，再開 PR。GitHub 會先顯示 CI；PR 更新時 AI review 會更新同一則 AI 意見，CI 失敗時會更新同一則失敗分析。

## AI 與安全

- PR 審查只把 diff（最多 45,000 字元）送到 OpenAI；失敗分析最多送最後 30,000 字元的 CI log。請先確認團隊允許把這些內容交給外部 API。
- 兩個 AI workflow 對常見 token/password 格式做基本遮蔽，但這不是完整的秘密偵測器。不要讓 PR diff 或 CI log 包含真實憑證、個人資料或客戶資料。
- PR review 使用 `pull_request_target`，因為它需要安全地讀取 PR diff 並回寫評論。它只呼叫 GitHub API 取得 diff，不 checkout、不建置、不執行 PR 程式碼。GitHub 特別提醒這種事件擁有較高權限，之後不要在這條 workflow 加上執行 PR 內容的步驟。
- AI 評論是建議，不代替測試、安全掃描或人工審查。CI 的失敗狀態仍由建置與測試結果決定。
- 原本寫在 `src/main/resources/application.properties` 的資料庫密碼已改成 `DB_PASSWORD` 環境變數。因為明文值已經出現在工作目錄，連到 GitHub 或分享程式碼前仍應輪替該資料庫密碼；不要把它貼進 issue、PR 或 AI prompt。

## 建議的練習順序

### 第 1 階段：看懂 CI

檢查 `ci.yml` 的 `on`、`jobs`、`services`、`steps` 和 `env`。開一個只改 README 的分支並建立 PR，觀察 GitHub Actions 如何配置 Java、啟動 PostgreSQL、執行 Maven，最後呈現成功或失敗狀態。

### 第 2 階段：看懂 AI code review

檢查 `ai-pr-review.yml`：它透過 GitHub API 取 diff，以 Responses API 呼叫 OpenAI，再用 repository `GITHUB_TOKEN` 貼評論。觀察它指出的問題，手動核對位置與依據；若結果太吵，調整 prompt 或縮小審查範圍。

### 第 3 階段：看懂失敗分析

在練習分支製造可還原的建置錯誤，查看 CI 失敗後的分析。確認 AI 能指出 log 證據，也能把不確定的地方標成推測；修正後再推送，確認新結果。

### 第 4 階段：再加入部署

選定 Render、AWS、Azure 或其他部署平台後，再新增 staging 部署、健康檢查和手動核准。部署金鑰應存 GitHub Environment secrets，並以 Environment 保護正式環境。

### 第 5 階段：讓 AI 協助測試

讓 AI 依照 service/controller 行為草擬測試案例，再由你檢查預期行為、補邊界條件，最後讓 CI 執行測試。AI 產生的測試也可能把錯誤行為固定下來，不能只看測試變綠。

## 目前尚未完成的環境設定

- 需要 GitHub repository，才能觸發 workflows。
- 需要 GitHub Actions secret `OPENAI_API_KEY` 才能呼叫 AI。
- 正式 CD 需要先選部署平台與 staging 環境。
