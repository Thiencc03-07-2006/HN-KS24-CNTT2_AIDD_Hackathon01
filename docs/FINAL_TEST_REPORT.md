# FINAL_TEST_REPORT.md — Báo cáo kiểm thử tổng hợp

## 1. Backend (`gradle-8.10.2 clean build`)

- **Lệnh:** `gradle-8.10.2\bin\gradle.bat clean build`
- **Exit code:** `0` (`BUILD SUCCESSFUL in 43s`)
- **Kết quả chi tiết theo bộ test:**

| Test Suite | Loại | Tests | Failures | Errors | Skipped | Kết luận |
|---|---|---:|---:|---:|---:|---|
| `StayAndReportControllerTest` | MockMvc Controller | 5 | 0 | 0 | 0 | **PASS** |
| `StayServiceTest` | Unit (Mockito) | 7 | 0 | 0 | 0 | **PASS** |
| `ReportServiceTest` | Unit (Mockito) | 2 | 0 | 0 | 0 | **PASS** |
| `GlobalExceptionHandlerTest` | Unit (POJO) | 2 | 0 | 0 | 0 | **PASS** |
| `CapacityLockServiceTest` | Unit (Mockito) | 2 | 0 | 0 | 0 | **PASS** |
| `CompletedStayBackfillTest` | Unit (Mockito) | 2 | 0 | 0 | 0 | **PASS** |
| `DateParserTest` | Unit (POJO) | 3 | 0 | 0 | 0 | **PASS** |
| `SystemDateProviderTest` | Unit (POJO) | 2 | 0 | 0 | 0 | **PASS** |
| `MySqlPhase25IntegrationTest` | MySQL 8 Integration (`pawcare_test`) | 5 | 0 | 0 | 5 | **BLOCKED** (skip trong phiên agent do thiếu `DB_URL`/`DB_PASSWORD`) |
| `MySqlEndToEndIntegrationTest` | MySQL 8 E2E (`pawcare_test`) | 1 | 0 | 0 | 1 | **BLOCKED** (skip trong phiên agent do thiếu `DB_URL`/`DB_PASSWORD`) |

- **Tổng kết Backend Unit & MockMvc:** **`25/25 PASS`** (`0` failures, `0` errors).
- **Tổng kết MySQL 8 Integration:** **`0/6` đã chạy trong phiên agent (`6` skipped → `BLOCKED`)**.

## 2. Frontend (`npm install` & `npm run build`)

- **Lệnh:** `npm install` + `npm run build` tại `pawcare-clinic/frontend`
- **Exit code:** `0` (`vite v5.4.21 building for production... ✓ 32 modules transformed. ✓ built in 1.42s`)
- **Output bundle:** `dist/index.html` (`0.42 kB`), `dist/assets/index-MdDpcvPA.css` (`1.91 kB`), `dist/assets/index-ClXHvFE2.js` (`153.94 kB`).
- **Trạng thái:** **`PASS`** (build production); **Browser live E2E** đang **`BLOCKED`** do Backend chưa nối được MySQL trong phiên agent.
