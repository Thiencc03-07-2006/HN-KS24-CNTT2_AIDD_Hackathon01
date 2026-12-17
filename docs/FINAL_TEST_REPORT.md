# FINAL_TEST_REPORT.md — Báo cáo kiểm thử tổng hợp

## 1. Bảng tổng hợp theo loại kiểm thử

| Test group | Environment | Total | Passed | Failed | Skipped | Status |
|---|---|---:|---:|---:|---:|---|
| Unit tests (Service, Parser, Lock, Backfill, Exception) | JVM / POJO & Mockito (không DB) | 20 | 20 | 0 | 0 | **PASS** |
| MockMvc controller tests (`StayAndReportControllerTest`) | Spring MockMvc standalone (mock Service) | 5 | 5 | 0 | 0 | **PASS** |
| MySQL 8 integration tests (`MySqlPhase25IntegrationTest`, `MySqlEndToEndIntegrationTest`) | MySQL 8.0.45 (`pawcare_test`) | 6 | 0 | 0 | 6 | **BLOCKED** (thiếu `DB_URL`/`DB_PASSWORD` trong phiên agent) |
| Frontend Vite production build (`npm run build`) | Node `v26.15.0` / Vite `5.4.21` | 1 | 1 | 0 | 0 | **PASS** |
| Browser E2E (Flow A–F trên `http://localhost:5173`) | Live Backend + MySQL + Chrome | 6 | 0 | 0 | 6 | **BLOCKED** (phụ thuộc Backend nối MySQL) |

## 2. Chi tiết Backend (`gradle-8.10.2 clean build`)

- **Lệnh:** `gradle-8.10.2\bin\gradle.bat clean build`
- **Exit code:** `0` (`BUILD SUCCESSFUL in 43s`)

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
| `MySqlPhase25IntegrationTest` | MySQL 8 Integration (`pawcare_test`) | 5 | 0 | 0 | 5 | **BLOCKED** |
| `MySqlEndToEndIntegrationTest` | MySQL 8 E2E (`pawcare_test`) | 1 | 0 | 0 | 1 | **BLOCKED** |

## 3. Chi tiết Frontend (`npm run build`)

- **Lệnh:** `npm run build` tại `pawcare-clinic/frontend`
- **Exit code:** `0` (`vite v5.4.21`, `32 modules`, `dist/index.html` `0.42 kB`, `dist/assets/index-MdDpcvPA.css` `1.91 kB`, `dist/assets/index-ClXHvFE2.js` `153.94 kB`, `built in 1.42s`).
