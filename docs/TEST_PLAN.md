# TEST_PLAN.md — Kế hoạch kiểm thử PawCare Clinic

Toàn bộ kết quả thực tế **CHƯA ĐƯỢC CHẠY** ở Phase 1 — cột trạng thái để `NOT TESTED` cho đến khi có bằng chứng chạy thật.

Mặc định giả định dữ liệu khởi tạo sạch từ `pawcare-clinic/database/init.sql` (9 đơn `#1`–`#9`) và `PAWCARE_TODAY=2026-12-20`.

## 1. Kiểm thử Vấn đề 1 — Quản lý đơn cốt lõi (`REQ-01`, `REQ-02`, `REQ-03`)

| Test ID | Preconditions | Request / Input | Expected HTTP | Expected Response | Expected DB State | Status |
|---|---|---|---:|---|---|---|
| TC-STAY-001 | 9 đơn mẫu | `GET /api/stays` | `200` | Mảng 9 đơn sắp xếp `id` từ `1` đến `9` | Không thay đổi | NOT TESTED |
| TC-STAY-002 | 9 đơn mẫu | `GET /api/stays?petName=%20milo%20` | `200` | Trả đúng 1 đơn: `#1` (`Milo`) | Không thay đổi | NOT TESTED |
| TC-STAY-003 | 9 đơn mẫu | `GET /api/stays?petName=M` | `200` | Trả các đơn chứa `m` không phân biệt hoa/thường (`#1` Milo, `#5` Max) | Không thay đổi | NOT TESTED |
| TC-STAY-004 | 9 đơn mẫu | `GET /api/stays?status=BOOKED` | `200` | Trả 7 đơn `BOOKED` (`#1,#2,#3,#6,#7,#8,#9`) | Không thay đổi | NOT TESTED |
| TC-STAY-005 | 9 đơn mẫu | `GET /api/stays?status=INVALID` | `400` | `{ "error": "..." }` | Không thay đổi | NOT TESTED |
| TC-STAY-006 | 9 đơn mẫu | `GET /api/stays?status=booked` | `400` | `{ "error": "..." }` | Không thay đổi | NOT TESTED |
| TC-STAY-007 | Ngày `2026-12-24` trống | `POST /api/stays` `{ "petName": "  Corgi  ", "ownerName": "  An  ", "kennelType": "SMALL", "checkInDate": "2026-12-24", "nights": 2 }` | `201` | `petName="Corgi"`, `ownerName="An"`, `totalPrice=400000`, `status="BOOKED"`, `rescheduleCount=0`, `totalFee=0`, `discount=0`, `finalAmount=null` | Thêm 1 dòng `BOOKED` | NOT TESTED |
| TC-STAY-008 | Ngày `2026-12-26` có 4 `SMALL`, 0 `LARGE` | `POST /api/stays` `LARGE`, `2026-12-26`, `nights=5` | `201` | `totalPrice=1250000`, `status="BOOKED"` | Thêm 1 dòng `LARGE` (tách biệt `SMALL`) | NOT TESTED |
| TC-STAY-009 | Ngày `2026-12-26` có 4 `SMALL` | `POST /api/stays` `SMALL`, `2026-12-26`, `nights=1` | `409` | `{ "error": "..." }` | Không thêm dòng mới (`SMALL` vẫn 4) | NOT TESTED |
| TC-STAY-010 | Bất kỳ | `POST /api/stays` với `checkInDate="2026-02-31"` | `400` | `{ "error": "..." }` | Không thêm dòng | NOT TESTED |
| TC-STAY-011 | `TODAY=2026-12-20` | `POST /api/stays` với `checkInDate="2026-12-19"` | `400` | `{ "error": "..." }` | Không thêm dòng | NOT TESTED |
| TC-STAY-012 | Bất kỳ | `POST /api/stays` với `nights=0` và ca riêng `nights=31` | `400` | `{ "error": "..." }` | Không thêm dòng | NOT TESTED |
| TC-STAY-013 | Bất kỳ | `POST /api/stays` với `petName="   "`, ca riêng `kennelType="XL"`, ca riêng `nights=2.5` | `400` | `{ "error": "..." }` | Không thêm dòng | NOT TESTED |
| TC-STAY-014 | Đơn `#1` hoặc đơn mới đang `BOOKED` | `POST /api/stays/{id}/cancel` | `200` | `status="CANCELLED"` | Dòng vẫn tồn tại với `status='CANCELLED'` | NOT TESTED |
| TC-STAY-015 | Đơn `#4` đang `CANCELLED` | `POST /api/stays/4/cancel` | `409` | `{ "error": "..." }` | Giữ nguyên `CANCELLED` | NOT TESTED |
| TC-STAY-016 | Đơn `#5` đang `COMPLETED` | `POST /api/stays/5/cancel` | `409` | `{ "error": "..." }` | Giữ nguyên `COMPLETED` | NOT TESTED |
| TC-STAY-017 | ID `9999` không tồn tại | `POST /api/stays/9999/cancel` | `404` | `{ "error": "..." }` | Không thay đổi | NOT TESTED |
| TC-STAY-018 | Ngày `2026-12-30` đang có 3 `SMALL` `BOOKED` | 2 request đồng thời `POST /api/stays` `SMALL` `2026-12-30` | `201` và `409` | 1 thành công, 1 xung đột | Đúng 4 dòng `BOOKED`, không bao giờ 5 | NOT TESTED |
| TC-STAY-019 | 9 đơn mẫu | `GET /api/stays?petName=%25` | `200` | `[]` (escape wildcard `%`, không trả cả bảng) | Không thay đổi | NOT TESTED |
| TC-STAY-020 | Bất kỳ | `POST /api/stays` với `petName` dài 101 ký tự, ca riêng `/api/stays/abc/cancel` | `400` / `400` | `{ "error": "..." }` | Không thay đổi | NOT TESTED |
| TC-STAY-021 | Ngày có 3 `BOOKED` + 1 `CANCELLED` (hoặc 1 `COMPLETED`) cùng loại | `POST /api/stays` cùng ngày/loại | `201` | Tạo thành công vì chỉ đếm `BOOKED` | Tổng 4 `BOOKED` + 1 không `BOOKED` | NOT TESTED |

## 2. Kiểm thử Vấn đề 2 — Đổi lịch & Lịch sử (`REQ-04`, `REQ-05`)

| Test ID | Preconditions | Request / Input | Expected HTTP | Expected Response | Expected DB State | Status |
|---|---|---|---:|---|---|---|
| TC-RESCHEDULE-001 | `#1` Milo (`SMALL`, `2026-12-25`, `400000`, `BOOKED`, `daysInAdvance=5`) | `POST /api/stays/1/reschedule` `{ "newDate": "2026-12-27" }` | `200` | `fee=0`, `rescheduleCount=1`, `totalFee=0`, `checkInDate="2026-12-27"`, `history` có 1 mục | `stays` cập nhật, `reschedule_logs` thêm 1 dòng (`days_in_advance=5, fee=0, performed_at=2026-12-20`) | NOT TESTED |
| TC-RESCHEDULE-002 | `#2` Bong (`SMALL`, `2026-12-22`, `600000`, `BOOKED`, `daysInAdvance=2`) | `POST /api/stays/2/reschedule` `{ "newDate": "2026-12-29" }` | `200` | `fee=90000`, `rescheduleCount=1`, `totalFee=90000`, `history` có 1 mục | `stays` cập nhật, `reschedule_logs` lưu `fee=90000, days_in_advance=2` | NOT TESTED |
| TC-RESCHEDULE-003 | `#3` Lucky (`LARGE`, `2026-12-20`, `500000`, `BOOKED`, `daysInAdvance=0`), ngày `2026-12-26` có 4 `SMALL`, 0 `LARGE` | `POST /api/stays/3/reschedule` `{ "newDate": "2026-12-26" }` | `200` | `fee=150000`, `rescheduleCount=1`, `totalFee=150000`, `checkInDate="2026-12-26"` | `LARGE` được nhận vào `2026-12-26`; `reschedule_logs` lưu `fee=150000, days_in_advance=0` | NOT TESTED |
| TC-RESCHEDULE-004 | Unit/Integration test với `today=2026-12-21` trên đơn `#3` (`2026-12-20`, `daysInAdvance=-1`) | `POST /api/stays/3/reschedule` `{ "newDate": "2026-12-29" }` | `409` | `{ "error": "..." }` | Không đổi ngày, không ghi log | NOT TESTED |
| TC-RESCHEDULE-005 | `#1` đã đổi lần 1 (`2026-12-27`), đổi lần 2 sang `2026-12-28`, sau đó thử lần 3 sang `2026-12-30` | Lần 2 → `200`; Lần 3 → `409` | `200` / `409` | Lần 3 trả `{ "error": "..." }` | `rescheduleCount=2`, `reschedule_logs` đúng 2 dòng | NOT TESTED |
| TC-RESCHEDULE-006 | `#1` (`SMALL`) muốn đổi sang `2026-12-26` (đầy 4 `SMALL`) | `POST /api/stays/1/reschedule` `{ "newDate": "2026-12-26" }` | `409` | `{ "error": "..." }` | Không đổi ngày, không ghi log | NOT TESTED |
| TC-RESCHEDULE-007 | `#1` (`checkInDate=2026-12-25`) | `POST /api/stays/1/reschedule` `{ "newDate": "2026-12-25" }` | `400` | `{ "error": "..." }` | Không thay đổi | NOT TESTED |
| TC-RESCHEDULE-008 | `#1` | `POST /api/stays/1/reschedule` với `"2026-02-31"` và ca riêng `"2026-12-19"` | `400` | `{ "error": "..." }` | Không thay đổi | NOT TESTED |
| TC-RESCHEDULE-009 | `#4` (`CANCELLED`) | `POST /api/stays/4/reschedule` `{ "newDate": "2026-12-30" }` | `409` | `{ "error": "..." }` | Không thay đổi | NOT TESTED |
| TC-RESCHEDULE-010 | `#5` (`COMPLETED`) | `POST /api/stays/5/reschedule` `{ "newDate": "2026-12-30" }` | `409` | `{ "error": "..." }` | Không thay đổi | NOT TESTED |
| TC-RESCHEDULE-011 | ID `9999` không tồn tại | `POST /api/stays/9999/reschedule` `{ "newDate": "2026-12-30" }` | `404` | `{ "error": "..." }` | Không thay đổi | NOT TESTED |
| TC-RESCHEDULE-012 | Sau khi `#2` đổi lịch, restart Backend | `GET /api/stays/2/reschedules` | `200` | Trả đầy đủ danh sách lịch sử cũ của `#2` | Dữ liệu vẫn nguyên trong `reschedule_logs` | NOT TESTED |
| TC-RESCHEDULE-013 | Unit test: giả lập lỗi khi lưu `RescheduleLog` | Gọi `rescheduleStay` | Exception | Rollback | `stays` không bị tăng `rescheduleCount` hay `totalFee` | NOT TESTED |
| TC-RESCHEDULE-014 | Repository/Unit test | Kiểm tra đếm sức chứa loại trừ `id <> stayId` | — | Không tự đếm chính mình | — | NOT TESTED |
| TC-RESCHEDULE-015 | Đơn mới `2026-12-25` (`daysInAdvance=5`), đổi lần 1 sang `2026-12-21` (`fee=0`), đổi lần 2 sang `2026-12-24` (`daysInAdvance=1`, `fee=15%`) | 2 lần `POST /api/stays/{id}/reschedule` | `200` / `200` | `totalFee` cộng dồn `0 + round(totalPrice * 0.15)` | 2 dòng `reschedule_logs` | NOT TESTED |

## 3. Kiểm thử Vấn đề 3 — Hoàn tất đơn & Báo cáo ngày (`REQ-06`, `REQ-07`)

| Test ID | Preconditions | Request / Input | Expected HTTP | Expected Response | Expected DB State | Status |
|---|---|---|---:|---|---|---|
| TC-CHECKOUT-001 | `#2` Bong đã đổi từ `2026-12-22` → `2026-12-29` (`totalPrice=600000`, `totalFee=90000`, `nights=3`) | `POST /api/stays/2/complete` `{ "loyaltyCode": "PAW10" }` | `200` | `status="COMPLETED"`, `discount=60000`, `finalAmount=630000` | `stays` lưu `status='COMPLETED', discount=60000, final_amount=630000` | NOT TESTED |
| TC-CHECKOUT-002 | Đơn `BOOKED` không mã (`totalPrice=400000`, `totalFee=0`) | `POST /api/stays/{id}/complete` (không body hoặc `{ "loyaltyCode": "" }`) | `200` | `status="COMPLETED"`, `discount=0`, `finalAmount=400000` | `stays` lưu `discount=0, final_amount=400000` | NOT TESTED |
| TC-CHECKOUT-003 | Đơn `LARGE` 5 đêm (`totalPrice=1250000`, `totalFee=0`) | `POST /api/stays/{id}/complete` `{ "loyaltyCode": "PAW10" }` | `200` | `discount=100000` (trần), `finalAmount=1150000` | `stays` lưu `discount=100000, final_amount=1150000` | NOT TESTED |
| TC-CHECKOUT-004 | `#6` Su (`nights=1`, `BOOKED`) | `POST /api/stays/6/complete` `{ "loyaltyCode": "PAW10" }` | `400` | `{ "error": "..." }` | `#6` vẫn `BOOKED` | NOT TESTED |
| TC-CHECKOUT-005 | Đơn `BOOKED` | `POST /api/stays/{id}/complete` với `"WRONG"` và ca riêng `"paw10"` | `400` | `{ "error": "..." }` | Vẫn `BOOKED` | NOT TESTED |
| TC-CHECKOUT-006 | `#4` (`CANCELLED`) | `POST /api/stays/4/complete` `{}` | `409` | `{ "error": "..." }` | Giữ `CANCELLED` | NOT TESTED |
| TC-CHECKOUT-007 | `#2` đã `COMPLETED` | `POST /api/stays/2/complete` `{}` | `409` | `{ "error": "..." }` | Không đổi | NOT TESTED |
| TC-CHECKOUT-008 | `#2` đã `COMPLETED` | `POST /api/stays/2/cancel` và `POST /api/stays/2/reschedule` | `409` / `409` | `{ "error": "..." }` | Giữ `COMPLETED` | NOT TESTED |
| TC-CHECKOUT-009 | ID `9999` không tồn tại | `POST /api/stays/9999/complete` `{}` | `404` | `{ "error": "..." }` | Không thay đổi | NOT TESTED |
| TC-REPORT-001 | Dữ liệu mẫu (chưa thêm/đổi đơn `LARGE` sang `2026-12-26`) | `GET /api/reports/daily?reportDate=2026-12-26` | `200` | `SMALL: 4/4 (avail 0)`, `LARGE: 0/4 (avail 4)`, doanh thu toàn `0` | Chỉ đọc | NOT TESTED |
| TC-REPORT-002 | Sau TC-RESCHEDULE-002 + TC-CHECKOUT-001 (`#2` `COMPLETED` ở `2026-12-29`) | `GET /api/reports/daily?reportDate=2026-12-29` | `200` | `SMALL: 0/4`, `LARGE: 0/4`, `completedCount=1`, `totalOriginalRevenue=600000`, `totalRescheduleFee=90000`, `totalDiscount=60000`, `totalRevenue=630000` | Khớp đối chiếu SQL | NOT TESTED |
| TC-REPORT-003 | Dữ liệu mẫu (`#5` Max `COMPLETED` ngày `2026-12-15`, đã backfill `final_amount=500000`) | `GET /api/reports/daily?reportDate=2026-12-15` | `200` | `SMALL: 0/4`, `LARGE: 0/4`, `completedCount=1`, `totalOriginalRevenue=500000`, `totalRescheduleFee=0`, `totalDiscount=0`, `totalRevenue=500000` | Khớp đối chiếu SQL | NOT TESTED |
| TC-REPORT-004 | Ngày trống `2027-01-10` | `GET /api/reports/daily?reportDate=2027-01-10` | `200` | `SMALL: 0/4`, `LARGE: 0/4`, 5 chỉ số doanh thu = `0` | Chỉ đọc | NOT TESTED |
| TC-REPORT-005 | Thiếu tham số | `GET /api/reports/daily` | `400` | `{ "error": "..." }` | Chỉ đọc | NOT TESTED |
| TC-REPORT-006 | Rỗng / sai định dạng / ngày sai | `GET /api/reports/daily?reportDate=2026-02-31` và `reportDate=2026-12-5` | `400` | `{ "error": "..." }` | Chỉ đọc | NOT TESTED |
| TC-REPORT-007 | Sau khi `#3` đổi sang `2026-12-26` (`LARGE`) | `GET /api/reports/daily?reportDate=2026-12-26` | `200` | `SMALL: 4/4 (avail 0)`, `LARGE: 1/4 (avail 3)` | Chỉ đọc | NOT TESTED |

## 4. Kiểm thử Concurrency & Transaction Integrity

| Test ID | Preconditions | Request / Kịch bản | Expected HTTP | Expected Behavior / DB State | Status |
|---|---|---|---:|---|---|
| TC-CONC-001 | Ngày `2027-01-05` chưa có lock row trong `daily_capacity_locks` | 2 request đồng thời `POST /api/stays` cùng `(2027-01-05, SMALL)` | Cả 2 trả `201` | Tổng `BOOKED` = 2; chỉ có **duy nhất 1** lock row `(2027-01-05, SMALL)` trong `daily_capacity_locks` | NOT TESTED |
| TC-CONC-002 | Ngày `2027-01-06` đang có `3` `BOOKED` `SMALL` (tranh slot thứ 4) | 2 request đồng thời `POST /api/stays` cùng `(2027-01-06, SMALL)` | 1 trả `201`, 1 trả `409` | Tổng `BOOKED` tối đa `4`, không bao giờ `5` | NOT TESTED |
| TC-CONC-003 | Ngày `2027-01-07` đang có `3` `BOOKED` `SMALL`; có 2 đơn `BOOKED` `SMALL` ở ngày khác | 2 request đồng thời `POST /api/stays/{id}/reschedule` vào `(2027-01-07, SMALL)` | 1 trả `200`, 1 trả `409` | Tổng `BOOKED` ngày `2027-01-07` tối đa `4`; đơn bị `409` giữ nguyên ngày cũ và không ghi `reschedule_logs` | NOT TESTED |
| TC-CONC-004 | Giao dịch `rescheduleStay` gặp lỗi sau khi sửa `Stay` (giả lập lỗi khi ghi `reschedule_logs`) | Gọi `rescheduleStay` | Exception / Rollback | `stays` không đổi ngày/phí/`rescheduleCount` và `reschedule_logs` không có dòng dở dang | NOT TESTED |

## 5. Kiểm thử React UI & Build (`REQ-09`)

| Test ID | Kịch bản | Kết quả mong đợi | Status |
|---|---|---|---|
| TC-UI-001 | Mở `http://localhost:5173` | Hiển thị `TODAY = 2026-12-20`, tải đủ 9 đơn từ MySQL, 0 lỗi console | NOT TESTED |
| TC-UI-002 | Tìm `" milo "`, lọc `BOOKED`, lọc không có kết quả | Cập nhật đúng bảng, hiện empty state khi 0 dòng | NOT TESTED |
| TC-UI-003 | Tạo đơn hợp lệ & tạo đơn lỗi (`2026-12-26` `SMALL`) | Banner thành công/lỗi rõ ràng, bảng tự reload | NOT TESTED |
| TC-UI-004 | Hủy đơn | Chuyển `CANCELLED`, không xóa dòng | NOT TESTED |
| TC-UI-005 | Đổi lịch & xem lịch sử | Hiện phí, cập nhật `totalFee`/`rescheduleCount`, bảng lịch sử hiện đầy đủ và còn sau F5 | NOT TESTED |
| TC-UI-006 | Hoàn tất đơn với `PAW10` & mã sai | Hiện banner lỗi khi mã sai; khi thành công hiện `discount` & `finalAmount` và chuyển `COMPLETED` | NOT TESTED |
| TC-UI-007 | Xem báo cáo `2026-12-26` và `2026-12-29` | Hiện đúng công suất `SMALL`/`LARGE` và 5 chỉ số doanh thu | NOT TESTED |
| TC-UI-008 | `cd frontend; npm run build` | Build thoát mã `0`, không lỗi | NOT TESTED |
