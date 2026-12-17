# BUSINESS_RULES.md — Quy tắc nghiệp vụ PawCare Clinic

Tài liệu này định nghĩa nguồn chân lý duy nhất cho các công thức tính toán, ràng buộc sức chứa, mốc thời gian và chuyển trạng thái.

## 1. Mốc thời gian hệ thống (`TODAY`)

- Giá trị mặc định: **`2026-12-20`**.
- Nguồn cấu hình: biến môi trường `PAWCARE_TODAY` → `application.properties` (`pawcare.today=${PAWCARE_TODAY:2026-12-20}`).
- **Nghiêm cấm** sử dụng `LocalDate.now()` trong logic nghiệp vụ.
- Định dạng ngày chuẩn: `YYYY-MM-DD`, kiểm tra bằng regex `^\d{4}-\d{2}-\d{2}$` và `DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)`.
- Mọi phép so sánh ngày và đếm khoảng cách ngày dùng `LocalDate` và `ChronoUnit.DAYS.between(start, end)`.
- `performedAt` trong lịch sử đổi lịch lưu kiểu `DATE` (`LocalDate`) bằng giá trị `TODAY` hiện hành của hệ thống để đảm bảo tính xác định (deterministic) và nhất quán với `PAWCARE_TODAY`.

## 2. Giá lưu trú và tính `totalPrice`

| Loại chuồng (`kennelType`) | Đơn giá / đêm (VND) |
|---|---:|
| `SMALL` | `200000` |
| `LARGE` | `250000` |

- Số đêm hợp lệ (`nights`): số nguyên trong đoạn `[1, 30]`.
- Công thức:
  ```text
  totalPrice = pricePerNight * nights
  ```
- Đơn giá và `totalPrice` luôn tính ở Backend; bỏ qua bất kỳ giá trị giá tiền nào nếu client gửi kèm.
- Kiểu lưu trữ MySQL: `INT NOT NULL` (khớp `database/init.sql`).

## 3. Sức chứa chuồng (`Capacity`)

- Hằng số: `MAX_CAPACITY_PER_TYPE = 4`.
- Sức chứa được tính **độc lập theo từng cặp `(checkInDate, kennelType)`**:
  - `SMALL` tối đa `4` đơn `BOOKED` / `checkInDate`.
  - `LARGE` tối đa `4` đơn `BOOKED` / `checkInDate`.
- **Chỉ đếm đơn `status = BOOKED`.** Đơn `CANCELLED` và `COMPLETED` không chiếm chỗ.
- Phạm vi ngày: đề bài kiểm tra theo **ngày nhận chuồng (`check_in_date`)**, không dàn trải sang các đêm kế tiếp (`check_in_date + 1`, ...).
- Khi **đổi lịch**, phải loại trừ chính đơn đang đổi (`id <> stayId`) khỏi phép đếm sức chứa ở ngày đích.
- Công thức cho báo cáo ngày:
  ```text
  bookedCount    = COUNT(stays WHERE check_in_date = reportDate AND kennel_type = type AND status = 'BOOKED')
  availableCount = MAX_CAPACITY_PER_TYPE - bookedCount   // clamped >= 0 if unexpected external data exists
  ```
- Đảm bảo an toàn đồng thời (race condition):
  - Bảng khóa `daily_capacity_locks`:
    - `id BIGINT AUTO_INCREMENT PRIMARY KEY`
    - `check_in_date DATE NOT NULL`
    - `kennel_type VARCHAR(10) NOT NULL`
    - Unique constraint `(check_in_date, kennel_type)` (`uk_daily_capacity_lock`).
  - Quy trình acquire lock thống nhất cho **mọi** luồng ghi/đổi sức chứa (`createStay`, `rescheduleStay`):
    1. Trong cùng outer `@Transactional`, thực thi native SQL `INSERT IGNORE INTO daily_capacity_locks (check_in_date, kennel_type) VALUES (:date, :type)`.
    2. Sau đó lấy đúng row bằng `SELECT ... FOR UPDATE` (repository method dùng `@Lock(LockModeType.PESSIMISTIC_WRITE)`).
    3. Chỉ thực hiện `COUNT(BOOKED)` sau khi đã acquire lock.
    4. Ghi `Stay` (và `RescheduleLog` nếu đổi lịch) trong cùng transaction.
    5. Tuyệt đối **không** bắt `DataIntegrityViolationException` để tiếp tục dùng outer transaction (vì Hibernate/MySQL có thể đã đánh dấu transaction là `rollback-only`).
  - Quy tắc riêng cho `rescheduleStay`:
    - Chỉ khóa row của ngày đích `(newDate, kennelType)` — không khóa ngày cũ nếu không cần thiết (tránh deadlock khi hai request đổi chéo ngày).
    - Đếm `BOOKED` ở ngày đích, loại trừ chính `Stay` hiện tại (`id <> stayId`).
    - Chỉ cập nhật `Stay` và ghi `reschedule_logs` sau khi kiểm tra sức chứa thành công.

## 4. Vòng đời và chuyển trạng thái (`StayStatus`)

Các trạng thái hợp lệ: `BOOKED`, `CANCELLED`, `COMPLETED`.

```text
(Tạo mới) ──► BOOKED
BOOKED    ──► CANCELLED   (qua cancelStay)
BOOKED    ──► BOOKED      (qua rescheduleStay, tối đa 2 lần, daysInAdvance >= 0)
BOOKED    ──► COMPLETED   (qua completeStay)
CANCELLED ──► (terminal — mọi thao tác cancel / reschedule / complete trả 409)
COMPLETED ──► (terminal — mọi thao tác cancel / reschedule / complete trả 409)
```

| Thao tác | Từ `BOOKED` | Từ `CANCELLED` | Từ `COMPLETED` | Không tồn tại |
|---|---|---|---|---|
| Hủy đơn | `200` → `CANCELLED` (giữ dòng DB) | `409` | `409` | `404` |
| Đổi lịch | `200` (nếu hợp lệ) | `409` | `409` | `404` |
| Hoàn tất | `200` → `COMPLETED` | `409` | `409` | `404` |

## 5. Đổi ngày nhận chuồng và phí đổi lịch

- Giới hạn số lần đổi: tối đa **`2` lần** / đơn (`rescheduleCount < 2`). Lần thứ 3 trả `409`.
- Ngày mới (`newDate`):
  - Phải đúng `YYYY-MM-DD` và là ngày lịch hợp lệ (`400`).
  - Phải `>= TODAY` (`400`).
  - Phải khác `oldCheckInDate` (`400`).
- Công thức số ngày báo trước (**tính từ `TODAY` đến `oldCheckInDate`**, KHÔNG phải từ `oldCheckInDate` đến `newDate`):
  ```text
  daysInAdvance = ChronoUnit.DAYS.between(TODAY, oldCheckInDate)
  ```
- Bảng phí (tính bằng `BigDecimal`, `RoundingMode.HALF_UP`, scale `0`, chuyển về `int` qua `intValueExact()`):

| Điều kiện `daysInAdvance` | Tỷ lệ phí | Công thức | Kết quả |
|---|---:|---|---|
| `>= 3` | `0%` | `0` | Miễn phí |
| `1` hoặc `2` | `15%` | `round(totalPrice * 0.15)` | Cộng vào `totalFee` |
| `0` | `30%` | `round(totalPrice * 0.30)` | Cộng vào `totalFee` |
| `< 0` | — | — | Từ chối `409` (quá ngày nhận chuồng cũ) |

- Cộng dồn:
  ```text
  rescheduleCount = rescheduleCount + 1
  totalFee        = totalFee + fee
  ```
- Trong cùng `@Transactional`: cập nhật `stays` và chèn 1 bản ghi vào `reschedule_logs` (`stay_id`, `old_check_in_date`, `new_check_in_date`, `days_in_advance`, `fee`, `performed_at`).

## 6. Hoàn tất đơn, mã ưu đãi `PAW10` và thanh toán

- Chỉ áp dụng cho đơn `BOOKED`.
- Mã ưu đãi (`loyaltyCode`):
  - Không truyền, `null`, hoặc chuỗi rỗng sau `trim()` → `discount = 0`.
  - Sau `trim()` bằng chính xác `"PAW10"`:
    - Nếu `nights < 2` → từ chối `400`.
    - Nếu `nights >= 2`:
      ```text
      rawDiscount = BigDecimal(totalPrice) * 0.10  // RoundingMode.HALF_UP, scale 0
      discount    = min(rawDiscount, 100000)
      ```
  - Mọi giá trị khác (ví dụ `"VIP50"`, `"paw10"`, `"PAW20"`) → từ chối `400`.
- Tổng thanh toán:
  ```text
  finalAmount = totalPrice + totalFee - discount
  ```
- Lưu bền vững vào `stays`: `status = 'COMPLETED'`, `discount`, `final_amount`.
- Ghi chú tương thích dữ liệu mẫu `#5` (`Max`, `COMPLETED`, `total_price = 500000` được chèn bởi `init.sql` trước khi có cột `final_amount`):
  - Cột `final_amount` trên bảng `stays` cho phép `NULL` khi Hibernate `ddl-auto=update` tạo cột mới mà không sửa `database/init.sql`.
  - Không chỉ dựa vào `COALESCE()` để che giá trị `NULL`: ứng dụng chạy một bước backfill idempotent sau khi Hibernate tạo/cập nhật schema và trước khi phục vụ request:
    ```sql
    UPDATE stays
    SET final_amount = total_price + total_fee - discount
    WHERE status = 'COMPLETED' AND final_amount IS NULL;
    ```
  - Với đơn `#5` (`total_price = 500000`, `total_fee = 0`, `discount = 0`), backfill gán bền vững `final_amount = 500000`. Chạy lại nhiều lần không ảnh hưởng các đơn đã có `final_amount`.

## 7. Báo cáo công suất và doanh thu theo ngày

- Đầu vào: `reportDate` (`YYYY-MM-DD`, hợp lệ; thiếu hoặc sai trả `400`).
- Công suất: tính theo `check_in_date = reportDate` và `status = 'BOOKED'`, tách riêng `SMALL` và `LARGE`, mỗi loại `capacity = 4`.
- Doanh thu: **chỉ tính các đơn `status = 'COMPLETED'` có `check_in_date = reportDate`** (không phân biệt loại chuồng, không dùng ngày tạo/ngày hoàn tất):
  ```text
  completedCount       = COUNT(*)
  totalOriginalRevenue = SUM(total_price)
  totalRescheduleFee   = SUM(total_fee)
  totalDiscount        = SUM(discount)
  totalRevenue         = SUM(final_amount)
  ```
- Khi không có đơn `COMPLETED` trong ngày, tất cả 5 chỉ số doanh thu trả `0` (không trả `null`).

## 8. Quy tắc chuỗi và tìm kiếm

- `petName` khi tạo đơn: `trim()`, không rỗng, độ dài `<= 100`.
- `ownerName` khi tạo đơn: `trim()`, không rỗng, độ dài `<= 100`.
- `petName` khi lọc: `trim()`, nếu khác rỗng thì khớp substring không phân biệt hoa/thường (`LOWER(pet_name) LIKE LOWER('%...%')`). Lưu ý thoát ký tự đại diện LIKE (`\`, `%`, `_`) nếu người dùng nhập vào để giữ ngữ nghĩa tìm gần đúng chính xác.
- `status` khi lọc: `trim()`, nếu khác rỗng thì phải thuộc `{BOOKED, CANCELLED, COMPLETED}`.

## 9. Ví dụ số học kiểm chứng trên dữ liệu mẫu (`TODAY = 2026-12-20`)

| Đơn | `kennelType` | `checkInDate` | `nights` | `totalPrice` | `daysInAdvance` | Phí đổi nếu đổi | `PAW10` discount | `finalAmount` (không đổi / có đổi 1 lần) |
|---|---|---|---|---:|---:|---:|---:|---:|
| `#1` Milo | `SMALL` | `2026-12-25` | 2 | `400000` | `5` | `0` (0%) | `40000` | `360000` / `360000` |
| `#2` Bong | `SMALL` | `2026-12-22` | 3 | `600000` | `2` | `90000` (15%) | `60000` | `540000` / `630000` |
| `#3` Lucky | `LARGE` | `2026-12-20` | 2 | `500000` | `0` | `150000` (30%) | `50000` | `450000` / `600000` |
| `#5` Max | `LARGE` | `2026-12-15` | 2 | `500000` | `-5` | `409` (COMPLETED) | `0` (đã chốt) | `500000` |
| `#6` Su | `SMALL` | `2026-12-26` | 1 | `200000` | `6` | `0` (0%) | `400` (`nights < 2`) | `200000` (không mã) |
| Mẫu trần `PAW10` | `LARGE` | bất kỳ `>= TODAY` | 5 | `1250000` | — | — | `100000` (trần, thay vì `125000`) | `1150000` |
