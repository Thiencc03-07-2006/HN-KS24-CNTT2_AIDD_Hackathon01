# REQUIREMENTS.md — Đặc tả yêu cầu chức năng PawCare Clinic

Mọi yêu cầu dưới đây được phân rã trực tiếp từ đề bài **Hackathon 01 – Đề số 01 (`pawcare-clinic`)**. Quy tắc chi tiết xem `BUSINESS_RULES.md`; trường hợp biên xem `EDGE_CASES.md`.

## Quy ước chung cho tất cả API

- **Base URL Backend:** `http://localhost:8080` (Frontend chạy cổng `5173`, proxy `/api` → `http://localhost:8080`).
- **CORS có sẵn (`CorsConfig.java`):** Cho phép `GET`, `POST`, `PUT`, `DELETE`, `OPTIONS`. Do đó toàn bộ endpoint hành động dùng `POST` để giữ nguyên cấu hình starter-kit.
- **Định dạng lỗi thống nhất (HTTP `400`, `404`, `409`, `500`):**
  ```json
  { "error": "Meaningful error message" }
  ```
- **Mốc ngày hệ thống:** Đọc từ `PAWCARE_TODAY` (`pawcare.today`), mặc định `2026-12-20`.

---

## REQ-00: Kiểm tra sức khỏe hệ thống (có sẵn từ starter-kit)

- **Mô tả:** Xác nhận Backend đang chạy và giá trị `TODAY` đang cấu hình.
- **Endpoint:** `GET /api/health`
- **Input:** Không có.
- **Output:** `200 OK` `{ "ok": true, "today": "2026-12-20" }`.
- **Validation:** Không có.
- **HTTP Status:** `200`.
- **Database impact:** Không có.
- **Frontend impact:** Hiển thị `Ngày hệ thống (TODAY)` khi tải trang; báo banner lỗi nếu mất kết nối cổng `8080`.
- **Acceptance criteria:** Trả về JSON khớp `PAWCARE_TODAY` khi khởi chạy Backend.

---

## REQ-01: Danh sách và lọc đơn lưu trú (Vấn đề 1)

- **Mô tả:** Trả danh sách đơn lưu trú từ MySQL, sắp xếp tăng dần theo `id`, hỗ trợ lọc gần đúng tên thú cưng và lọc trạng thái.
- **Endpoint:** `GET /api/stays?petName={q}&status={status}`
- **Input:**
  - `petName` (tùy chọn): chuỗi tìm kiếm.
  - `status` (tùy chọn): `BOOKED`, `CANCELLED`, hoặc `COMPLETED`.
- **Output:** Mảng JSON các đối tượng `StayResponse`:
  `id`, `petName`, `ownerName`, `kennelType`, `checkInDate`, `nights`, `totalPrice`, `rescheduleCount`, `totalFee`, `discount`, `finalAmount`, `status`.
- **Validation:**
  - `petName`: cắt khoảng trắng đầu/cuối (`trim()`); rỗng sau `trim()` coi như không lọc. Tìm kiếm gần đúng (substring), không phân biệt chữ hoa/thường.
  - `status`: nếu truyền và sau `trim()` khác rỗng thì phải khớp chính xác một trong `BOOKED`, `CANCELLED`, `COMPLETED` (không chấp nhận chữ thường hoặc giá trị khác); vi phạm trả `400`.
- **HTTP Status:** `200` (hợp lệ, kể cả danh sách rỗng `[]`), `400` (`status` không hợp lệ).
- **Database impact:** Chỉ đọc bảng `stays` (`ORDER BY id ASC`).
- **Frontend impact:** Tải danh sách khi mở trang; ô tìm kiếm tên thú cưng, dropdown trạng thái, nút `Lọc` và loading/empty/error state.
- **Acceptance criteria:**
  - Không filter trả đủ 9 đơn mẫu tăng dần theo `id`.
  - `petName=" milo "` tìm thấy đơn `#1` (`Milo`).
  - `status=BOOKED` chỉ trả các đơn `BOOKED`.
  - `status=INVALID` trả `400` với `{ "error": "..." }`.

---

## REQ-02: Tạo đơn lưu trú mới (Vấn đề 1)

- **Mô tả:** Tạo đơn mới ở trạng thái `BOOKED`, tính `totalPrice` phía Backend và kiểm tra sức chứa tối đa 4 đơn `BOOKED`/ngày/loại chuồng.
- **Endpoint:** `POST /api/stays`
- **Input (JSON):**
  - `petName` (string, bắt buộc)
  - `ownerName` (string, bắt buộc)
  - `kennelType` (`SMALL` | `LARGE`, bắt buộc)
  - `checkInDate` (string `YYYY-MM-DD`, bắt buộc)
  - `nights` (integer `1..30`, bắt buộc)
- **Output:** `StayResponse` của đơn vừa tạo (`status = "BOOKED"`, `rescheduleCount = 0`, `totalFee = 0`, `discount = 0`, `finalAmount = null`).
- **Validation:**
  - `petName`, `ownerName`: sau `trim()` không rỗng, độ dài `<= 100` ký tự.
  - `kennelType`: khớp chính xác `SMALL` hoặc `LARGE`.
  - `checkInDate`: đúng regex `^\d{4}-\d{2}-\d{2}$`, ngày lịch hợp lệ (`2026-02-31` bị từ chối), và `>= TODAY`.
  - `nights`: số nguyên trong đoạn `[1, 30]` (từ chối `null`, số thập phân, chuỗi không phải số nguyên, `< 1`, `> 30`).
  - JSON sai định dạng / sai kiểu dữ liệu trả `400`.
  - Sức chứa: khóa slot `(checkInDate, kennelType)`; nếu đã có `>= 4` đơn `BOOKED` cùng `(checkInDate, kennelType)` trả `409`.
- **HTTP Status:** `201` (tạo thành công), `400` (dữ liệu sai), `409` (đầy 4 chỗ cùng loại chuồng).
- **Database impact:** Chèn 1 dòng vào `stays` (và đảm bảo dòng khóa tồn tại trong `daily_capacity_locks`).
- **Frontend impact:** Form tạo đơn gửi `POST /api/stays`; validate cơ bản; hiển thị banner thành công/lỗi; tải lại danh sách sau khi tạo.
- **Acceptance criteria:**
  - `SMALL` 2 đêm → `totalPrice = 400000`; `LARGE` 3 đêm → `totalPrice = 750000`.
  - Tạo `SMALL` ngày `2026-12-26` (đã có `#6`–`#9`) trả `409`, không thêm dòng trong DB.
  - Tạo `LARGE` ngày `2026-12-26` trả `201`.
  - Ngày `2026-02-31`, ngày `< TODAY`, `nights = 0` hoặc `31`, tên rỗng trả `400`.

---

## REQ-03: Hủy đơn lưu trú (Vấn đề 1)

- **Mô tả:** Chuyển đơn đang `BOOKED` sang `CANCELLED`, giữ nguyên dòng dữ liệu trong MySQL.
- **Endpoint:** `POST /api/stays/{id}/cancel`
- **Input:** Path variable `id` (số nguyên dương `Long`).
- **Output:** `StayResponse` với `status = "CANCELLED"`.
- **Validation:**
  - `id` không hợp lệ (không phải số) → `400`.
  - Không tìm thấy đơn → `404`.
  - Trạng thái hiện tại `CANCELLED` hoặc `COMPLETED` → `409`.
- **HTTP Status:** `200`, `400`, `404`, `409`.
- **Database impact:** `UPDATE stays SET status = 'CANCELLED' WHERE id = ?`. Tuyệt đối không `DELETE`.
- **Frontend impact:** Nút `Hủy` cho đơn `BOOKED` (có thể hiển thị disabled hoặc vẫn cho gọi kiểm chứng tùy thiết kế — ưu tiên disable sau khi đổi trạng thái nhưng vẫn xử lý lỗi `409` nếu nhận được); tải lại danh sách sau khi hủy.
- **Acceptance criteria:**
  - Hủy đơn `BOOKED` trả `200`, dòng vẫn tồn tại trong `stays` với `status = 'CANCELLED'`.
  - Hủy lại đơn `CANCELLED` hoặc đơn `COMPLETED` trả `409`.
  - Hủy đơn ID không tồn tại trả `404`.

---

## REQ-04: Đổi ngày nhận chuồng và tính phí (Vấn đề 2)

- **Mô tả:** Cho phép đổi ngày nhận chuồng đơn `BOOKED` tối đa 2 lần, tính phí dựa trên số ngày báo trước từ `TODAY` đến `oldCheckInDate`, kiểm tra sức chứa ngày đích theo cùng loại chuồng (loại trừ chính đơn đang đổi), cập nhật `stays` và lưu `reschedule_logs` trong cùng transaction.
- **Endpoint:** `POST /api/stays/{id}/reschedule`
- **Input:**
  - Path variable `id`.
  - Body JSON: `{ "newDate": "YYYY-MM-DD" }`.
- **Output (`200 OK`):** `stay` (`StayResponse`), `fee` (`int`), và `history` (mảng `RescheduleLogResponse` của đơn đó, **sắp xếp tăng dần theo `id` (`ORDER BY id ASC`)**, thống nhất với `REQ-05`):
  ```json
  {
    "stay": { ...StayResponse... },
    "fee": 90000,
    "history": [
      {
        "id": 1,
        "stayId": 2,
        "oldCheckInDate": "2026-12-22",
        "newCheckInDate": "2026-12-29",
        "daysInAdvance": 2,
        "fee": 90000,
        "performedAt": "2026-12-20"
      }
    ]
  }
  ```
- **Validation (thứ tự kiểm tra xác định):**
  1. `id` sai kiểu → `400`.
  2. `newDate` thiếu, rỗng, sai định dạng `YYYY-MM-DD`, ngày lịch không tồn tại hoặc `< TODAY` → `400`.
  3. Không tìm thấy đơn → `404`.
  4. `status != BOOKED` (`CANCELLED` hoặc `COMPLETED`) → `409`.
  5. `daysInAdvance = ChronoUnit.DAYS.between(TODAY, oldCheckInDate) < 0` (đã quá ngày nhận chuồng cũ) → `409`.
  6. `rescheduleCount >= 2` (lần đổi thứ 3) → `409`.
  7. `newDate.equals(oldCheckInDate)` (trùng ngày cũ) → `400`.
  8. Khóa slot `(newDate, kennelType)` và đếm đơn `BOOKED` cùng `(newDate, kennelType)` và `id <> stay.id`; nếu `>= 4` → `409`.
- **HTTP Status:** `200`, `400`, `404`, `409`.
- **Database impact (atomic `@Transactional`):**
  - `UPDATE stays SET check_in_date = ?, reschedule_count = ?, total_fee = ? WHERE id = ?`.
  - `INSERT INTO reschedule_logs (stay_id, old_check_in_date, new_check_in_date, days_in_advance, fee, performed_at) VALUES (...)`.
  - Nếu bất kỳ bước nào lỗi, toàn bộ transaction rollback.
- **Frontend impact:** Thao tác `Đổi lịch` trên từng đơn `BOOKED`, hiển thị ngày mới, thông báo `fee` của lần vừa đổi, cập nhật `rescheduleCount` và `totalFee`, mở xem lịch sử ngay trên UI.
- **Acceptance criteria:**
  - `daysInAdvance >= 3` → `fee = 0`.
  - `daysInAdvance` = `1` hoặc `2` → `fee = round(totalPrice * 0.15)`.
  - `daysInAdvance == 0` → `fee = round(totalPrice * 0.30)`.
  - `daysInAdvance < 0` → `409`.
  - Lần đổi thứ 3 → `409`.
  - Đổi `SMALL` sang ngày đầy 4 `SMALL` → `409`; đổi `LARGE` sang `2026-12-26` (4 `SMALL`, 0 `LARGE`) → `200`.
  - `history` vẫn còn nguyên sau khi F5 và sau khi restart Backend.

---

## REQ-05: Xem lịch sử đổi lịch của một đơn (Vấn đề 2)

- **Mô tả:** Lấy toàn bộ lịch sử đổi lịch đã lưu trong MySQL của một đơn lưu trú, sắp xếp tăng dần theo `id`.
- **Endpoint:** `GET /api/stays/{id}/reschedules`
- **Input:** Path variable `id`.
- **Output (`200 OK`):** `stay` (`StayResponse`), `fee` (`int`), và `history` (mảng `RescheduleLogResponse` của đơn đó, **sắp xếp tăng dần theo `id` (`ORDER BY id ASC`)**, thống nhất với `REQ-05`): Mảng JSON `RescheduleLogResponse` (`id`, `stayId`, `oldCheckInDate`, `newCheckInDate`, `daysInAdvance`, `fee`, `performedAt`).
- **Validation:** `id` sai kiểu → `400`; đơn không tồn tại → `404`.
- **HTTP Status:** `200`, `400`, `404`.
- **Database impact:** Chỉ đọc `stays` (kiểm tra tồn tại) và `reschedule_logs` (`WHERE stay_id = ? ORDER BY id ASC`).
- **Frontend impact:** Nút `Lịch sử` hiển thị bảng/khung chi tiết từng lần đổi (`oldCheckInDate`, `newCheckInDate`, `daysInAdvance`, `fee`, `performedAt`), có trạng thái rỗng nếu chưa đổi lần nào.
- **Acceptance criteria:** Trả `[]` cho đơn tồn tại nhưng chưa đổi lịch; trả đầy đủ bản ghi sau đổi lịch, kể cả sau khi restart Backend.

---

## REQ-06: Hoàn tất đơn và áp dụng mã ưu đãi `PAW10` (Vấn đề 3)

- **Mô tả:** Chốt thanh toán cho đơn `BOOKED`, tính giảm giá tùy chọn `PAW10`, tính `finalAmount`, chuyển sang `COMPLETED` và lưu bền vững.
- **Endpoint:** `POST /api/stays/{id}/complete`
- **Input:**
  - Path variable `id`.
  - Body JSON tùy chọn: `{ "loyaltyCode": "PAW10" }` (có thể không gửi body hoặc gửi `loyaltyCode: null` / `""`).
- **Output (`200 OK`):** `stay` (`StayResponse`), `fee` (`int`), và `history` (mảng `RescheduleLogResponse` của đơn đó, **sắp xếp tăng dần theo `id` (`ORDER BY id ASC`)**, thống nhất với `REQ-05`): `StayResponse` với `status = "COMPLETED"`, `discount`, `finalAmount`.
- **Validation:**
  1. `id` sai kiểu → `400`.
  2. Không tìm thấy đơn → `404`.
  3. `status != BOOKED` (`CANCELLED` hoặc `COMPLETED`) → `409`.
  4. `loyaltyCode`: sau `trim()` nếu rỗng hoặc `null` thì `discount = 0`; nếu khác rỗng thì bắt buộc khớp chính xác `"PAW10"` và `nights >= 2`; ngược lại trả `400`.
- **HTTP Status:** `200`, `400`, `404`, `409`.
- **Database impact:** `UPDATE stays SET status = 'COMPLETED', discount = ?, final_amount = ? WHERE id = ?`.
- **Frontend impact:** Thao tác `Hoàn tất` kèm ô nhập mã ưu đãi tùy chọn `loyaltyCode`; hiển thị chi tiết `discount` và `finalAmount`; tải lại bảng.
- **Acceptance criteria:**
  - Không mã: `discount = 0`, `finalAmount = totalPrice + totalFee`.
  - `PAW10` trên đơn `#2` (`nights = 3`, `totalPrice = 600000`, `totalFee = 90000`): `discount = 60000`, `finalAmount = 630000`.
  - `PAW10` trên đơn có `totalPrice = 1250000` (`LARGE`, 5 đêm): `discount = 100000` (trần), `finalAmount = 1150000 + totalFee`.
  - `PAW10` trên đơn 1 đêm → `400`.
  - Mã sai (ví dụ `"WRONG"`, `"paw10"`) → `400`.
  - Hoàn tất lại đơn `COMPLETED`, hoặc hoàn tất đơn `CANCELLED`, hoặc hủy/đổi đơn `COMPLETED` → `409`.

---

## REQ-07: Báo cáo công suất và doanh thu theo ngày (Vấn đề 3)

- **Mô tả:** Thống kê công suất chuồng `BOOKED` (tách riêng `SMALL`, `LARGE`) và doanh thu của các đơn `COMPLETED` có `checkInDate == reportDate`.
- **Endpoint:** `GET /api/reports/daily?reportDate={YYYY-MM-DD}`
- **Input:** Query param `reportDate` (bắt buộc).
- **Output (`200 OK`):** `stay` (`StayResponse`), `fee` (`int`), và `history` (mảng `RescheduleLogResponse` của đơn đó, **sắp xếp tăng dần theo `id` (`ORDER BY id ASC`)**, thống nhất với `REQ-05`):
  ```json
  {
    "reportDate": "2026-12-26",
    "capacity": {
      "SMALL": { "capacity": 4, "bookedCount": 4, "availableCount": 0 },
      "LARGE": { "capacity": 4, "bookedCount": 0, "availableCount": 4 }
    },
    "revenue": {
      "completedCount": 0,
      "totalOriginalRevenue": 0,
      "totalRescheduleFee": 0,
      "totalDiscount": 0,
      "totalRevenue": 0
    }
  }
  ```
- **Validation:** `reportDate` thiếu, rỗng, sai regex `^\d{4}-\d{2}-\d{2}$`, hoặc ngày lịch không tồn tại → `400`.
- **HTTP Status:** `200`, `400`.
- **Database impact:** Chỉ đọc bảng `stays`.
  - Công suất: `WHERE check_in_date = :reportDate AND status = 'BOOKED'`, nhóm theo `kennel_type`.
  - Doanh thu: `WHERE check_in_date = :reportDate AND status = 'COMPLETED'`, tính `COUNT(*)`, `SUM(total_price)`, `SUM(total_fee)`, `SUM(discount)`, `SUM(final_amount)`.
- **Frontend impact:** Chọn ngày báo cáo (`date`), nhấn `Xem báo cáo`, hiển thị đầy đủ công suất `SMALL` & `LARGE` (đã dùng / còn trống / tối đa 4) và 5 chỉ số doanh thu (`completedCount`, `totalOriginalRevenue`, `totalRescheduleFee`, `totalDiscount`, `totalRevenue`).
- **Acceptance criteria:** Khớp chính xác đối chiếu SQL trên `2026-12-26`, `2026-12-29`, `2026-12-15`, ngày trống không có đơn; thiếu hoặc sai định dạng trả `400`.

---

## REQ-08: Phản biện mã `sample-agent.diff` (Vấn đề 4)

- **Mô tả:** Giữ nguyên `sample-agent.diff`, phân tích độc lập 3 lỗi nghiêm trọng (vị trí file/dòng/đoạn code, nguyên nhân vi phạm quy tắc nghiệp vụ, hậu quả thực tế, cách sửa đúng) và ghi vào mục 5 của `submission.md`.
- **Input:** `sample-agent.diff`.
- **Output:** Bảng phản biện chi tiết 3 lỗi (và lưu ý các thiếu sót đi kèm) trong `submission.md`.
- **Validation:** Mọi dẫn chứng phải trích trực tiếp từ `sample-agent.diff`; KHÔNG áp dụng diff vào source code.
- **Database / Frontend impact:** Không có.
- **Acceptance criteria:** Đủ 3 lỗi chính xác, có dòng code, hậu quả thực tế và cách sửa cụ thể.

---

## REQ-09: Giao diện React hoàn chỉnh & Build sạch

- **Mô tả:** Giữ phong cách giao diện starter-kit (`styles.css`), nối 100% REQ-01..REQ-07 với Backend thật.
- **Acceptance criteria:**
  - Có loading state, empty state, error state, thông báo thành công/lỗi rõ ràng.
  - Không crash khi API trả lỗi `400`/`404`/`409`.
  - Sau khi F5 vẫn giữ đúng dữ liệu từ MySQL.
  - `npm run build` tại `pawcare-clinic/frontend/` thành công không lỗi.
  - Không có lỗi runtime trong console trình duyệt.

---

## REQ-10: Quy trình AI-Driven, Bằng chứng thật & Kỷ luật Git

- **Tài liệu bắt buộc:** `AGENTS.md`, `docs/REQUIREMENTS.md`, `docs/BUSINESS_RULES.md`, `docs/EDGE_CASES.md`, `docs/IMPLEMENTATION_PLAN.md`, `docs/TEST_PLAN.md`.
- **Bằng chứng thật (`submission.md`):** Chứa đầu vào, HTTP status, đầu ra và đối chiếu DB thực tế của Vấn đề 1–3, phản biện Vấn đề 4, kết quả `npm run build`, `git log --oneline`, `git diff --stat`, `git status`.
- **Git:** Có commit gốc + tối thiểu 3 commit tiến độ rõ ràng, working tree sạch, không commit `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`.

---

## Phạm vi KHÔNG làm (Out of Scope)

- Không xây dựng đăng nhập, phân quyền, JWT/OAuth (ứng dụng nội bộ theo phạm vi đề).
- Không tạo API xóa cứng đơn lưu trú (`DELETE /api/stays/{id}`).
- Không tính chiếm chỗ dàn trải sang các đêm kế tiếp (đề bài quy định sức chứa theo `check_in_date`).
- Không hỗ trợ mã ưu đãi nào khác ngoài `PAW10`.
- Không thêm microservices, Redis, Kafka, Docker, Kubernetes, Lombok, Swagger, Axios, Tailwind.
- Không dùng `localStorage` để lưu dữ liệu nghiệp vụ hoặc mock API thay Backend.
- Không sửa `database/init.sql`, `sample-agent.diff`, hoặc tạo Gradle Wrapper.
