# Backend API 專案結構

這個專案採用「先按功能分組，再按責任分層」的結構。新功能可以放在自己的功能目錄中，避免所有 API、SQL 和驗證流程堆進同一個 Controller。

```text
com.example.backend_api
├── auth
│   ├── api          HTTP 登入、換發、登出與目前使用者端點
│   ├── dto          登入請求與認證回應格式
│   ├── service      登入流程與認證業務規則
│   └── security     JWT 與 refresh token 的簽發、驗證、輪替
├── config           Spring 共用設定，例如 PasswordEncoder
├── greeting
│   ├── api          問候 API 路由
│   └── dto          問候 API 請求與回應格式
└── user
    ├── api          使用者 API 路由
    ├── dto          使用者 API 請求與回應格式
    ├── repository   使用者 SQL 與資料庫列映射
    └── service      使用者建立和查詢流程
```

## 一個請求如何經過各層

以 `POST /api/users` 註冊為例：

```text
UserController → UserService → UserRepository → PostgreSQL
       ↓              ↓              ↓
   HTTP/JSON       業務流程       SQL/資料列
```

- **api（Controller）**：處理 HTTP 路徑、請求本文、Cookie、Header 和 HTTP 狀態碼；不直接撰寫 SQL。
- **dto**：定義 API 收到或回傳的資料形狀，不把資料庫內部模型直接暴露出去。
- **service**：協調驗證、密碼雜湊、token 發行等應用流程。
- **repository**：集中 SQL 和資料庫結果映射。
- **security**：集中 JWT 和 refresh token 的密碼學操作。
- **config**：放跨功能的 Spring Bean 設定。

## 擴充原則

新增功能時，先新增功能目錄，再依需要建立 `api`、`dto`、`service`、`repository` 子目錄。小功能不必為了形式建立空類別或空目錄；等該層真的有責任時再新增。
