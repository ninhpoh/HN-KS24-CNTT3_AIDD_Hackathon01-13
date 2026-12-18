# Đặc tả 05: Báo cáo tháng (Mục 4.3)

> **Tài liệu tham chiếu:** [AGENTS.md](../../AGENTS.md), [deskhub-booking.md](./deskhub-booking.md)

---

## 1. Mục tiêu
Cung cấp API và giao diện xem báo cáo thống kê số đơn và doanh thu theo tháng, phân rã theo từng loại khu (`OPEN`, `QUIET`, `PRIVATE`) và tổng doanh thu toàn hệ thống.

---

## 2. Phạm vi
- **Backend:** `ReportController` (`GET /api/reports/monthly`) và phương thức tổng hợp trong `BookingService`.
- **Frontend:** Card **Báo cáo tháng** trên `App.jsx` và hàm gọi API trong `bookingsApi.js`.

---

## 3. Quy tắc nghiệp vụ

> **Lưu ý điểm cần làm rõ (không tự ý quyết định):**
> - Tài liệu đặc tả gốc [deskhub-booking.md](./deskhub-booking.md) quy định endpoint `GET /api/reports/monthly?year=2026&month=12` (hai tham số `year` và `month`), trong khi yêu cầu chia tách có đề cập định dạng `YYYY-MM` và "lọc bằng `checkoutDate`".
> - Trong đặc tả gốc: đơn hoạt động (`!= CANCELLED`) và đơn `CANCELLED` được lọc theo `startDate` trong tháng, còn `totalOverstayFee`, `totalCardFee`, `totalRefundAmount`, `totalExtraCharge` của đơn `COMPLETED` lọc theo `checkoutDate` trong tháng.
> - Cần giữ nguyên quy tắc của đề thi/đặc tả gốc hoặc xác nhận lại với người ra đề trước khi thay đổi hành vi lọc.

Theo đặc tả gốc tại [deskhub-booking.md](./deskhub-booking.md):
1. **Nhóm đơn không bị huỷ (`status != CANCELLED`) có `startDate` trong tháng:**
   - Đếm `totalBookings` (phân rã `reservedCount`, `activeCount`, `completedCount`).
   - Cộng tổng `totalBookingFee`, `totalExtensionFee`.
2. **Nhóm đơn bị huỷ (`status == CANCELLED`) có `startDate` trong tháng:**
   - Đếm riêng `cancelledCount`, **không** cộng vào doanh thu.
3. **Nhóm đơn đã trả chỗ (`status == COMPLETED`) có `checkoutDate` trong tháng:**
   - Cộng tổng `totalOverstayFee`, `totalCardFee`, `totalRefundAmount`, `totalExtraCharge`.
4. **Tổng doanh thu:**
   $$\text{totalRevenue} = \text{totalBookingFee} + \text{totalExtensionFee} + \text{totalOverstayFee} + \text{totalCardFee}$$
5. **Thống kê theo từng loại khu (`OPEN`, `QUIET`, `PRIVATE`):**
   - Gồm số đơn và doanh thu tương ứng của từng nhóm `ZoneType`.

---

## 4. Input / Output

### `GET /api/reports/monthly`
- **Query params (theo đặc tả gốc):**
  - `year`: số nguyên `2000..2100`
  - `month`: số nguyên `1..12`
  - *(Ghi chú: cần xác nhận thêm nếu yêu cầu hỗ trợ tham số `YYYY-MM`)*
- **Response `200 OK`:**
  ```json
  {
    "year": 2026,
    "month": 11,
    "totalBookings": 4,
    "reservedCount": 0,
    "activeCount": 0,
    "completedCount": 4,
    "cancelledCount": 1,
    "totalBookingFee": 3030000,
    "totalExtensionFee": 360000,
    "totalOverstayFee": 600000,
    "totalCardFee": 200000,
    "totalRefundAmount": 900000,
    "totalExtraCharge": 0,
    "totalRevenue": 4190000,
    "byZoneType": [
      { "zoneType": "OPEN", "bookingCount": 2, "revenue": 1040000 },
      { "zoneType": "QUIET", "bookingCount": 1, "revenue": 750000 },
      { "zoneType": "PRIVATE", "bookingCount": 1, "revenue": 2100000 }
    ]
  }
  ```
- **Response lỗi:** `400` với JSON `{ "error": "<Thông báo tiếng Việt>" }`.

---

## 5. Validation
- `year` bắt buộc là số nguyên trong khoảng `2000..2100`.
- `month` bắt buộc là số nguyên trong khoảng `1..12`.
- Thiếu `year` hoặc `month`, không phải số nguyên (vd `month=abc`), hoặc ngoài miền giá trị (vd `month=0`, `month=13`) → trả `400` tiếng Việt.

---

## 6. Trường hợp thành công
Với dữ liệu mẫu `init.sql`:
- `GET /api/reports/monthly?year=2026&month=11` → `200`:
  - Khớp 4 đơn `COMPLETED` (`#13`, `#14`, `#15`, `#22`) và 1 đơn `CANCELLED` (`#18` vào `cancelledCount`, không cộng doanh thu).
  - Hiển thị đầy đủ số đơn và doanh thu theo 3 nhóm `OPEN`, `QUIET`, `PRIVATE` cùng `totalRevenue`.

---

## 7. Trường hợp thất bại
1. `GET /api/reports/monthly?year=2026` (thiếu `month`) → `400`.
2. `GET /api/reports/monthly?year=2026&month=13` hoặc `month=0` → `400`.
3. `GET /api/reports/monthly?year=2026&month=abc` → `400`.

---

## 8. Acceptance Criteria
- [ ] API kiểm tra hợp lệ tham số tháng/năm (`400` tiếng Việt khi sai/thiếu).
- [ ] Tổng hợp đúng số đơn, doanh thu từng loại khu (`OPEN`, `QUIET`, `PRIVATE`) và tổng doanh thu, không tính đơn `CANCELLED` vào doanh thu.
- [ ] Giao diện React hiển thị form chọn tháng/năm, các chỉ số tổng hợp và bảng theo loại khu bằng tiếng Việt.
