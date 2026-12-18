# Kế hoạch 03: Backend Gia hạn, Sức chứa & Lịch sử gia hạn

> **Phụ thuộc:** [02-extension-database.md](./02-extension-database.md)

---

## 1. Mục tiêu
Triển khai API `POST /api/bookings/{id}/extend` và `GET /api/bookings/{id}` ở Backend, bao gồm validation `extraDays`, hạn mức 3 lần / 20 ngày, tính phí bậc 100%/70% (không mutate `Zone`), kiểm tra sức chứa `[oldEndDate + 1, newEndDate]`, và ghi nhận `extension_logs`.

---

## 2. Specification liên quan
- [AGENTS.md](../../AGENTS.md)
- [02-booking-extension.md](../specs/02-booking-extension.md)
- [03-extension-capacity.md](../specs/03-extension-capacity.md)

---

## 3. File dự kiến thay đổi
- `deskhub-booking/backend/src/main/java/com/deskhub/dto/ExtendBookingRequest.java` (tạo mới)
- `deskhub-booking/backend/src/main/java/com/deskhub/service/BookingService.java`
- `deskhub-booking/backend/src/main/java/com/deskhub/controller/BookingController.java`
- `deskhub-booking/backend/src/test/java/com/deskhub/service/BookingServiceTest.java`
- `deskhub-booking/backend/src/test/java/com/deskhub/controller/BookingControllerTest.java`

---

## 4. Danh sách Task theo thứ tự
1. **Task 1 — Tạo `ExtendBookingRequest`:**
   - Giữ `extraDays` bằng `JsonNode`, chỉ trích xuất `Integer` khi `isIntegralNumber() && canConvertToInt()` (từ chối `2.5`, `"3"`, `null`).
2. **Task 2 — Viết unit test (TDD RED) cho gia hạn & sức chứa:**
   - Test các ca: `extraDays` sai kiểu/ngoài `1..10` (`400`), không tìm thấy (`404`), sai trạng thái (`409`), quá hạn (`409`), vượt 3 lần (`409`), vượt 20 ngày (`409`), không tính đơn `CANCELLED` vào 20 ngày (`200`), hết chỗ trong `[oldEndDate + 1, newEndDate]` (`409`, không lưu log), tính phí `1..5` ngày và `>= 6` ngày (không mutate `Zone.dailyRate`).
3. **Task 3 — Triển khai `@Transactional extendBooking(...)` trong `BookingService`:**
   - Kiểm tra lần lượt: `extraDays` (`400`), tìm đơn (`404`), `RESERVED`/`ACTIVE` (`409`), `endDate >= getToday()` (`409`), `extensionCount < 3` (`409`), tổng ngày `RESERVED`/`ACTIVE` của khách `<= 20` (`409`), sức chứa từng ngày `[oldEndDate + 1, newEndDate]` loại trừ đơn hiện tại (`409`).
   - Tính phí bằng biến cục bộ `int dailyRate = zone.getDailyRate()` (5 ngày đầu `100%`, ngày 6+ `Math.round(dailyRate * 0.7)`).
   - Cập nhật `Booking` và lưu `ExtensionLog` với `createdAt = getToday()`.
4. **Task 4 — Triển khai `getBookingDetail(Long id)` & Controller endpoints:**
   - `POST /api/bookings/{id}/extend` trả `{ booking, fee, history }`.
   - `GET /api/bookings/{id}` trả `{ booking, history }` (`404` nếu không tồn tại).

---

## 5. Cách kiểm chứng
```powershell
cd deskhub-booking\backend
.\gradlew.bat test --rerun-tasks
```
Khi chạy với MySQL thật: gọi `curl.exe` cho các ca bên dưới và kiểm tra bảng `zones` có `daily_rate` không đổi.

---

## 6. Test case
- **Thành công:**
  - `POST /api/bookings/3/extend` với `{"extraDays": 1}` → `200`, `fee = 300000`, `endDate = 2026-12-17`.
  - `GET /api/bookings/3` → `200`, `history` có 1 bản ghi.
  - Đơn đủ điều kiện gia hạn `7` ngày → `5 * rate + 2 * round(0.7 * rate)`, `zones.daily_rate` giữ nguyên.
- **Thất bại:**
  - `{"extraDays": 2.5}`, `{"extraDays": "3"}`, `{"extraDays": 0}`, `{"extraDays": 11}` → `400`.
  - `POST /api/bookings/3/extend` với `{"extraDays": 2}` (đụng đơn `#4` ngày `2026-12-18` ở `Private Booth 1`) → `409`, không ghi `extension_logs`.
  - `POST /api/bookings/9/extend` (`extensionCount = 3`) → `409`.
  - `POST /api/bookings/5/extend` (`endDate < TODAY`) → `409`.

---

## 7. Điều kiện hoàn thành
- [ ] Toàn bộ test unit & controller pass (`.\gradlew.bat test`).
- [ ] Không sửa đổi hành vi Nhóm 1 (`GET /api/bookings`, `POST /api/bookings/{id}/checkin`).
- [ ] Tất cả thông báo lỗi trả về bằng tiếng Việt.
