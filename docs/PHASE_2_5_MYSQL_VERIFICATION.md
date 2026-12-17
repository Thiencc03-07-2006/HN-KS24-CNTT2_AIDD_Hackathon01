# PHASE_2_5_MYSQL_VERIFICATION.md — Kiểm chứng tích hợp MySQL 8 (Phase 2.5)

## 1. Tổng quan trạng thái

- **Trạng thái hiện tại:** **`BLOCKED`** (ở bước thực thi trên MySQL 8 thật từ phiên lệnh của agent).
- **Lý do:** Trong phiên shell cô lập của agent, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `PAWCARE_TODAY` đều ở trạng thái `MISSING` (không đọc `.env`, không đoán mật khẩu).
- **Đã hoàn thành:**
  - Audit mã nguồn & cấu hình Phase 2.
  - Bổ sung 2 phương thức đếm sức chứa vào `StayRepository`.
  - Viết bộ integration test MySQL 8 thật `MySqlPhase25IntegrationTest` (chỉ kích hoạt khi `DB_URL` trỏ đúng `pawcare_test` và `DB_PASSWORD` khác rỗng, xác minh `SELECT DATABASE() = 'pawcare_test'` trước mọi thao tác ghi, không `DROP`/`TRUNCATE`, tự dọn dẹp theo khoảng ngày `2099-01-10..2099-01-20`).
  - Regression unit tests (`11/11` PASS) với `gradle-8.10.2 clean test`.

## 2. Những file đã thêm / sửa

- Sửa: `pawcare-clinic/backend/src/main/java/com/pawcare/repository/StayRepository.java` (thêm `countByCheckInDateAndKennelTypeAndStatus` và `countByCheckInDateAndKennelTypeAndStatusAndIdNot`).
- Thêm: `pawcare-clinic/backend/src/test/java/com/pawcare/integration/MySqlPhase25IntegrationTest.java` (5 integration test B1–B5 cho MySQL 8).
- Thêm: `docs/PHASE_2_5_MYSQL_VERIFICATION.md` (báo cáo này).

## 3. Test Matrix (Phân biệt rõ Unit Test vs H2 vs MySQL 8 Integration Test)

| Nhóm / Test | Loại test | Tình trạng | Ghi chú |
|---|---|---|---|
| `DateParserTest` (3 tests) | Unit test (POJO) | **PASS** | Chạy thật qua `gradle clean test` |
| `SystemDateProviderTest` (2 tests) | Unit test (POJO) | **PASS** | Chạy thật qua `gradle clean test` |
| `CapacityLockServiceTest` (2 tests) | Unit test (Mockito) | **PASS** | Kiểm chứng thứ tự gọi mock, không thay thế MySQL |
| `CompletedStayBackfillTest` (2 tests) | Unit test (Mockito) | **PASS** | Kiểm chứng `SmartInitializingSingleton` + truyền exception |
| `GlobalExceptionHandlerTest` (2 tests) | Unit test (POJO) | **PASS** | Kiểm chứng JSON `{ "error": "..." }` |
| H2 integration tests | H2 | **NOT USED** | Không sử dụng H2 thay cho MySQL |
| `MySqlPhase25IntegrationTest.b1_schemaDefaultsNullableFkAndUniqueConstraintMatchSpec` | MySQL 8 integration (`pawcare_test`) | **BLOCKED** | Bị skip trong phiên agent do thiếu `DB_URL`/`DB_PASSWORD` |
| `MySqlPhase25IntegrationTest.b2_capacityLockIsIdempotentIndependentAndSerializesConcurrentTransactions` | MySQL 8 integration (`pawcare_test`) | **BLOCKED** | Bị skip trong phiên agent do thiếu `DB_URL`/`DB_PASSWORD` |
| `MySqlPhase25IntegrationTest.b3_capacityRulesAndConcurrentLastSlotBookingNeverExceedFour` | MySQL 8 integration (`pawcare_test`) | **BLOCKED** | Bị skip trong phiên agent do thiếu `DB_URL`/`DB_PASSWORD` |
| `MySqlPhase25IntegrationTest.b4_backfillIsIdempotentPreservesExistingAndImplementsReadinessContract` | MySQL 8 integration (`pawcare_test`) | **BLOCKED** | Bị skip trong phiên agent do thiếu `DB_URL`/`DB_PASSWORD` |
| `MySqlPhase25IntegrationTest.b5_transactionRollbackLeavesNoPartialStayOrRescheduleLog` | MySQL 8 integration (`pawcare_test`) | **BLOCKED** | Bị skip trong phiên agent do thiếu `DB_URL`/`DB_PASSWORD` |

## 4. Bằng chứng lệnh chạy và hướng dẫn chạy từ PowerShell đã cấu hình

Trong phiên PowerShell của bạn (nơi đã thiết lập `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `PAWCARE_TODAY` trỏ vào `pawcare_test`), chạy:

```powershell
cd D:\Doanh nghiep\AI_Driven_Software_Development\S9\starter-kit\pawcare-clinic\backend
& "$env:USERPROFILE\.gradle\wrapper\dists\gradle-8.10.2-bin\a04bxjujx95o3nb99gddekhwo\gradle-8.10.2\bin\gradle.bat" clean test --tests "com.pawcare.integration.MySqlPhase25IntegrationTest" --info
```

*(Kỳ vọng: `5 tests, 0 failures, 0 errors, 0 skipped` trên `pawcare_test`.)*

## 5. Những vấn đề phát hiện

- Không phát hiện lỗi logic hay lỗi compile trong Phase 2.
- Phiên `run_command` của agent là tiến trình con độc lập nên không kế thừa biến môi trường scope `Process` của terminal PowerShell bên ngoài.

## 6. Những rủi ro còn tồn tại

- Chưa có bằng chứng thực thi thật trên MySQL 8.0.45 cho DDL `DEFAULT 0`, `uk_daily_capacity_lock`, `INSERT IGNORE` + `SELECT ... FOR UPDATE`, concurrency slot thứ 4, backfill và rollback.

## 7. Git status và xác nhận không commit

- Không commit, không push, không tag.
- `database/init.sql`, `sample-agent.diff` và `.env` không bị sửa và `.env` không được track.

## 8. Kết luận

- **Chưa đủ điều kiện chuyển Phase 3 (`BLOCKED`)** cho tới khi `MySqlPhase25IntegrationTest` chạy thực tế trên `pawcare_test` và đạt `5/5 PASS`.
