# IMPLEMENTATION_PLAN.md — Kế hoạch triển khai theo phase

Tài liệu này chia công việc thành các phase theo đúng thứ tự phụ thuộc. **Chỉ chuyển sang phase kế tiếp khi phase hiện tại đạt tiêu chí hoàn thành và không còn lỗi nghiêm trọng.** Gradle dùng bản cache `gradle-8.10.2\bin\gradle.bat`.

---

## Đã hoàn thành

- **Phase 0 (Read-only Audit):** Khảo sát workspace, công cụ môi trường, starter-kit, `sample-agent.diff`, `AIDD_Hackathon01_Exam01.docx`.
- **Phase 0.5 (Git Baseline):** Tạo root `.gitignore`, `git init` tại `starter-kit/`, commit gốc `cac1d5d` (`chore: initialize PawCare Clinic hackathon starter`), xác nhận `.env` không được tracking.
- **Phase 1 (Tài liệu AI-Driven):** Tạo `AGENTS.md` và 5 tài liệu trong `docs/` (chờ người dùng phê duyệt trước khi commit / sang Phase 2).

---

## Phase 2: Database schema & Backend foundation

- **Mục tiêu:** Xây dựng tầng nền Backend (domain enum, entity, repository, locking slot, `SystemDateProvider`, strict date/number parser, DTO, global exception handler) mà không sửa `database/init.sql` hay các file starter-kit gốc.
- **File dự kiến tạo:**
  - `pawcare-clinic/backend/src/main/java/com/pawcare/entity/KennelType.java`
  - `pawcare-clinic/backend/src/main/java/com/pawcare/entity/StayStatus.java`
  - `pawcare-clinic/backend/src/main/java/com/pawcare/entity/Stay.java`
  - `pawcare-clinic/backend/src/main/java/com/pawcare/entity/RescheduleLog.java`
  - `pawcare-clinic/backend/src/main/java/com/pawcare/entity/DailyCapacityLock.java`
  - `pawcare-clinic/backend/src/main/java/com/pawcare/repository/StayRepository.java`
  - `pawcare-clinic/backend/src/main/java/com/pawcare/repository/RescheduleLogRepository.java`
  - `pawcare-clinic/backend/src/main/java/com/pawcare/repository/DailyCapacityLockRepository.java`
  - `pawcare-clinic/backend/src/main/java/com/pawcare/service/SystemDateProvider.java`
  - `pawcare-clinic/backend/src/main/java/com/pawcare/service/DateParser.java`
  - `pawcare-clinic/backend/src/main/java/com/pawcare/service/CapacityLockService.java`
  - `pawcare-clinic/backend/src/main/java/com/pawcare/exception/ApiException.java`
  - `pawcare-clinic/backend/src/main/java/com/pawcare/exception/GlobalExceptionHandler.java`
  - `pawcare-clinic/backend/src/main/java/com/pawcare/dto/...` (request/response records)
- **Công việc:**
  1. Map `Stay` khớp bảng `stays` trong `init.sql`, thêm cột `reschedule_count`, `total_fee`, `discount` với `columnDefinition = "INT NOT NULL DEFAULT 0"`, và `final_amount` (`Integer`, nullable để không gãy khi `ALTER TABLE` trên 9 đơn mẫu).
  2. Map `RescheduleLog` vào bảng `reschedule_logs` (FK `stay_id` → `stays.id`).
  3. Map `DailyCapacityLock` (`id`, `check_in_date`, `kennel_type`, unique constraint `(check_in_date, kennel_type)`). Triển khai `CapacityLockService` dùng native `INSERT IGNORE` + `@Lock(LockModeType.PESSIMISTIC_WRITE)` trong cùng outer transaction (không `try/catch` `DataIntegrityViolationException`).
  4. Triển khai bước backfill idempotent (`CompletedStayBackfillRunner`) cập nhật `final_amount = total_price + total_fee - discount` cho đơn `COMPLETED` có `final_amount IS NULL` sau khi Hibernate `ddl-auto=update` hoàn tất schema và trước khi nhận request (kèm câu SQL tương đương nếu vận hành không dùng `ddl-auto`).
  5. Triển khai `GlobalExceptionHandler` trả `{ "error": "..." }` cho `ApiException`, JSON parse lỗi (`400`), sai kiểu param (`400`), lỗi nội bộ (`500`).
  6. Triển khai `SystemDateProvider` đọc `pawcare.today` bằng `DateParser` nghiêm ngặt (khởi động fail-fast nếu `PAWCARE_TODAY` sai định dạng).
- **Điều kiện hoàn thành:** Biên dịch sạch bằng `gradle-8.10.2 compileJava`, unit test PASS, và kiểm chứng schema thực tế (`DEFAULT 0`, unique constraint `daily_capacity_locks`, backfill `#5`) khi có kết nối MySQL 8.
- **Test bắt buộc:** Ngày hợp lệ, `2026-02-31`, `2026-2-5`, chuỗi rỗng, định dạng ISO có giờ.
- **Rủi ro:** Hibernate `ddl-auto=update` cần tạo cột mới không phá 9 đơn mẫu có sẵn (đặc biệt đơn `#5` có `final_amount = NULL`).

---

## Phase 3: Vấn đề 1 — Quản lý đơn lưu trú cốt lõi

- **Mục tiêu:** Hoàn thiện `GET /api/stays`, `POST /api/stays`, `POST /api/stays/{id}/cancel`.
- **File dự kiến tạo/sửa:**
  - `.../service/StayService.java`
  - `.../controller/StayController.java`
  - `.../src/test/java/com/pawcare/service/StayServiceCoreTest.java`
  - `.../src/test/java/com/pawcare/controller/StayControllerTest.java`
- **Công việc:** Danh sách tăng dần theo `id`, lọc `petName` (trim + case-insensitive + escape LIKE wildcard), lọc `status` (validate 400), tạo đơn (validate + `CapacityLockService` + tính `totalPrice` + `201`), hủy đơn (chỉ `BOOKED`, giữ dòng DB, `404`/`409`).
- **Điều kiện hoàn thành:** Unit/MockMvc test PASS + compile sạch; khi có kết nối MySQL sẽ chạy kiểm chứng tích hợp thật (TC-STAY-001..014).
- **Test bắt buộc:** Lấy 9 đơn, `" milo "`, `status=BOOKED`, `status=INVALID`, tạo hợp lệ `SMALL`/`LARGE`, ngày sai, đêm 0/31, đầy 4 `SMALL` `2026-12-26`, tạo `LARGE` `2026-12-26`, hủy hợp lệ, hủy lại, hủy `COMPLETED`, hủy ID không tồn tại.
- **Rủi ro:** Sai kiểu JSON (`nights: 2.5` hoặc `"abc"`) có thể trả lỗi mặc định nếu `GlobalExceptionHandler` chưa xử lý `HttpMessageNotReadableException` và custom deserialization.

---

## Phase 4: Vấn đề 2 — Đổi ngày nhận chuồng & Lịch sử

- **Mục tiêu:** Hoàn thiện `POST /api/stays/{id}/reschedule` và `GET /api/stays/{id}/reschedules`.
- **File dự kiến tạo/sửa:**
  - `.../service/StayService.java` (mở rộng method `rescheduleStay`, `getRescheduleHistory`, tách helper `calculateRescheduleFee`)
  - `.../controller/StayController.java`
  - `.../src/test/java/com/pawcare/service/RescheduleServiceTest.java`
- **Công việc:** Validate đúng thứ tự (format/`< TODAY` → `400`, `404`, status/past/limit → `409`, trùng ngày cũ → `400`, lock & capacity loại trừ `id <> stayId` → `409`), tính phí `BigDecimal` (`0%`/`15%`/`30%`), cập nhật `stays` và lưu `reschedule_logs` trong cùng `@Transactional`.
- **Điều kiện hoàn thành:** Unit/MockMvc test PASS; sẵn sàng kiểm chứng thực tế trên MySQL + restart Backend.
- **Test bắt buộc:** TC-RESCHEDULE-001..014 (gồm `daysInAdvance >= 3`, `1–2`, `0`, `< 0`, lần 3, đầy `SMALL`, `LARGE` độc lập, trùng ngày cũ, ngày sai, `CANCELLED`/`COMPLETED`, lỗi transaction rollback, kiểm chứng `id <> stayId`).
- **Rủi ro:** Nhầm hướng `ChronoUnit.DAYS.between` hoặc không tách `kennelType` như lỗi trong `sample-agent.diff`.

---

## Phase 5: Vấn đề 3 — Hoàn tất đơn (`PAW10`) & Báo cáo ngày

- **Mục tiêu:** Hoàn thiện `POST /api/stays/{id}/complete` và `GET /api/reports/daily`.
- **File dự kiến tạo/sửa:**
  - `.../service/StayService.java` (`completeStay`, helper `calculateDiscount`)
  - `.../service/ReportService.java`
  - `.../controller/StayController.java`
  - `.../controller/ReportController.java`
  - `.../src/test/java/com/pawcare/service/CheckoutAndReportTest.java`
- **Công việc:**
  - `completeStay`: chấp nhận request không có body (`@RequestBody(required = false)`). Nếu body `null` hoặc không có `loyaltyCode` (hoặc `null`/rỗng sau `trim()`) thì hiểu là không áp dụng mã giảm giá (`discount = 0`); nếu body sai cấu trúc JSON hoặc `loyaltyCode` không hợp lệ / đơn `< 2` đêm khi dùng `PAW10` thì trả `400`. Kiểm tra `BOOKED`, tính `finalAmount = totalPrice + totalFee - discount`, cập nhật `COMPLETED` bền vững.
  - `ReportService`: validate `reportDate`, thống kê công suất `BOOKED` tách `SMALL`/`LARGE`, thống kê 5 chỉ số doanh thu đơn `COMPLETED` (đã có `final_amount` đầy đủ nhờ backfill + checkout).
- **Điều kiện hoàn thành:** Unit/MockMvc test PASS; sẵn sàng đối chiếu SQL thật (TC-CHECKOUT-001..009, TC-REPORT-001..007).
- **Test bắt buộc:** Không mã, `PAW10` đơn `#2` sau đổi lịch, `PAW10` chạm trần `100000`, `PAW10` đơn 1 đêm, mã sai, hoàn tất lại / hủy / đổi sau `COMPLETED`, báo cáo `2026-12-26`, `2026-12-29`, `2026-12-15`, thiếu/sai `reportDate`.
- **Rủi ro:** Đảm bảo backfill `final_amount` đã chạy trước khi `ReportService` thống kê đơn `#5` (nếu thiếu backfill sẽ hụt doanh thu).

---

## Phase 6: Phản biện `sample-agent.diff` (Vấn đề 4)

- **Mục tiêu:** Hoàn thiện phân tích độc lập 3 lỗi nghiêm trọng (+ ghi chú thiếu sót đi kèm) trực tiếp từ `sample-agent.diff`, không sửa file diff.
- **File dự kiến sửa:** `submission.md` (mục 5) — có thể soạn trong phase 6 hoặc cập nhật đồng thời phase 9.
- **Công việc:** Trích dẫn dòng code chính xác cho 3 lỗi (`cancelStay` mất kiểm tra `BOOKED`, `rescheduleStay` đếm sức chứa bỏ qua `kennelType`, `rescheduleStay` tính `daysBefore` sai mốc thời gian) + ghi rõ thiếu sót đi kèm (`List.of()` không lưu lịch sử, thiếu validate `newDate < TODAY` / trùng ngày cũ / `daysBefore < 0`, thiếu `@Transactional`, dùng `double`).
- **Điều kiện hoàn thành:** Đủ vị trí/đoạn code, hậu quả thực tế, cách sửa đúng.
- **Rủi ro:** Đảm bảo không nhầm số dòng file diff vs dòng file gốc.

---

## Phase 7: Hoàn thiện React UI

- **Mục tiêu:** Giữ phong cách `styles.css` starter-kit, nối 100% REQ-01..REQ-07 với API thật.
- **File dự kiến tạo/sửa:**
  - `pawcare-clinic/frontend/src/api.js` (wrapper fetch mỏng, xử lý lỗi `{ error }`)
  - `pawcare-clinic/frontend/src/App.jsx`
  - `pawcare-clinic/frontend/src/styles.css` (chỉ bổ sung tối thiểu cho modal/panel lịch sử, badge trạng thái, báo cáo, giữ nguyên tông `#b91c1c` & `#f8fafc`)
- **Công việc:** `npm install` (cần kiểm chứng tương thích Node `v26.15.0` vs Vite `5.4.10`), nối danh sách/lọc/tạo/hủy/đổi lịch/xem lịch sử/hoàn tất (`PAW10`)/báo cáo ngày, thêm loading/empty/error/success banner, format VND dễ đọc, chạy `npm run build`.
- **Điều kiện hoàn thành:** `npm run build` PASS, không lỗi runtime console, giữ dữ liệu sau F5.
- **Rủi ro:** Không được dùng mock/localStorage; đảm bảo lỗi `400`/`404`/`409` hiển thị rõ `error` từ Backend.

---

## Phase 8: Kiểm thử tích hợp thật (Backend + MySQL + Browser)

- **Mục tiêu:** Thực thi toàn bộ kịch bản trên MySQL 8 thật (`pawcare_db`), kiểm tra concurrency, kiểm tra bền vững sau restart Backend và thao tác trực tiếp trên trình duyệt cổng `5173`.
- **Điều kiện tiên quyết:** Người dùng cung cấp/nạp biến môi trường kết nối MySQL (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`) trong phiên chạy và xác nhận trạng thái `pawcare_db`. Không tự ý reset `init.sql` khi chưa được cho phép.
- **Công việc:**
  1. Kiểm tra `pawcare_db` hiện có.
  2. Chạy Backend với `PAWCARE_TODAY=2026-12-20` + `gradle-8.10.2 bootRun`.
  3. Kiểm chứng `GET /api/health` và toàn bộ API Vấn đề 1–3 bằng request thật.
  4. Chạy test đồng thời 2 request cùng chạm slot thứ 4.
  5. Restart Backend và kiểm chứng `reschedule_logs` + `stays` còn nguyên.
  6. Đối chiếu số liệu báo cáo ngày bằng câu SQL trực tiếp.
  7. Kiểm tra trọn luồng trên trình duyệt `http://localhost:5173` (không lỗi console).
  8. Chạy `gradle-8.10.2 test` và `npm run build`.
- **Điều kiện hoàn thành:** Toàn bộ test case trong `TEST_PLAN.md` đạt `PASS` (hoặc ghi rõ `BLOCKED` nếu thiếu quyền/môi trường).
- **Rủi ro:** Kiểm tra xong phải dọn dữ liệu test hoặc khôi phục lại trạng thái sạch nếu được người dùng cho phép.

---

## Phase 9: Hoàn thiện `submission.md`

- **Mục tiêu:** Điền đầy đủ phiếu nộp bài `submission.md` với **bằng chứng thực tế** (không giả mạo).
- **File dự kiến sửa:** `submission.md`.
- **Công việc:** Điền thông tin môi trường, tóm tắt tài liệu AI-Driven, dán bằng chứng Vấn đề 1–3 (input, HTTP status, output, đối chiếu DB), bảng phản biện 3 lỗi `sample-agent.diff`, kết quả `npm run build`, `git log --oneline`, `git diff --stat`, `git status`.
- **Điều kiện hoàn thành:** Mọi kết quả khớp 100% với chạy thực tế.

---

## Phase 10: Rà soát Git cuối cùng

- **Mục tiêu:** Kiểm tra lịch sử commit, an toàn secret và working tree sạch trước bàn giao.
- **Công việc:**
  - Chia các commit logic theo phê duyệt (tối thiểu 3 commit tiến độ ngoài commit gốc `cac1d5d`).
  - Chạy `git diff --check`, `git diff --stat`, `git status --short`, `git log --oneline`, `git ls-files`.
  - Xác nhận không có `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`.
  - Không tự động `git push`.
- **Điều kiện hoàn thành:** Đạt toàn bộ tiêu chí kiểm tra cuối trong `AGENTS.md`.
