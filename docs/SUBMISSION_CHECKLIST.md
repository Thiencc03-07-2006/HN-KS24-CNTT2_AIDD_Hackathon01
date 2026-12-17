# SUBMISSION_CHECKLIST.md — Danh sách kiểm tra trước khi nộp bài

- [x] Có commit gốc `cac1d5d` trước khi sửa mã nguồn.
- [x] Có `>= 3` commit tiến độ rõ ràng, không commit rỗng, không amend baseline, không push tự động.
- [x] Đủ bộ tài liệu AI-Driven (`AGENTS.md`, `docs/REQUIREMENTS.md`, `docs/BUSINESS_RULES.md`, `docs/EDGE_CASES.md`, `docs/IMPLEMENTATION_PLAN.md`, `docs/TEST_PLAN.md`).
- [x] Backend pass **`31/31`** tests (`20` Unit + `5` MockMvc + `6` MySQL 8 integration trên `pawcare_test`, `0` skipped).
- [x] Live API trên `http://localhost:8080` & Vite proxy `http://localhost:5173` pass `24/24` requests thực tế trên `pawcare_test`.
- [x] Frontend `npm run build` pass không lỗi (`vite build`).
- [x] Browser E2E trên Chrome thật pass `9/9` luồng (`0` console errors) và có `8` ảnh chụp thật tại `pawcare-clinic/docs/evidence/`.
- [x] Phân tích đủ 3 lỗi nghiêm trọng trong `sample-agent.diff` tại `docs/DIFF_CRITIQUE.md` và `submission.md`.
- [x] Bảo toàn nguyên vẹn `sample-agent.diff` và `pawcare-clinic/database/init.sql`.
- [x] `.env` không bị đọc, không bị track (`Tracked sensitive files count: 0`).
- [x] Không commit `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`.
- [x] **Thông tin cá nhân trong `submission.md`:** Đã điền `Cao Chí Thiện`, `HN-KS24-CNTT2`, `https://github.com/Thiencc03-07-2006/HN-KS24-CNTT2_AIDD_Hackathon01`.
