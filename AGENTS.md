# AGENTS.md — Quy ước kiểm soát AI Agent cho PawCare Clinic

Tài liệu này là bộ quy tắc bắt buộc, có thể kiểm chứng, áp dụng cho mọi AI Agent và lập trình viên làm việc trên repository `pawcare-clinic` (`starter-kit/`).

## 1. Phạm vi và bảo toàn starter-kit

1. **Đọc yêu cầu trước khi sửa mã:** Trước khi chỉnh sửa bất kỳ tệp nào ở mỗi phase, phải đọc `docs/REQUIREMENTS.md`, `docs/BUSINESS_RULES.md`, `docs/EDGE_CASES.md` và phạm vi tệp của phase đó trong `docs/IMPLEMENTATION_PLAN.md`.
2. **Không sửa ngoài phạm vi:** Chỉ tạo hoặc sửa các tệp được liệt kê cho phase hiện tại. Không tái cấu trúc tệp không liên quan.
3. **Bảo toàn tệp gốc bắt buộc:**
   - KHÔNG sửa `sample-agent.diff`.
   - KHÔNG sửa `pawcare-clinic/database/init.sql` (giữ nguyên bảng `stays` ban đầu và 9 đơn mẫu).
   - KHÔNG sửa `pawcare-clinic/backend/src/main/java/com/pawcare/PawCareApplication.java`, `CorsConfig.java`, `HealthController.java` nếu không có lỗi kỹ thuật rõ ràng và chưa được phê duyệt.
   - KHÔNG tạo Gradle Wrapper (`gradlew`, `gradlew.bat`). Dùng Gradle `8.10.2` đã cache.
   - KHÔNG thêm thư viện bên thứ ba mới vào `build.gradle` hoặc `package.json` khi Java/Spring Boot/React hiện có đã đáp ứng đủ.
4. **Không xóa dữ liệu người dùng:** Không chạy `DELETE FROM stays`, `DROP DATABASE`, hay nạp lại `database/init.sql` lên database có dữ liệu cần giữ nếu chưa được người dùng cho phép.

## 2. An toàn bí mật và cấu hình môi trường

1. **Quy tắc tuyệt đối với `.env`:**
   - KHÔNG mở, KHÔNG đọc, KHÔNG in, KHÔNG trích xuất giá trị của `pawcare-clinic/.env` bằng bất kỳ công cụ hay lệnh nào (`read_file`, `Get-Content`, `cat`, `type`, `grep`, v.v.).
   - Chỉ được kiểm tra sự tồn tại và trạng thái Git (`Test-Path`, `git check-ignore`, `git ls-files`).
2. **Không commit secret hoặc file sinh tự động:** Các mẫu sau phải luôn bị bỏ qua bởi `.gitignore` và KHÔNG xuất hiện trong `git ls-files`:
   - `pawcare-clinic/.env` (và mọi `.env*` trừ `.env.example`).
   - `pawcare-clinic/backend/build/`, `pawcare-clinic/backend/.gradle/`, `*.class`.
   - `pawcare-clinic/frontend/node_modules/`, `pawcare-clinic/frontend/dist/`.
   - `*.log`, `*.tmp`, `*.bak`, `*.db`, `*.sqlite*`, `.idea/`, `*.iml`, `.vscode/`.
3. **Không lộ mật khẩu:** Không ghi mật khẩu MySQL vào mã nguồn, test, tài liệu, command log hay `submission.md`. Mọi thông tin kết nối DB phải truyền qua biến môi trường (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`).

## 3. Kiến trúc và quy ước mã nguồn

1. **Đặt tên:** Mọi tệp, class, method, biến, hằng số, bảng và cột DB mới đặt bằng tiếng Anh rõ nghĩa (`camelCase` cho Java/JS, `PascalCase` cho class/component, `snake_case` cho bảng/cột SQL).
2. **Phân tầng bắt buộc (Backend):**
   - `controller/`: Chỉ nhận request, gọi `Service`, trả HTTP status và DTO response. **Không** chứa logic tính toán nghiệp vụ, truy vấn Repository hay luật chuyển trạng thái.
   - `service/`: Chứa toàn bộ nghiệp vụ, validation, tính phí/giảm giá/doanh thu, kiểm soát trạng thái và sức chứa.
   - `repository/`: Chỉ định nghĩa truy vấn dữ liệu (Spring Data JPA / lock query). **Không** chứa business logic.
   - `exception/`: Sử dụng một `@RestControllerAdvice` duy nhất trả JSON `{ "error": "..." }` nhất quán cho mọi lỗi `400`, `404`, `409` và lỗi không mong muốn.
   - **Không nuốt exception:** Không dùng `catch (Exception e) {}` bỏ qua lỗi hoặc trả `200 OK` khi thao tác thất bại.
3. **Transaction & đồng thời (concurrency):**
   - Mọi thao tác ghi ảnh hưởng kiểm tra sức chứa hoặc nhiều bảng (`createStay`, `rescheduleStay`, `completeStay`, `cancelStay`) phải đặt trong `@Transactional`.
   - Kiểm tra sức chứa trong `createStay` và `rescheduleStay` phải khóa hàng theo `(check_in_date, kennel_type)` trong MySQL (`PESSIMISTIC_WRITE`) trước khi đếm `BOOKED`, ngăn vượt trần 4 đơn khi có request đồng thời.
4. **Tiền tệ chính xác:**
   - KHÔNG dùng `float` hoặc `double` để lưu hoặc tính tiền VND.
   - Lưu tiền bằng `Integer` tương thích cột `INT` của `database/init.sql`.
   - Tính phần trăm phí đổi lịch (`15%`, `30%`) và giảm giá `PAW10` (`10%`) bằng `BigDecimal` với `RoundingMode.HALF_UP`, scale `0`, chuyển về `int` qua `intValueExact()`.
5. **Ngày tháng và `TODAY`:**
   - KHÔNG gọi `LocalDate.now()` trong logic nghiệp vụ.
   - Đọc `TODAY` từ property `pawcare.today` (nguồn từ biến môi trường `PAWCARE_TODAY`, mặc định `2026-12-20`) thông qua một thành phần duy nhất (`SystemDateProvider`).
   - Parse ngày nghiêm ngặt theo định dạng `uuuu-MM-dd` với `ResolverStyle.STRICT` và kiểm tra regex `^\d{4}-\d{2}-\d{2}$`.
   - Mọi phép so sánh và tính khoảng cách ngày (`ChronoUnit.DAYS.between`) dùng `LocalDate`, KHÔNG so sánh chuỗi.
6. **Frontend React:**
   - KHÔNG hardcode 9 đơn mẫu vào state React.
   - KHÔNG dùng `localStorage` để lưu dữ liệu nghiệp vụ.
   - KHÔNG tạo mock API thay thế Backend thật.
   - Mọi thao tác đều gọi `/api/...` qua Vite proxy (`http://localhost:8080`).

## 4. Kỷ luật kiểm chứng và báo cáo

1. **Không tự nhận `PASS` khi chưa chạy:** Mọi kết luận `PASS` phải đi kèm lệnh thực thi thực tế và output thật. Nếu chưa chạy được do thiếu môi trường/thông tin đăng nhập DB, ghi `BLOCKED` kèm lý do và việc còn thiếu.
2. **Không dùng mock thay kiểm chứng tích hợp MySQL:** Unit test được dùng mock để kiểm tra nhánh logic cô lập, nhưng kiểm chứng tích hợp của Vấn đề 1, 2, 3 BẮT BUỘC phải chạy trên Backend Spring Boot + MySQL 8 thực tế (bao gồm restart Backend để xác nhận lịch sử `reschedule_logs` bền vững).
3. **Không bỏ qua test lỗi:** Nếu có test FAIL hoặc lỗi console trên trình duyệt, phải sửa và chạy lại trước khi báo hoàn thành phase.
4. **Không giả mạo bằng chứng trong `submission.md`:** Chỉ dán request, HTTP status, response và kết quả SQL đã thực thi thật.

## 5. Kỷ luật Git

1. **Không tự động commit hoặc push:** Chỉ `git commit` khi người dùng phê duyệt. Không bao giờ `git push` tự động.
2. **Không stage mù quáng:** Không dùng `git add -A` hay `git add .` khi chưa kiểm tra `git status --short`. Luôn xác nhận không có `.env`, `build/`, `.gradle/`, `node_modules/`, `dist/`.
3. **Rà soát trước bàn giao:** Luôn chạy `git diff --check`, `git diff --stat`, `git status --short` trước khi báo cáo kết thúc mỗi phase.
