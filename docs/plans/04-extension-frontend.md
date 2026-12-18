# Kế hoạch 04: Frontend Gia hạn & Lịch sử gia hạn

> **Phụ thuộc:** [03-extension-backend.md](./03-extension-backend.md)

---

## 1. Mục tiêu
Bổ sung thao tác **Gia hạn** và xem **Chi tiết / Lịch sử gia hạn** trên giao diện React (`App.jsx`, `bookingsApi.js`), hiển thị hoàn toàn bằng tiếng Việt và đồng bộ trạng thái bảng sau khi thao tác.

---

## 2. Specification liên quan
- [AGENTS.md](../../AGENTS.md)
- [02-booking-extension.md](../specs/02-booking-extension.md)

---

## 3. File dự kiến thay đổi
- `deskhub-booking/frontend/src/api/bookingsApi.js`
- `deskhub-booking/frontend/src/App.jsx`
- `deskhub-booking/frontend/src/styles.css` (nếu cần style cho modal/panel chi tiết và nút thao tác)

---

## 4. Danh sách Task theo thứ tự
1. **Task 1 — Cập nhật `bookingsApi.js`:**
   - Thêm `extendBooking(id, extraDays)` gọi `POST /api/bookings/${id}/extend` với `{ extraDays }`.
   - Thêm `fetchBookingDetail(id)` gọi `GET /api/bookings/${id}`.
2. **Task 2 — Thêm thao tác Gia hạn trên `App.jsx`:**
   - Hiển thị nút **Gia hạn** cho các đơn có `status === "RESERVED" || status === "ACTIVE"`.
   - Cho phép nhập số ngày thêm (`1..10`), gửi `extendBooking`, hiển thị banner thành công (kèm phí phát sinh) hoặc lỗi tiếng Việt từ Backend, và gọi `refreshList()`.
3. **Task 3 — Thêm panel/modal Chi tiết & Lịch sử trên `App.jsx`:**
   - Hiển thị nút **Chi tiết** trên mỗi dòng đơn.
   - Khi bấm, gọi `fetchBookingDetail(booking.id)` và hiển thị thông tin đơn cùng bảng lịch sử `extension_logs` (`oldEndDate → newEndDate`, `extraDays`, `fee`, `createdAt`), có nút đóng panel/modal.

---

## 5. Cách kiểm chứng
```powershell
cd deskhub-booking\frontend
npm run build
```
Chạy `npm run dev` kết hợp Backend thật để thao tác trực tiếp trên trình duyệt.

---

## 6. Test case
- **Thành công:**
  - Bấm **Gia hạn** đơn `#10` thêm `2` ngày → banner tiếng Việt báo thành công, `endDate` và `Tiền thuê` cập nhật; bấm **Chi tiết** thấy dòng lịch sử mới.
- **Thất bại:**
  - Nhập `11` hoặc gia hạn đơn `#9` (đã 3 lần) → hiển thị banner lỗi tiếng Việt từ Backend, không làm crash UI.

---

## 7. Điều kiện hoàn thành
- [ ] `npm run build` thành công không lỗi.
- [ ] Không làm hỏng bộ lọc `status`, `zoneType`, `q` và nút `Check-in` của Nhóm 1.
- [ ] Toàn bộ nhãn và thông báo trên UI dùng tiếng Việt.
