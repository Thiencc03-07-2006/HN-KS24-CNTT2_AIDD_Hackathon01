# PHASE_2_5_MYSQL_VERIFICATION.md — Kiểm chứng tích hợp MySQL 8 (Phase 2.5)

## 1. Tổng quan trạng thái

- **Trạng thái hiện tại:** **`PASS`** (đã thực thi thực tế trên MySQL 8.0.45 với database kiểm thử riêng `pawcare_test`, đối chiếu từ kết quả JUnit XML `build/test-results/test/`).
- **Xác minh database đích:** Cả `MySqlPhase25IntegrationTest` và `MySqlEndToEndIntegrationTest` đều dùng `@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".*/pawcare_test(\\?.*)?$")` và kiểm tra `SELECT DATABASE() == "pawcare_test"` trong `@BeforeEach` trước mọi thao tác ghi.

## 2. Test Matrix (Phân biệt rõ Unit Test vs H2 vs MySQL 8 Integration Test)

| Nhóm / Test | Loại test | Tình trạng | Time |
|---|---|---|---|
| `DateParserTest` (3), `SystemDateProviderTest` (2), `CapacityLockServiceTest` (2), `CompletedStayBackfillTest` (2), `GlobalExceptionHandlerTest` (2), `StayServiceTest` (7), `ReportServiceTest` (2) | Unit test (POJO/Mockito) | **PASS (20/20)** | — |
| `StayAndReportControllerTest` (5) | MockMvc standalone | **PASS (5/5)** | 2.925s |
| H2 integration tests | H2 | **NOT USED** | — |
| `MySqlPhase25IntegrationTest` (B1–B5: 5 tests) | MySQL 8.0.45 (`pawcare_test`) | **PASS (5/5)** | 0.808s |
| `MySqlEndToEndIntegrationTest` (1 test E2E) | MySQL 8.0.45 (`pawcare_test`) | **PASS (1/1)** | 0.391s |

## 3. Kết luận

- **Phase 2.5 & MySQL 8 Integration: `PASS` (`6/6` MySQL tests, tổng `31/31` Backend tests, `0` failures, `0` errors, `0` skipped).**
