# Kế hoạch 06: Báo cáo tháng — Backend & Frontend

> **Lưu ý:** Cần xác nhận điểm khác biệt giữa `year`+`month` vs `YYYY-MM` và lọc theo `checkoutDate` vs `startDate` đã ghi chú trong [05-monthly-report.md](../specs/05-monthly-report.md) trước khi viết code nếu có thay đổi so với đặc tả gốc.

---

## 1. Mục tiêu
Xây dựng API báo cáo doanh thu/hoạt động theo tháng (`GET /api/reports/monthly`) và card **Báo cáo tháng** trên giao diện React.

---

## 2. Specification liên quan
- [AGENTS.md](../../AGENTS.md)
- [05-monthly-report.md](../specs/05-monthly-report.md)

---

## 3. File dự kiến thay đổi
- `deskhub-booking/backend/src/main/java/com/deskhub/controller/ReportController.java` (tạo mới)
- `deskhub-booking/backend/src/main/java/com/deskhub/service/BookingService.java`
- `deskhub-booking/backend/src/test/java/com/deskhub/service/BookingServiceTest.java`
- `deskhub-booking/backend/src/test/java/com/deskhub/controller/ReportControllerTest.java` (tạo mới)
- `deskhub-booking/frontend/src/api/bookingsApi.js`
- `deskhub-booking/frontend/src/App.jsx`

---

## 4. Danh sách Task theo thứ tự
1. **Task 1 — Viết test (TDD RED) cho báo cáo tháng:**
   - Test validate tham số (`400` khi thiếu hoặc ngoài miền `year` `2000..2100`, `month` `1..12`), tổng hợp đúng số đơn và doanh thu theo `OPEN`, `QUIET`, `PRIVATE`, loại trừ `CANCELLED` khỏi doanh thu.
2. **Task 2 — Triển khai logic tổng hợp & `ReportController`:**
   - Thêm `getMonthlyReport(...)` trong `BookingService` và `GET /api/reports/monthly` trong `ReportController`.
3. **Task 3 — Cập nhật Frontend:**
   - Thêm `fetchMonthlyReport(year, month)` vào `bookingsApi.js`.
   - Thêm card **Báo cáo tháng** trên `App.jsx` hiển thị tổng doanh thu, số đơn theo trạng thái và bảng chi tiết theo `OPEN`, `QUIET`, `PRIVATE` (định dạng `VND`).

---

## 5. Cách kiểm chứng
```powershell
cd deskhub-booking\backend; .\gradlew.bat test --rerun-tasks
cd ..\frontend; npm run build
```

---

## 6. Test case
- **Thành công:**
  - `GET /api/reports/monthly?year=2026&month=11` → `200`, khớp 4 đơn `COMPLETED` (`#13, #14, #15, #22`) và 1 đơn `CANCELLED` (`#18` vào `cancelledCount`, không cộng doanh thu).
- **Thất bại:**
  - `GET /api/reports/monthly?year=2026&month=13` → `400`.
  - `GET /api/reports/monthly?year=2026` → `400`.

---

## 7. Điều kiện hoàn thành
- [ ] Backend unit/controller test và `npm run build` pass.
- [ ] UI báo cáo hiển thị đầy đủ tiếng Việt, định dạng tiền `VND`, báo lỗi `400` rõ ràng khi tham số không hợp lệ.
