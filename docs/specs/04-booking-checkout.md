# Đặc tả 04: Trả chỗ (Check-out) và Tính tiền phạt / Hoàn cọc (Mục 4.3)

> **Tài liệu tham chiếu:** [AGENTS.md](../../AGENTS.md), [deskhub-booking.md](./deskhub-booking.md)

---

## 1. Mục tiêu
Xây dựng chức năng trả chỗ (Check-out) cho đơn đang ngồi (`ACTIVE`), tính toán phí phạt quá hạn (tối đa 3 ngày), phí mất thẻ (`200.000 VND`), đối trừ tiền cọc để xác định tiền hoàn lại (`refundAmount`) hoặc thu thêm (`extraCharge`), và chuyển trạng thái đơn sang `COMPLETED`.

---

## 2. Phạm vi
- **Backend:** Endpoint `POST /api/bookings/{id}/checkout` và logic xử lý trong `BookingService`.
- **Frontend:** Nút **Trả chỗ** cho đơn `ACTIVE` kèm lựa chọn `cardReturned` (`Đã trả thẻ` / `Mất thẻ`), hiển thị rõ kết quả hoàn cọc / thu thêm.

---

## 3. Quy tắc nghiệp vụ
1. **Điều kiện trả chỗ:**
   - Đơn phải tồn tại trong DB (`404` nếu không tồn tại).
   - Trạng thái hiện tại của đơn bắt buộc là `ACTIVE` (`RESERVED`, `COMPLETED`, `CANCELLED` → `409`).
2. **Phí phạt quá hạn (`overstayFee`):**
   - Số ngày quá hạn: $\text{overstayDays} = \max(0, \text{TODAY} - \text{endDate})$ (với `TODAY` lấy từ `BookingService.getToday()`).
   - Trần tối đa `3` ngày: $\text{chargeableDays} = \min(\text{overstayDays}, 3)$.
   - $\text{overstayFee} = \text{chargeableDays} \times \text{zone.dailyRate}$.
   - Nếu trả chỗ đúng hạn hoặc sớm ($\text{TODAY} \le \text{endDate}$): `overstayFee = 0`, giữ nguyên `bookingFee` và `extensionFee` (không hoàn tiền thuê ngày chưa dùng).
3. **Phí mất thẻ (`cardFee`):**
   - Nếu `cardReturned == false`: `cardFee = 200000` (`200.000 VND`).
   - Nếu `cardReturned == true`: `cardFee = 0`.
4. **Đối trừ tiền cọc (`deposit`):**
   - $\text{totalPenalty} = \text{overstayFee} + \text{cardFee}$.
   - Nếu $\text{deposit} \ge \text{totalPenalty}$:
     - `refundAmount = deposit - totalPenalty`
     - `extraCharge = 0`
   - Nếu $\text{deposit} < \text{totalPenalty}$:
     - `refundAmount = 0`
     - `extraCharge = totalPenalty - deposit`
5. **Cập nhật trạng thái:**
   - `status = COMPLETED`
   - `checkoutDate = TODAY`
   - Lưu `overstayFee`, `cardFee`, `refundAmount`, `extraCharge`.

---

## 4. Input / Output

### `POST /api/bookings/{id}/checkout`
- **Path param:** `id` (Long)
- **Request Body (JSON):**
  ```json
  { "cardReturned": true }
  ```
- **Response `200 OK`:**
  ```json
  {
    "booking": {
      "id": 5,
      "status": "COMPLETED",
      "overstayFee": 100000,
      "cardFee": 0,
      "refundAmount": 100000,
      "extraCharge": 0,
      "checkoutDate": "2026-12-15"
    }
  }
  ```
- **Response lỗi:** JSON `{ "error": "<Thông báo tiếng Việt>" }` kèm HTTP `400`, `404`, hoặc `409`.

---

## 5. Validation
- Request body bắt buộc phải có và chứa trường `cardReturned` kiểu **boolean** (`true` hoặc `false`).
- Từ chối thiếu body, thiếu `cardReturned`, `cardReturned: null`, hoặc sai kiểu (vd `"true"`, `1`) → trả `400` tiếng Việt (không tự mặc định `true`/`false`).

---

## 6. Trường hợp thành công
Với `DESKHUB_TODAY = 2026-12-15` và dữ liệu mẫu `init.sql`:
1. **Quá hạn 1–3 ngày & trả thẻ:** Đơn `#5` (`ACTIVE`, `endDate = 2026-12-14`, `dailyRate = 100000`, `deposit = 200000`) với `cardReturned = true`:
   - `overstayDays = 1` → `overstayFee = 100000`, `cardFee = 0`, `refundAmount = 100000`, `extraCharge = 0`, `status = COMPLETED`, `checkoutDate = 2026-12-15`.
2. **Quá hạn >= 4 ngày (chạm trần 3 ngày) & mất thẻ:** Đơn `#6` (`ACTIVE`, `endDate = 2026-12-10`, `dailyRate = 180000`, `deposit = 500000`) với `cardReturned = false`:
   - `overstayDays = 5` → `chargeableDays = 3` → `overstayFee = 540000`, `cardFee = 200000`, `totalPenalty = 740000`, `refundAmount = 0`, `extraCharge = 240000`, `status = COMPLETED`.

---

## 7. Trường hợp thất bại
1. Thiếu `cardReturned` (`{}`) hoặc truyền `"true"` → `400`.
2. Đơn không tồn tại (`id = 999`) → `404`.
3. Đơn chưa check-in (`RESERVED`, vd `#1`) hoặc đã `COMPLETED` (`#13`) / `CANCELLED` (`#18`) → `409`.

---

## 8. Acceptance Criteria
- [ ] `POST /api/bookings/{id}/checkout` validate chặt chẽ `cardReturned` boolean (`400`), chặn sai trạng thái (`409`), không tồn tại (`404`).
- [ ] Tính đúng phạt quá hạn trần 3 ngày, phí mất thẻ `200.000 VND`, đối trừ cọc (`refundAmount` / `extraCharge`) và cập nhật `COMPLETED`, `checkoutDate = TODAY`.
- [ ] Giao diện React hỗ trợ chọn trạng thái trả thẻ, bấm **Trả chỗ** và hiển thị kết quả hoàn/thu thêm tiếng Việt.
