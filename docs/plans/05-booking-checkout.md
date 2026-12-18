# Kế hoạch 05: Trả chỗ (Check-out) — Backend & Frontend

> **Ngữ cảnh:** Có thể triển khai độc lập với luồng Gia hạn nếu chỉ kiểm tra trên đơn `ACTIVE` sẵn có.

---

## 1. Mục tiêu
Triển khai đầy đủ tính năng trả chỗ (Check-out) ở Backend (`POST /api/bookings/{id}/checkout`) và Frontend (nút **Trả chỗ** kèm chọn `cardReturned`), tính đúng phí quá hạn (trần 3 ngày), phí mất thẻ (`200.000 VND`) và đối trừ tiền cọc.

---

## 2. Specification liên quan
- [AGENTS.md](../../AGENTS.md)
- [04-booking-checkout.md](../specs/04-booking-checkout.md)

---

## 3. File dự kiến thay đổi
- `deskhub-booking/backend/src/main/java/com/deskhub/dto/CheckoutBookingRequest.java` (tạo mới)
- `deskhub-booking/backend/src/main/java/com/deskhub/service/BookingService.java`
- `deskhub-booking/backend/src/main/java/com/deskhub/controller/BookingController.java`
- `deskhub-booking/backend/src/test/java/com/deskhub/service/BookingServiceTest.java`
- `deskhub-booking/backend/src/test/java/com/deskhub/controller/BookingControllerTest.java`
- `deskhub-booking/frontend/src/api/bookingsApi.js`
- `deskhub-booking/frontend/src/App.jsx`

---

## 4. Danh sách Task theo thứ tự
1. **Task 1 — Tạo `CheckoutBookingRequest`:**
   - Dùng `JsonNode cardReturned`, chỉ trả `Boolean` khi `cardReturned != null && cardReturned.isBoolean()` (từ chối thiếu trường hoặc `"true"`).
2. **Task 2 — Viết test (TDD RED) cho Check-out:**
   - Test thiếu/sai kiểu `cardReturned` (`400`), không tìm thấy (`404`), chưa check-in `RESERVED` (`409`), quá hạn `1..3` ngày trả thẻ (`200`), quá hạn `>= 4` ngày chạm trần `3` ngày & mất thẻ (`200`, phát sinh `extraCharge`).
3. **Task 3 — Triển khai `checkoutBooking(...)` & Controller:**
   - `POST /api/bookings/{id}/checkout` kiểm tra `cardReturned != null` (`400`), tìm đơn (`404`), `status == ACTIVE` (`409`).
   - Tính `overstayFee`, `cardFee`, `refundAmount`, `extraCharge`, đặt `status = COMPLETED`, `checkoutDate = getToday()`.
4. **Task 4 — Cập nhật Frontend:**
   - Thêm `checkoutBooking(id, cardReturned)` vào `bookingsApi.js`.
   - Thêm nút **Trả chỗ** cho đơn `ACTIVE` trên `App.jsx` (kèm chọn `Đã trả thẻ` / `Mất thẻ`), hiển thị rõ `refundAmount` / `extraCharge` trên banner và reload danh sách.

---

## 5. Cách kiểm chứng
```powershell
cd deskhub-booking\backend; .\gradlew.bat test --rerun-tasks
cd ..\frontend; npm run build
```

---

## 6. Test case
- **Thành công:**
  - Đơn `#5` (`ACTIVE`, `endDate = 2026-12-14`, `dailyRate = 100000`, `deposit = 200000`) với `{"cardReturned": true}` → `200`, `overstayFee = 100000`, `cardFee = 0`, `refundAmount = 100000`, `extraCharge = 0`, `status = COMPLETED`.
  - Đơn `#6` (`ACTIVE`, `endDate = 2026-12-10`, `dailyRate = 180000`, `deposit = 500000`) với `{"cardReturned": false}` → `200`, `overstayFee = 540000`, `cardFee = 200000`, `refundAmount = 0`, `extraCharge = 240000`.
- **Thất bại:**
  - `POST /api/bookings/8/checkout` với `{}` → `400`.
  - `POST /api/bookings/1/checkout` (`RESERVED`) với `{"cardReturned": true}` → `409`.

---

## 7. Điều kiện hoàn thành
- [ ] Backend unit/controller test và `npm run build` pass.
- [ ] Giao diện trả chỗ hoạt động với thông báo tiếng Việt, không ảnh hưởng chức năng cũ.
