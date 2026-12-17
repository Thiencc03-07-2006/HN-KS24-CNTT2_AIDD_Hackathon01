# PHIẾU NỘP BÀI – HACKATHON 01 (150 PHÚT)

- **Mã đề:** 01
- **Họ và tên:** (Điền họ và tên trước khi nộp)
- **Lớp:** (Điền tên lớp trước khi nộp)
- **Link repository GitHub:** (Điền link GitHub trước khi nộp)
- **Hệ điều hành:** Windows 11
- **Phiên bản Java, Gradle, Node:** Java Temurin `17.0.21.1`, Gradle `8.10.2`, Node.js `v26.15.0` (`npm 11.21.3`)

---

## 1. Tóm tắt quy trình AI-Driven & Tài liệu trong repository
Liệt kê đường dẫn các tệp quy ước, phân tích/đặc tả và kế hoạch bạn đã tạo trong repository:

```text
- AGENTS.md (quy ước kiểm soát AI Agent, bảo mật .env, phân tầng, transaction, BigDecimal, LocalDate)
- docs/REQUIREMENTS.md (đặc tả chi tiết REQ-00..REQ-10, input/output/HTTP status/DB/UI và phạm vi không làm)
- docs/BUSINESS_RULES.md (nguồn chân lý công thức giá, sức chứa, locking INSERT IGNORE + FOR UPDATE, phí đổi lịch, PAW10, báo cáo ngày, backfill)
- docs/EDGE_CASES.md (53 trường hợp biên EC-01..EC-53)
- docs/IMPLEMENTATION_PLAN.md (kế hoạch chia phase từ Phase 0 đến Phase 10)
- docs/TEST_PLAN.md (kế hoạch test case chi tiết cho Vấn đề 1, 2, 3, concurrency, UI)
- docs/FINAL_REQUIREMENTS_TRACEABILITY.md (bảng truy vết yêu cầu đề thi gốc)
- docs/DIFF_CRITIQUE.md (phản biện 3 lỗi nghiêm trọng trong sample-agent.diff)
- docs/FINAL_TEST_REPORT.md, docs/FINAL_HACKATHON_REPORT.md, docs/SUBMISSION_CHECKLIST.md
```

---

## 2. Bằng chứng chạy thật – Vấn đề 1 (Quản lý đơn cốt lõi: Danh sách, Lọc, Tạo đơn, Huỷ đơn)
Dán đầu vào và kết quả chạy thực tế (cả ca thành công lẫn ca lỗi biên như tìm `" milo "`, trạng thái sai, đầy 4 chuồng, huỷ đơn đã huỷ):

```text
- **MySQL 8 integration (`pawcare_test`):** `MySqlPhase25IntegrationTest` (`5/5 PASS`), `MySqlEndToEndIntegrationTest` (`1/1 PASS`) — đã xác minh từ JUnit XML (`31/31 PASS`, `0` skipped).
- **Live Browser E2E (`http://localhost:5173`):** `BLOCKED` trong phiên agent do thiếu `DB_URL`/`DB_USERNAME`/`DB_PASSWORD` ở shell con để khởi động `bootRun`.
- **Tổng hợp:** Toàn bộ logic Vấn đề 1 đã được kiểm chứng thực tế trên MySQL 8 (`pawcare_test`); còn bước chạy live API + trình duyệt:
  - `GET /api/stays`, `GET /api/stays?petName=%20milo%20`, `GET /api/stays?status=BOOKED`, `GET /api/stays?status=INVALID` (`400`)
  - `POST /api/stays` hợp lệ (`201`), ngày sai/quá khứ/đêm 0/31 (`400`), `SMALL` ngày `2026-12-26` (`409`), `LARGE` ngày `2026-12-26` (`201`)
  - `POST /api/stays/1/cancel` (`200`), `POST /api/stays/4/cancel` (`409`), `POST /api/stays/9999/cancel` (`404`)
```

---

## 3. Bằng chứng chạy thật – Vấn đề 2 (Đổi ngày nhận chuồng & Lịch sử đổi lịch)
Dán đầu vào và kết quả chạy thực tế (phí 0%, phí 15%, phí 30%, chặn lần 3, chặn đầy 4 chỗ cùng loại, lịch sử đổi):

```text
- **MySQL 8 integration (`pawcare_test`):** `MySqlPhase25IntegrationTest` (`5/5 PASS`), `MySqlEndToEndIntegrationTest` (`1/1 PASS`) — xác minh khóa `INSERT IGNORE` + `PESSIMISTIC_WRITE`, giới hạn 2 lần, lịch sử bền vững và rollback nguyên tử.
- **Live Browser E2E (`http://localhost:5173`):** `BLOCKED` trong phiên agent do thiếu `DB_URL`/`DB_USERNAME`/`DB_PASSWORD` ở shell con.
Khi chạy live với `PAWCARE_TODAY=2026-12-20`, dán thêm log request/response thật cho:
- Phí 0%: POST /api/stays/1/reschedule {"newDate":"2026-12-27"} (200, fee=0)
- Phí 15%: POST /api/stays/2/reschedule {"newDate":"2026-12-29"} (200, fee=90000)
- Phí 30% + tách SMALL/LARGE: POST /api/stays/3/reschedule {"newDate":"2026-12-26"} (200, fee=150000)
- Chặn lần 3 (409), chặn đầy 4 SMALL 2026-12-26 (409), chặn trùng ngày cũ/ngày sai (400), chặn CANCELLED/COMPLETED (409)
- GET /api/stays/2/reschedules trước và sau khi restart Backend (200, dữ liệu còn nguyên)
```

---

## 4. Bằng chứng chạy thật – Vấn đề 3 (Hoàn tất đơn với PAW10 & Báo cáo theo ngày)
Dán đầu vào và kết quả chạy thực tế (hoàn tất đơn #2 có PAW10, từ chối mã sai/đơn 1 đêm, báo cáo ngày 2026-12-29 & 2026-12-26):

```text
- **MySQL 8 integration (`pawcare_test`):** `MySqlEndToEndIntegrationTest` (`1/1 PASS`) — xác minh `PAW10`, `finalAmount`, chặn `CANCELLED`/`COMPLETED` (`409`), và đối chiếu báo cáo ngày trên MySQL 8.
- **Live Browser E2E (`http://localhost:5173`):** `BLOCKED` trong phiên agent do thiếu `DB_URL`/`DB_USERNAME`/`DB_PASSWORD` ở shell con.
Khi chạy live, dán thêm log request/response thật cho:
- POST /api/stays/2/complete {"loyaltyCode":"PAW10"} (200, discount=60000, finalAmount=630000)
- POST /api/stays/6/complete {"loyaltyCode":"PAW10"} (400, đơn 1 đêm) và mã sai (400)
- Chặn hủy/đổi/hoàn tất lại đơn #2 sau COMPLETED (409)
- GET /api/reports/daily?reportDate=2026-12-26 và reportDate=2026-12-29 (200, khớp SQL)
- GET /api/reports/daily (400) và reportDate=2026-02-31 (400)
```

---

## 5. Phản biện mã agent – Vấn đề 4 (`sample-agent.diff`)

| STT | Vị trí / Đoạn mã lỗi | Hậu quả khi chạy thực tế | Cách sửa đúng |
|---|---|---|---|
| 1 | `StayService.cancelStay` (`sample-agent.diff` dòng 9–11): xóa bỏ đoạn `if (stay.getStatus() != StayStatus.BOOKED) { throw new ApiException(HttpStatus.CONFLICT, ...); }` | Cho phép hủy cả đơn đã `CANCELLED` (lẽ ra `409`) và ghi đè đơn đã `COMPLETED` thành `CANCELLED`, phá vỡ trạng thái thanh toán và làm sai lệch báo cáo doanh thu. | Khôi phục kiểm tra `if (stay.getStatus() != StayStatus.BOOKED)` và ném `ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled")` trước khi cập nhật trạng thái. |
| 2 | `StayService.rescheduleStay` (`sample-agent.diff` dòng 27–30): `stayRepository.countByCheckInDateAndStatus(newDate, StayStatus.BOOKED)` | Đếm gộp cả `SMALL` và `LARGE` vào trần 4 chỗ (không lọc `kennelType`) và không loại trừ chính đơn đang đổi (`id <> stayId`). Ví dụ ngày `2026-12-26` đầy 4 `SMALL`, đổi đơn `LARGE` (`#3`) sang sẽ bị chặn nhầm `409` dù `LARGE` trống `0/4`. | Khóa slot `(newDate, stay.getKennelType())` và đếm bằng `countByCheckInDateAndKennelTypeAndStatusAndIdNot(newDate, stay.getKennelType(), StayStatus.BOOKED, stay.getId())`. |
| 3 | `StayService.rescheduleStay` (`sample-agent.diff` dòng 32–35): `long daysBefore = ChronoUnit.DAYS.between(stay.getCheckInDate(), newDate);` | Đo khoảng cách từ ngày cũ đến ngày mới thay vì từ `TODAY` (`PAWCARE_TODAY`) đến `oldCheckInDate`. Ví dụ `TODAY=2026-12-20`, đơn `#2` (`2026-12-22`, phải thu `15%` = `90.000 VND`) đổi sang `2026-12-29` bị tính nhầm `0 VND`; đổi lùi ra `-1` cũng bị `0 VND`; đơn quá hạn không bị chặn `409`. | Dùng `ChronoUnit.DAYS.between(today, stay.getCheckInDate())`; nếu `< 0` trả `409`; tính `15%`/`30%` bằng `BigDecimal` (`RoundingMode.HALF_UP`). *(Lưu ý thêm: diff cũng trả `List.of()` không lưu `reschedule_logs`, thiếu validate `newDate < TODAY` / trùng ngày cũ, và thiếu `@Transactional`.)* |

---

## 6. Rà soát thay đổi, Build React & Lịch sử Git
Dán kết quả `git log --oneline`, `git diff --stat` (hoặc `git log --stat -n 3`), `git status` và kết quả `npm run build` ở `frontend/`:

```text
=== npm run build (frontend/) ===
vite v5.4.21 building for production...
transforming...
✓ 32 modules transformed.
dist/index.html                   0.42 kB │ gzip:  0.28 kB
dist/assets/index-MdDpcvPA.css    1.91 kB │ gzip:  0.79 kB
dist/assets/index-ClXHvFE2.js   153.94 kB │ gzip: 49.21 kB
✓ built in 1.42s

=== backend/ test suite (JUnit XML verified) ===
31/31 tests PASS (0 failures, 0 errors, 0 skipped):
- Unit tests: 20/20 PASS
- MockMvc controller tests: 5/5 PASS
- MySQL 8 integration tests (pawcare_test): 6/6 PASS (MySqlPhase25IntegrationTest: 5, MySqlEndToEndIntegrationTest: 1)

=== Live Browser E2E ===
BLOCKED trong phiên agent (chưa khởi động được bootRun do thiếu DB_URL/DB_USERNAME/DB_PASSWORD ở shell con).

=== git log --oneline (xem bản cập nhật mới nhất bằng `git log --oneline`) ===
c8087f7 docs: align test summary table and traceability counts
612a97f docs: complete diff critique, test reports, and hackathon submission
174a301 feat(frontend): integrate PawCare booking, rescheduling, checkout, and report UI
51fb5c9 test(backend): add MySQL 8 integration tests and phase 2.5 verification report
389f157 feat(backend): implement stay management, rescheduling, checkout, and daily reports
b9aa11d docs: define PawCare rules, specs, edge cases, and test plan
cac1d5d chore: initialize PawCare Clinic hackathon starter
```
