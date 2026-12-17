# FINAL_TEST_REPORT.md — Báo cáo kiểm thử tổng hợp

## 1. Bảng tổng hợp theo loại kiểm thử

| Test group | Environment | Total | Passed | Failed | Skipped | Status |
|---|---|---:|---:|---:|---:|---|
| Unit tests (Service, Parser, Lock, Backfill, Exception) | JVM / POJO & Mockito (không DB) | 20 | 20 | 0 | 0 | **PASS** |
| MockMvc controller tests (`StayAndReportControllerTest`) | Spring MockMvc standalone (mock Service) | 5 | 5 | 0 | 0 | **PASS** |
| MySQL 8 integration tests (`MySqlPhase25IntegrationTest`, `MySqlEndToEndIntegrationTest`) | MySQL 8.0.45 (`pawcare_test`) | 6 | 6 | 0 | 0 | **PASS** |
| Live API verification (Health, Vite proxy, List/Filter, Create, Cancel, Reschedule, Checkout `PAW10`, Report, Capacity 4/4) | Live Backend `:8080` + Vite `:5173` + `pawcare_test` | 24 | 24 | 0 | 0 | **PASS** |
| Frontend Vite production build (`npm run build`) | Node `v26.15.0` / Vite `5.4.21` | 1 | 1 | 0 | 0 | **PASS** |
| Browser E2E (tải trang, danh sách, tạo đơn, tìm kiếm, hủy, đổi lịch + lịch sử, checkout `PAW10`, báo cáo ngày, lỗi validation) | Chrome Headless (profile tạm, CDP) + Live `:5173`/`:8080` + `pawcare_test` | 9 | 9 | 0 | 0 | **PASS** |

## 2. Chi tiết Browser E2E & Ảnh bằng chứng

- **Kết quả:** `9/9` luồng UI PASS, `0` lỗi JavaScript console (`CONSOLE_ERROR_COUNT: 0`), `29` lượt gọi `/api/*` qua Vite proxy.
- **Thư mục ảnh chụp màn hình thật:** `pawcare-clinic/docs/evidence/`
  - `01-booking-list.png`
  - `02-create-booking.png`
  - `03-search-booking.png`
  - `04-cancel-booking.png`
  - `05-reschedule-booking.png`
  - `06-checkout-paw10.png`
  - `07-daily-report.png`
  - `08-validation-error.png`

## 3. Chi tiết Backend (JUnit XML: `31/31 PASS`, `0` skipped)

| Test Suite | Loại | Tests | Failures | Errors | Skipped | Time | Kết luận |
|---|---|---:|---:|---:|---:|---:|---|
| `StayAndReportControllerTest` | MockMvc Controller | 5 | 0 | 0 | 0 | 2.925s | **PASS** |
| `StayServiceTest` | Unit (Mockito) | 7 | 0 | 0 | 0 | 0.230s | **PASS** |
| `ReportServiceTest` | Unit (Mockito) | 2 | 0 | 0 | 0 | 0.012s | **PASS** |
| `GlobalExceptionHandlerTest` | Unit (POJO) | 2 | 0 | 0 | 0 | 0.041s | **PASS** |
| `CapacityLockServiceTest` | Unit (Mockito) | 2 | 0 | 0 | 0 | 0.154s | **PASS** |
| `CompletedStayBackfillTest` | Unit (Mockito) | 2 | 0 | 0 | 0 | 0.060s | **PASS** |
| `DateParserTest` | Unit (POJO) | 3 | 0 | 0 | 0 | 0.006s | **PASS** |
| `SystemDateProviderTest` | Unit (POJO) | 2 | 0 | 0 | 0 | 0.002s | **PASS** |
| `MySqlPhase25IntegrationTest` | MySQL 8 Integration (`pawcare_test`) | 5 | 0 | 0 | 0 | 0.808s | **PASS** |
| `MySqlEndToEndIntegrationTest` | MySQL 8 E2E (`pawcare_test`) | 1 | 0 | 0 | 0 | 0.391s | **PASS** |
| **Tổng Backend** | — | **31** | **0** | **0** | **0** | — | **PASS** |
