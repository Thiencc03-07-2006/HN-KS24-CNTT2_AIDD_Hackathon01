# DIFF_CRITIQUE.md — Phản biện 3 lỗi nghiêm trọng trong `sample-agent.diff`

Tệp đối tượng: [sample-agent.diff](file:///d:/Doanh%20nghiep/AI_Driven_Software_Development/S9/starter-kit/sample-agent.diff) (tuyệt đối không chỉnh sửa, không áp dụng vào mã nguồn).

---

## 1. Ba lỗi nghiêm trọng (Exactly 3 Serious Bugs)

### Lỗi 1 — Xóa kiểm tra trạng thái `BOOKED` trong `cancelStay`
- **Vị trí trong `sample-agent.diff`:** Dòng 6–14 (cụ thể các dòng bị xóa `-` ở dòng 9–11):
  ```java
  -    if (stay.getStatus() != StayStatus.BOOKED) {
  -      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled");
  -    }
       stay.setStatus(StayStatus.CANCELLED);
  ```
- **Nguyên nhân:** Xóa bỏ guard kiểm tra vòng đời trạng thái trước khi chuyển sang `CANCELLED`.
- **Tình huống kích hoạt & Hậu quả thực tế:**
  - Gửi yêu cầu hủy đơn `#4` (đã `CANCELLED`) hoặc đơn `#5` (đã `COMPLETED`): hệ thống trả `200 OK` thay vì `409 Conflict`.
  - Nghiêm trọng nhất là đơn đã thanh toán `COMPLETED` bị ghi đè thành `CANCELLED`, làm sai lệch trạng thái đơn và làm hụt số liệu doanh thu trên báo cáo ngày.
- **Cách sửa đúng:** Khôi phục kiểm tra `if (stay.getStatus() != StayStatus.BOOKED)` → ném `ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled")`.
- **Regression test:** `StayServiceTest.cancelStayOnlyAllowsBookedRegressionForDiffBug1`.

---

### Lỗi 2 — Đếm sức chứa bỏ qua `kennelType` (và không loại trừ chính đơn hiện tại) trong `rescheduleStay`
- **Vị trí trong `sample-agent.diff`:** Dòng 27–30:
  ```java
  long usedCapacity = stayRepository.countByCheckInDateAndStatus(newDate, StayStatus.BOOKED);
  if (usedCapacity >= MAX_CAPACITY_PER_TYPE) {
    throw new ApiException(HttpStatus.CONFLICT, "New date is at full capacity");
  }
  ```
- **Nguyên nhân:** Chỉ lọc theo `checkInDate` và `status`, bỏ qua `kennelType` (và không loại trừ `id <> stayId`), đồng thời không có khóa pessimistic theo `(newDate, kennelType)`.
- **Tình huống kích hoạt & Hậu quả thực tế:**
  - Ngày `2026-12-26` đã có 4 đơn `SMALL` (`#6`–`#9`), còn `LARGE` đang trống `0/4`. Khi đổi đơn `#3` (`Lucky`, `LARGE`) sang `2026-12-26`, `countByCheckInDateAndStatus` trả `4` → bị từ chối nhầm `409` dù chuồng `LARGE` hoàn toàn trống.
  - Ngược lại, nếu vừa có `SMALL` vừa có `LARGE` trên cùng ngày, phép đếm gộp chung làm sai quy tắc độc lập 4 `SMALL` / 4 `LARGE`.
- **Cách sửa đúng:** Khóa slot `(newDate, stay.getKennelType())` và đếm bằng `stayRepository.countByCheckInDateAndKennelTypeAndStatusAndIdNot(newDate, stay.getKennelType(), StayStatus.BOOKED, stay.getId())`.
- **Regression test:** `StayServiceTest.rescheduleCalculatesFeeFromTodayToOldDateAndExcludesSelfRegressionForDiffBug2And3`, `MySqlPhase25IntegrationTest.b3_capacityRulesAndConcurrentLastSlotBookingNeverExceedFour`.

---

### Lỗi 3 — Tính `daysBefore` sai mốc thời gian trong `rescheduleStay`
- **Vị trí trong `sample-agent.diff`:** Dòng 32–35:
  ```java
  long daysBefore = ChronoUnit.DAYS.between(stay.getCheckInDate(), newDate);
  int fee = 0;
  if (daysBefore == 0) fee = (int) Math.round(stay.getTotalPrice() * 0.30);
  else if (daysBefore >= 1 && daysBefore <= 2) fee = (int) Math.round(stay.getTotalPrice() * 0.15);
  ```
- **Nguyên nhân:** Đo khoảng cách giữa `oldCheckInDate` và `newDate` thay vì từ `TODAY` (`PAWCARE_TODAY`) đến `oldCheckInDate`.
- **Tình huống kích hoạt & Hậu quả thực tế:**
  - Với `TODAY = 2026-12-20`, đơn `#2` (`Bong`, `2026-12-22`, báo trước `2` ngày → phải thu `15%` = `90.000 VND`) khi đổi sang `2026-12-29`: code lỗi tính `between(2026-12-22, 2026-12-29) = 7` → trả phí **`0 VND`** thay vì `90.000 VND`.
  - Khi đổi lùi sang `2026-12-21`: `between(2026-12-22, 2026-12-21) = -1` → không vào nhánh nào và lại tính `0 VND`.
  - Khi đơn có `oldCheckInDate < TODAY` (đã quá hạn nhận chuồng), code cũng không chặn `409`.
- **Cách sửa đúng:** Tính `long daysInAdvance = ChronoUnit.DAYS.between(today, stay.getCheckInDate())`; nếu `< 0` trả `409`; dùng `BigDecimal` (`RoundingMode.HALF_UP`) cho `15%` (`1..2` ngày) và `30%` (`0` ngày).
- **Regression test:** `StayServiceTest.rescheduleCalculatesFeeFromTodayToOldDateAndExcludesSelfRegressionForDiffBug2And3`, `StayServiceTest.rescheduleRejectsPastOldDateAndThirdAttempt`.

---

## 2. Ghi nhận các thiếu sót phụ trong cùng `rescheduleStay` (ngoài 3 lỗi chính)

- **Dòng 41 (`return new RescheduleResponse(stay, fee, List.of());`):** Không lưu bản ghi vào bảng `reschedule_logs` trong MySQL và luôn trả danh sách lịch sử rỗng.
- **Thiếu validate `newDate`:** Không kiểm tra `newDate.isBefore(today)` và `newDate.equals(stay.getCheckInDate())` (`400`).
- **Thiếu `@Transactional` và dùng `double`:** Không đảm bảo rollback nguyên tử và dùng số thực `* 0.30` / `* 0.15` thay cho `BigDecimal`.
