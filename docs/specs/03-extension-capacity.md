# Đặc tả 03: Kiểm tra sức chứa khu vực khi gia hạn (Mục 4.3 – Tự quyết)

> **Tài liệu tham chiếu:** [AGENTS.md](../../AGENTS.md), [deskhub-booking.md](./deskhub-booking.md), [02-booking-extension.md](./02-booking-extension.md)

---

## 1. Mục tiêu
Đảm bảo tính nhất quán sức chứa vật lý (`usedSeats <= seatCount`) của từng khu vực (`Zone`) khi một đơn đặt chỗ được gia hạn thêm ngày, ngăn chặn tình trạng bán vượt chỗ (overbooking).

---

## 2. Phạm vi
- Áp dụng cho nghiệp vụ gia hạn đơn tại `BookingService.extendBooking(Long bookingId, Integer extraDays)` (`POST /api/bookings/{id}/extend`).
- Kiểm tra trên tập đơn giữ chỗ (`RESERVED`, `ACTIVE`) cùng `zone` trong khoảng ngày được thêm vào.

---

## 3. Quy tắc nghiệp vụ
1. Khi gia hạn đơn hiện tại từ `oldEndDate` thành `newEndDate = oldEndDate + extraDays`:
   - Khoảng ngày cần kiểm tra là `[oldEndDate + 1, newEndDate]`.
   - **Không** kiểm tra lại khoảng cũ `[startDate, oldEndDate]` vì đơn hiện tại đã chiếm chỗ trong khoảng đó.
2. Với mỗi ngày `d` trong `[oldEndDate + 1, newEndDate]`:
   - Đếm số đơn **khác** đơn hiện tại (`other.id != booking.id`) thuộc cùng `zone.id` có trạng thái `RESERVED` hoặc `ACTIVE` và thỏa `other.startDate <= d <= other.endDate`.
   - Nếu `usedSeats >= zone.seatCount` ở **bất kỳ** ngày nào trong khoảng `[oldEndDate + 1, newEndDate]`:
     - **Từ chối gia hạn** với HTTP `409 Conflict` và thông báo tiếng Việt (vd: `"Khu vực đã hết chỗ trong khoảng ngày gia hạn"`).
     - **Không** cập nhật `endDate`, `extensionCount`, `extensionFee` của đơn.
     - **Không** ghi bản ghi mới vào `extension_logs`.
3. Nếu **tất cả** các ngày trong `[oldEndDate + 1, newEndDate]` đều còn chỗ (`usedSeats < zone.seatCount`), cho phép gia hạn bình thường.

---

## 4. Input / Output
- **Input:** `booking` hiện tại (`zone`, `oldEndDate`, `id`) và `newEndDate = oldEndDate + extraDays`.
- **Output khi hết chỗ:** HTTP `409` với JSON:
  ```json
  { "error": "Khu vực đã hết chỗ trong khoảng ngày gia hạn" }
  ```
- **Output khi còn chỗ:** Cho phép bước tính phí và lưu DB của [02-booking-extension.md](./02-booking-extension.md) tiếp tục thực hiện.

---

## 5. Validation
- Việc kiểm tra sức chứa thực hiện sau khi đã xác thực `extraDays` (`400`), đơn tồn tại (`404`), trạng thái/thời hạn/số lần gia hạn/hạn mức 20 ngày.
- Thao tác kiểm tra + cập nhật đơn + ghi `extension_logs` nằm trong cùng `@Transactional`.

---

## 6. Trường hợp thành công
Với dữ liệu mẫu `init.sql` (`DESKHUB_TODAY = 2026-12-15`):
- Khu `5` (`Private Booth 1`, `seatCount = 1`) có:
  - Đơn `#3` (`Pham Gia Huy`, `ACTIVE`, `2026-12-10` → `2026-12-16`)
  - Đơn `#4` (`Le Thu Ha`, `RESERVED`, `2026-12-18` → `2026-12-22`)
- **Ca thành công:** Gia hạn đơn `#3` thêm `extraDays = 1` (khoảng thêm chỉ có `2026-12-17`).
  - Ngày `2026-12-17` có `0/1` chỗ bị chiếm → Còn chỗ.
  - Kết quả: HTTP `200`, `endDate = 2026-12-17`, `extensionCount = 1`, `extensionFee = 300000`, ghi 1 dòng vào `extension_logs`.

---

## 7. Trường hợp thất bại
Với dữ liệu mẫu `init.sql` (`DESKHUB_TODAY = 2026-12-15`):
- **Ca từ chối (HTTP `409`):** Gia hạn đơn `#3` thêm `extraDays = 2` (khoảng thêm: `2026-12-17` → `2026-12-18`).
  - Ngày `2026-12-17` còn trống (`0/1`), nhưng ngày `2026-12-18` đã bị đơn `#4` chiếm đủ `1/1` chỗ.
  - Kết quả: HTTP `409`, JSON `{ "error": "..." }` tiếng Việt; đơn `#3` giữ nguyên `endDate = 2026-12-16`, `extensionCount = 0`, `extensionFee = 0`; không có bản ghi mới trong `extension_logs`.

---

## 8. Acceptance Criteria
- [ ] Gia hạn bị chặn (`409`) nếu ít nhất 1 ngày trong `[oldEndDate + 1, newEndDate]` đạt đủ `seatCount`.
- [ ] Khi bị từ chối `409`, bảng `bookings` và `extension_logs` không bị thay đổi dữ liệu.
- [ ] Ca gia hạn `#3` thêm `2` ngày trả `409`, ca gia hạn `#3` thêm `1` ngày trả `200`.
