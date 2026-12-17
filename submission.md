# PHIẾU NỘP BÀI – HACKATHON 01 (150 PHÚT)

- **Mã đề:** 01
- **Họ và tên:** Cao Chí Thiện
- **Lớp:** HN-KS24-CNTT2
- **Link repository GitHub:** https://github.com/Thiencc03-07-2006/HN-KS24-CNTT2_AIDD_Hackathon01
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
(Thực thi live API trên `http://localhost:8080`, `pawcare_test`, `PAWCARE_TODAY=2026-12-20`; Browser E2E trên Chrome bị `BLOCKED` do chưa bật remote debugging `DevToolsActivePort`)

- Health: `GET /api/health` (8080 & 5173 proxy) -> `200 {"today":"2026-12-20","ok":true}`
- Lọc sai trạng thái: `GET /api/stays?status=INVALID` -> `400 {"error":"status must be one of BOOKED, CANCELLED, COMPLETED"}`
- Tạo đơn hợp lệ (trim 2 đầu): `POST /api/stays` `{"petName":"  E2E_Milo  ",...,"kennelType":"SMALL","checkInDate":"2099-03-10","nights":2}` -> `201 {"id":22,"petName":"E2E_Milo",...,"totalPrice":400000,"status":"BOOKED"}`
- Ngày không hợp lệ / quá khứ: `2026-02-31` -> `400 {"error":"checkInDate is not a valid calendar date"}`; `2026-12-19` -> `400 {"error":"checkInDate must not be before TODAY"}`
- Tìm kiếm trim + không phân biệt hoa thường: `GET /api/stays?petName=%20e2e_milo%20` -> `200 [{"id":22,"petName":"E2E_Milo",...}]`
- Đầy 4 chỗ `SMALL` ngày `2099-03-20` & `LARGE` độc lập: `CapS1..CapS4` -> `201`; `CapS5` -> `409 {"error":"No capacity left for SMALL on 2099-03-20"}`; `CapL1` (`LARGE`) -> `201 {"id":29,"totalPrice":250000}`
- Huỷ đơn: `POST /api/stays/24/cancel` -> `200 {"id":24,...,"status":"CANCELLED"}`; huỷ lại -> `409 {"error":"Only BOOKED stays can be cancelled"}`; ID `999999` -> `404 {"error":"Stay not found"}`
```

---

## 3. Bằng chứng chạy thật – Vấn đề 2 (Đổi ngày nhận chuồng & Lịch sử đổi lịch)
Dán đầu vào và kết quả chạy thực tế (phí 0%, phí 15%, phí 30%, chặn lần 3, chặn đầy 4 chỗ cùng loại, lịch sử đổi):

```text
(Thực thi live API trên `http://localhost:8080`, `pawcare_test`, `PAWCARE_TODAY=2026-12-20`; MySQL integration `MySqlPhase25IntegrationTest` `5/5 PASS`; Browser E2E `BLOCKED`)

- Đổi lịch lần 1 (`#23 E2E_Bong`, `2099-03-12` -> `2099-03-15`): `200 {"stay":{"id":23,...,"rescheduleCount":1,"totalFee":0},"fee":0,"history":[{"id":4,"stayId":23,"oldCheckInDate":"2099-03-12","newCheckInDate":"2099-03-15","daysInAdvance":26380,"fee":0,"performedAt":"2026-12-20"}]}`
- Đổi lịch lần 2 (`2099-03-15` -> `2099-03-16`): `200 {"stay":{"id":23,...,"rescheduleCount":2,"totalFee":0},"fee":0,"history":[...,{"id":5,...,"oldCheckInDate":"2099-03-15","newCheckInDate":"2099-03-16"}]}`
- Chặn đổi lịch lần 3: `POST /api/stays/23/reschedule {"newDate":"2099-03-17"}` -> `409 {"error":"Maximum reschedule limit reached"}`
- Xem lịch sử: `GET /api/stays/23/reschedules` -> `200` (trả đủ 2 bản ghi `#4`, `#5` từ MySQL)
```

---

## 4. Bằng chứng chạy thật – Vấn đề 3 (Hoàn tất đơn với PAW10 & Báo cáo theo ngày)
Dán đầu vào và kết quả chạy thực tế (hoàn tất đơn #2 có PAW10, từ chối mã sai/đơn 1 đêm, báo cáo ngày 2026-12-29 & 2026-12-26):

```text
(Thực thi live API trên `http://localhost:8080`, `pawcare_test`, `PAWCARE_TODAY=2026-12-20`)

- Mã ưu đãi không hợp lệ: `POST /api/stays/22/complete {"loyaltyCode":"INVALID"}` -> `400 {"error":"Invalid loyaltyCode"}`
- Hoàn tất `#23 E2E_Bong` với `PAW10`: `200 {"id":23,"totalPrice":600000,"rescheduleCount":2,"totalFee":0,"discount":60000,"finalAmount":540000,"status":"COMPLETED"}`
- Hoàn tất lại đơn đã `COMPLETED`: `409 {"error":"Only BOOKED stays can be completed"}`
- Báo cáo ngày `2099-03-16`: `GET /api/reports/daily?reportDate=2099-03-16` -> `200 {"reportDate":"2099-03-16","capacity":{"SMALL":{"capacity":4,"bookedCount":0,"availableCount":4},"LARGE":{"capacity":4,"bookedCount":0,"availableCount":4}},"revenue":{"completedCount":1,"totalOriginalRevenue":600000,"totalRescheduleFee":0,"totalDiscount":60000,"totalRevenue":540000}}`
- Báo cáo ngày `2099-03-20`: `200 {"capacity":{"SMALL":{"bookedCount":4,"availableCount":0},"LARGE":{"bookedCount":1,"availableCount":3}},...}`
- Thiếu `reportDate`: `GET /api/reports/daily` -> `400 {"error":"reportDate must not be empty"}`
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

=== Live API verification ===
24/24 live requests PASS trên http://localhost:8080 & Vite proxy http://localhost:5173 (pawcare_test).

=== Browser E2E & Screenshots ===
PASS (9/9 luồng UI trên Chrome Headless profile tạm qua CDP, 0 lỗi console, 29 lượt gọi /api/*).
Ảnh chụp màn hình thật lưu tại pawcare-clinic/docs/evidence/:
01-booking-list.png .. 08-validation-error.png.

=== git log --oneline (xem bản cập nhật mới nhất bằng `git log --oneline`) ===
c8087f7 docs: align test summary table and traceability counts
612a97f docs: complete diff critique, test reports, and hackathon submission
174a301 feat(frontend): integrate PawCare booking, rescheduling, checkout, and report UI
51fb5c9 test(backend): add MySQL 8 integration tests and phase 2.5 verification report
389f157 feat(backend): implement stay management, rescheduling, checkout, and daily reports
b9aa11d docs: define PawCare rules, specs, edge cases, and test plan
cac1d5d chore: initialize PawCare Clinic hackathon starter
```
