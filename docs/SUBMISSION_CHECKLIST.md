# SUBMISSION_CHECKLIST.md — Danh sách kiểm tra trước khi nộp bài

- [x] Có commit gốc `cac1d5d` trước khi sửa mã nguồn.
- [x] Có `>= 3` commit tiến độ rõ ràng, không commit rỗng, không amend baseline, không push tự động.
- [x] Đủ bộ tài liệu AI-Driven (`AGENTS.md`, `docs/REQUIREMENTS.md`, `docs/BUSINESS_RULES.md`, `docs/EDGE_CASES.md`, `docs/IMPLEMENTATION_PLAN.md`, `docs/TEST_PLAN.md`).
- [x] Backend biên dịch và pass `25/25` unit & MockMvc tests (`gradle clean build`).
- [x] Frontend `npm run build` pass không lỗi (`vite build`).
- [x] Phân tích đủ 3 lỗi nghiêm trọng trong `sample-agent.diff` tại `docs/DIFF_CRITIQUE.md` và `submission.md`.
- [x] Bảo toàn nguyên vẹn `sample-agent.diff` và `pawcare-clinic/database/init.sql`.
- [x] `.env` không bị đọc, không bị track (`Tracked sensitive files count: 0`).
- [x] Không commit `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`.
- [ ] **Chờ người dùng chạy từ PowerShell đã cấu hình biến môi trường:** Chạy `MySqlPhase25IntegrationTest` + `MySqlEndToEndIntegrationTest` trên `pawcare_test`, khởi động Backend + Frontend kiểm thử live API & UI trên trình duyệt và dán bằng chứng thật vào `submission.md`.
