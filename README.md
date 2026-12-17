# PawCare Clinic — Hệ thống quản lý lưu trú thú cưng

Ứng dụng nội bộ cho Trung tâm Thú y và Lưu trú Thú cưng PawCare (`Hackathon 01 — Đề số 01`).

## Công nghệ

- **Backend:** Java 17, Spring Boot 3.3.5, Gradle 8.10.2, Spring Data JPA, MySQL 8 (`port 8080`)
- **Frontend:** React 18, Vite 5 (`port 5173`, proxy `/api` → `http://localhost:8080`)
- **Database:** MySQL 8 (`database/init.sql` giữ nguyên 9 đơn mẫu; schema mở rộng tự động + backfill idempotent `final_amount`)

## Tài liệu quy trình AI-Driven

- [AGENTS.md](AGENTS.md)
- [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md)
- [docs/BUSINESS_RULES.md](docs/BUSINESS_RULES.md)
- [docs/EDGE_CASES.md](docs/EDGE_CASES.md)
- [docs/IMPLEMENTATION_PLAN.md](docs/IMPLEMENTATION_PLAN.md)
- [docs/TEST_PLAN.md](docs/TEST_PLAN.md)
- [docs/DIFF_CRITIQUE.md](docs/DIFF_CRITIQUE.md)
- [docs/FINAL_REQUIREMENTS_TRACEABILITY.md](docs/FINAL_REQUIREMENTS_TRACEABILITY.md)
- [docs/FINAL_TEST_REPORT.md](docs/FINAL_TEST_REPORT.md)
- [docs/FINAL_HACKATHON_REPORT.md](docs/FINAL_HACKATHON_REPORT.md)

## Hướng dẫn chạy (Windows PowerShell)

1. Thiết lập biến môi trường `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `PAWCARE_TODAY="2026-12-20"` trong phiên PowerShell (không commit `.env` lên Git).
2. Chạy Backend:
   ```powershell
   cd pawcare-clinic\backend
   $env:PAWCARE_TODAY="2026-12-20"
   & "$env:USERPROFILE\.gradle\wrapper\dists\gradle-8.10.2-bin\a04bxjujx95o3nb99gddekhwo\gradle-8.10.2\bin\gradle.bat" bootRun
   ```
3. Chạy Frontend:
   ```powershell
   cd pawcare-clinic\frontend
   npm install
   npm run dev
   ```
4. Mở `http://localhost:5173`.
