# EDGE_CASES.md — Danh mục trường hợp biên PawCare Clinic

Mỗi trường hợp biên dưới đây phải có cách xử lý nhất quán ở Backend và được phủ trong `TEST_PLAN.md`.

## 1. Dữ liệu đầu vào & tìm kiếm

| Mã | Trường hợp biên | Hành vi mong đợi | HTTP |
|---|---|---|---:|
| EC-01 | `petName` hoặc `ownerName` rỗng, `null`, hoặc chỉ chứa khoảng trắng `"   "` khi tạo đơn | Từ chối với `{ "error": "..." }`, không ghi DB | `400` |
| EC-02 | `petName` hoặc `ownerName` có khoảng trắng đầu/cuối (`"  Milo  "`) khi tạo đơn | Lưu giá trị đã `trim()` (`"Milo"`) | `201` |
| EC-03 | `petName` hoặc `ownerName` dài > 100 ký tự | Từ chối trước khi chạm giới hạn `VARCHAR(100)` của MySQL | `400` |
| EC-04 | Tìm `petName=" milo "` khi dữ liệu là `"Milo"` | `trim()` + không phân biệt hoa/thường → trả về đơn `#1` | `200` |
| EC-05 | Tìm `petName="   "` (toàn khoảng trắng) | Coi như không lọc tên, trả toàn bộ (hoặc theo `status` nếu có) | `200` |
| EC-06 | Tìm `petName` chứa ký tự wildcard SQL `%` hoặc `_` | Escape để tìm ký tự nghĩa đen, không trả toàn bộ bảng ngoài ý muốn | `200` |
| EC-07 | Lọc `status="INVALID"` hoặc `status="booked"` (sai chữ hoa) | Từ chối với `{ "error": "..." }` | `400` |
| EC-08 | `kennelType` khác `SMALL`/`LARGE` (ví dụ `"MEDIUM"`, `"small"`, `null`) | Từ chối với `{ "error": "..." }` | `400` |
| EC-09 | `nights` bằng `0`, `-1`, `31`, `null`, số thập phân `2.5`, chuỗi `"abc"` | Từ chối với `{ "error": "..." }` | `400` |
| EC-10 | `checkInDate` / `newDate` / `reportDate` sai định dạng (`"25-12-2026"`, `"2026-12-5"`, `"2026-12-25T00:00"`, rỗng) | Từ chối với `{ "error": "..." }` | `400` |
| EC-11 | Ngày lịch không tồn tại (`"2026-02-31"`, `"2026-02-29"` không phải năm nhuận, `"2026-04-31"`) | Từ chối nhờ `ResolverStyle.STRICT` với `{ "error": "..." }` | `400` |
| EC-12 | `checkInDate` hoặc `newDate` nhỏ hơn `TODAY` (ví dụ `"2026-12-19"` khi `TODAY="2026-12-20"`) | Từ chối với `{ "error": "..." }` | `400` |
| EC-13 | Body JSON sai cú pháp hoặc không phải object hợp lệ | Bắt `HttpMessageNotReadableException` và trả `{ "error": "..." }` | `400` |
| EC-14 | `id` đơn trên URL không tồn tại (ví dụ `9999`) | Từ chối với `{ "error": "..." }` | `404` |
| EC-15 | `id` đơn trên URL sai kiểu (ví dụ `/api/stays/abc/cancel`) | Bắt `MethodArgumentTypeMismatchException` và trả `{ "error": "..." }` | `400` |

## 2. Sức chứa & Đồng thời (Concurrency)

| Mã | Trường hợp biên | Hành vi mong đợi | HTTP |
|---|---|---|---:|
| EC-16 | `SMALL` đầy 4/4 ngày `2026-12-26` (`#6`–`#9`), tạo thêm `SMALL` ngày `2026-12-26` | Từ chối, DB vẫn chỉ có 4 đơn `SMALL` ngày đó | `409` |
| EC-17 | `SMALL` đầy 4/4 ngày `2026-12-26`, nhưng tạo hoặc đổi đơn `LARGE` sang `2026-12-26` | Thành công vì `SMALL` và `LARGE` độc lập (`LARGE` đang 0/4) | `201` / `200` |
| EC-18 | Có 1 đơn `CANCELLED` và 3 đơn `BOOKED` cùng ngày/loại | Đơn `CANCELLED` không chiếm chỗ → vẫn còn 1 chỗ trống | `201` / `200` |
| EC-19 | Có 1 đơn `COMPLETED` và 3 đơn `BOOKED` cùng ngày/loại | Đơn `COMPLETED` không chiếm chỗ → vẫn còn 1 chỗ trống | `201` / `200` |
| EC-20 | Đổi lịch đến ngày đã đầy 4 `BOOKED` cùng loại chuồng (khác đơn hiện tại) | Từ chối, không đổi ngày, không tăng `rescheduleCount`, không ghi history | `409` |
| EC-21 | Đếm sức chứa khi đổi lịch phải loại trừ chính đơn đang đổi (`id <> stayId`) | Truy vấn repository bắt buộc lọc `id <> stayId` (kiểm chứng cả ở unit/repository test) | — |
| EC-22 | Hai request đồng thời đặt chỗ/đổi lịch vào cùng `(date, kennelType)` đang có 3/4 đơn | Nhờ `daily_capacity_locks` (`PESSIMISTIC_WRITE`) trong `@Transactional`, chỉ 1 request thành công (`201`/`200`), request còn lại nhận `409` | `201`/`409` |

## 3. Đổi lịch (`rescheduleStay`)

| Mã | Trường hợp biên | Hành vi mong đợi | HTTP |
|---|---|---|---:|
| EC-23 | Đổi lịch ngày cũ trùng `TODAY` (`daysInAdvance == 0`, ví dụ đơn `#3` ngày `2026-12-20`) | Thu phí `30%` `totalPrice` (`150000`) | `200` |
| EC-24 | Đổi lịch báo trước `1` hoặc `2` ngày (ví dụ đơn `#2` ngày `2026-12-22`, `daysInAdvance == 2`) | Thu phí `15%` `totalPrice` (`90000`) | `200` |
| EC-25 | Đổi lịch báo trước `>= 3` ngày (ví dụ đơn `#1` ngày `2026-12-25`, `daysInAdvance == 5`) | Miễn phí `0 VND` | `200` |
| EC-26 | Đổi lịch đơn có ngày cũ **đã qua** (`oldCheckInDate < TODAY`, `daysInAdvance < 0`) | Từ chối, không cập nhật ngày hay ghi history (kiểm chứng qua test với `today = 2026-12-21` cho đơn `#3` `2026-12-20`) | `409` |
| EC-27 | Đổi lịch sang ngày mới **trùng ngày cũ** (`newDate == oldCheckInDate`) | Từ chối | `400` |
| EC-28 | Đổi lịch **lần thứ 3** (`rescheduleCount == 2`) | Từ chối, giữ nguyên 2 bản ghi lịch sử | `409` |
| EC-29 | Đổi lịch đơn `CANCELLED` hoặc `COMPLETED` | Từ chối | `409` |
| EC-30 | Lỗi giữa chừng khi ghi `reschedule_logs` | `@Transactional` rollback cả bản cập nhật trên `stays` (không mất đồng bộ) | `500` |
| EC-31 | Đổi lịch từ ngày xa sang ngày gần hơn `TODAY` (ví dụ `2026-12-25` → `2026-12-21` khi `TODAY=2026-12-20`) | Lần 1 tính theo `oldDate = 2026-12-25` (`daysInAdvance = 5` → `0`); lần 2 tính theo `oldDate = 2026-12-21` (`daysInAdvance = 1` → `15%`), `totalFee` cộng dồn cả 2 lần | `200` |
| EC-32 | Khởi động lại Backend sau khi đổi lịch | Bản ghi `reschedule_logs`, `rescheduleCount`, `totalFee` vẫn nguyên vẹn từ MySQL | `200` |

## 4. Hủy đơn & Hoàn tất đơn

| Mã | Trường hợp biên | Hành vi mong đợi | HTTP |
|---|---|---|---:|
| EC-33 | Hủy đơn `BOOKED` | Chuyển `CANCELLED`, dòng vẫn tồn tại trong `stays` | `200` |
| EC-34 | Hủy đơn đã `CANCELLED` | Từ chối | `409` |
| EC-35 | Hủy đơn đã `COMPLETED` | Từ chối, không phá doanh thu | `409` |
| EC-36 | Hoàn tất đơn không truyền body JSON hoặc `loyaltyCode: null` / `"   "` | Hợp lệ, `discount = 0`, `finalAmount = totalPrice + totalFee` | `200` |
| EC-37 | `PAW10` cho đơn 1 đêm (ví dụ đơn `#6` `nights = 1`) | Từ chối, đơn vẫn `BOOKED` | `400` |
| EC-38 | Mã ưu đãi sai (`"VIP"`, `"paw10"`, `"PAW20"`) | Từ chối, đơn vẫn `BOOKED` | `400` |
| EC-39 | `PAW10` cho đơn giá trị lớn (`totalPrice = 1250000`, `10% = 125000`) | Chặn trần giảm tối đa `100000 VND` | `200` |
| EC-40 | Thanh toán hoàn tất lần thứ 2 cho đơn đã `COMPLETED` | Từ chối | `409` |
| EC-41 | Hoàn tất đơn đã `CANCELLED` | Từ chối | `409` |
| EC-42 | Làm tròn tiền `PAW10` / `15%` / `30%` | Dùng `BigDecimal` + `RoundingMode.HALF_UP` (tránh sai số `double`) | `200` |

## 5. Báo cáo công suất & doanh thu ngày

| Mã | Trường hợp biên | Hành vi mong đợi | HTTP |
|---|---|---|---:|
| EC-43 | Thiếu query param `reportDate` hoặc `reportDate=""` | Từ chối | `400` |
| EC-44 | `reportDate` sai định dạng hoặc ngày không tồn tại (`2026-02-31`) | Từ chối | `400` |
| EC-45 | Ngày chỉ có đơn `BOOKED`, không có `COMPLETED` (ví dụ `2026-12-26`) | `capacity.SMALL.bookedCount = 4, availableCount = 0`, `LARGE = 0/4`, toàn bộ doanh thu = `0` | `200` |
| EC-46 | Ngày có đơn mẫu `COMPLETED` (`#5` Max ngày `2026-12-15`) sau khi nâng cấp schema | Backfill idempotent gán `final_amount = total_price + total_fee - discount = 500000` → `completedCount = 1`, `totalRevenue = 500000`; công suất `BOOKED` cả 2 loại là `0/4` | `200` |
| EC-47 | Ngày không có bất kỳ đơn nào | `capacity` cả 2 loại `bookedCount = 0, availableCount = 4`; doanh thu = `0` | `200` |
| EC-48 | Đơn `CANCELLED` trùng `reportDate` | Không tính vào `bookedCount` và không tính vào doanh thu | `200` |
| EC-49 | Đơn `BOOKED` có `checkInDate` sau `reportDate` nhưng tạo trong `reportDate` | Không tính vào báo cáo `reportDate` (chỉ lọc theo `check_in_date`) | `200` |

## 6. Frontend React

| Mã | Trường hợp biên | Hành vi mong đợi |
|---|---|---|
| EC-50 | Backend trả `400`/`404`/`409` | Hiển thị banner lỗi đúng nội dung `data.error`, không làm crash app |
| EC-51 | Danh sách lọc không có kết quả | Hiển thị empty state rõ ràng thay vì bảng trắng |
| EC-52 | Mất kết nối Backend khi tải/thao tác | Hiển thị banner lỗi thân thiện, giữ UI không crash |
| EC-53 | Thao tác thành công (tạo/hủy/đổi lịch/hoàn tất) | Tự động gọi lại `GET /api/stays` (và cập nhật báo cáo nếu đang hiển thị) để không hiện dữ liệu cũ |
