# Kế hoạch 07: Kiểm thử tích hợp toàn hệ thống & Chuẩn bị nộp bài

> **Phụ thuộc:** Hoàn thành các kế hoạch [02](./02-extension-database.md) đến [06](./06-monthly-report.md).

---

## 1. Mục tiêu
Kiểm chứng toàn bộ hệ thống DeskHub Booking (Nhóm 4.1, 4.2, 4.3) chạy thật trên MySQL + Spring Boot + React/Vite, đảm bảo không hồi quy chức năng cũ và sẵn sàng dữ liệu cho `submission.md`.

---

## 2. Specification liên quan
- [AGENTS.md](../../AGENTS.md)
- [deskhub-booking.md](../specs/deskhub-booking.md)
- [02-booking-extension.md](../specs/02-booking-extension.md)
- [03-extension-capacity.md](../specs/03-extension-capacity.md)
- [04-booking-checkout.md](../specs/04-booking-checkout.md)
- [05-monthly-report.md](../specs/05-monthly-report.md)

---

## 3. File dự kiến thay đổi
- Không sửa code nghiệp vụ nếu mọi ca kiểm thử đạt.
- `submission.md` (chỉ cập nhật bằng chứng chạy thật khi được yêu cầu nộp bài).

---

## 4. Danh sách Task theo thứ tự
1. **Task 1 — Reset dữ liệu sạch:**
   - Nạp lại `deskhub-booking/database/init.sql` vào MySQL (`deskhub_db`).
2. **Task 2 — Chạy automated test & build:**
   - Chạy `.\gradlew.bat test` ở `deskhub-booking/backend`.
   - Chạy `npm run build` ở `deskhub-booking/frontend`.
3. **Task 3 — Kiểm thử API & UI thực tế:**
   - Khởi động Spring Boot (`.\gradlew.bat bootRun`) và Vite (`npm run dev`).
   - Chạy lần lượt kịch bản thành công & thất bại cho 4.1, 4.2, 4.3 (bao gồm ca gia hạn `#3` thêm 2 ngày `409` vs 1 ngày `200`, kiểm tra `zones.daily_rate` không đổi).
4. **Task 4 — Kiểm tra phạm vi sửa đổi:**
   - Chạy `git status` và `git diff --stat`, xác nhận `.env` và `sample-agent.diff` không bị sửa.

---

## 5. Cách kiểm chứng
```powershell
cd deskhub-booking\backend; .\gradlew.bat test
cd ..\frontend; npm run build
git status
```

---

## 6. Test case
- **Thành công:** Toàn bộ API cũ (`health`, `zones`, `bookings` GET/POST) và mới (`checkin`, `extend`, `detail`, `checkout`, `reports/monthly`) hoạt động đúng trên dữ liệu reset từ `init.sql`.
- **Thất bại:** Không còn lỗi `500`, không lệch số tiền/trạng thái, không mutate `zones.daily_rate`.

---

## 7. Điều kiện hoàn thành
- [ ] Tất cả ca kiểm thử 4.1, 4.2, 4.3 pass trên môi trường chạy thật.
- [ ] `.\gradlew.bat test` và `npm run build` pass.
- [ ] `git status` sạch phạm vi, không sửa `.env` và `sample-agent.diff`.
