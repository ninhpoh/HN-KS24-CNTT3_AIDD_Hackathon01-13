# Đặc tả 02: Gia hạn đơn thuê chỗ & Lịch sử gia hạn (Mục 4.2)

> **Tài liệu tham chiếu:** [AGENTS.md](../../AGENTS.md), [deskhub-booking.md](./deskhub-booking.md), [03-extension-capacity.md](./03-extension-capacity.md)

---

## 1. Mục tiêu
Xây dựng chức năng gia hạn thời gian thuê chỗ cho các đơn hợp lệ, tính phí gia hạn theo bậc giá, kiểm soát hạn mức số lần gia hạn và tổng số ngày giữ chỗ của từng khách hàng, đồng thời lưu trữ và cung cấp API xem lịch sử gia hạn (`extension_logs`).

---

## 2. Phạm vi
- **Backend:**
  - Bảng mới `extension_logs` (entity `ExtensionLog`, repository `ExtensionLogRepository`).
  - Endpoint `POST /api/bookings/{id}/extend`.
  - Endpoint `GET /api/bookings/{id}` (chi tiết đơn kèm lịch sử gia hạn).
- **Frontend:**
  - Nút **Gia hạn** cho đơn `RESERVED` hoặc `ACTIVE`.
  - Nút **Chi tiết / Lịch sử** hiển thị thông tin đơn và danh sách lịch sử gia hạn.
- **Ngoài phạm vi tài liệu này:** Quy tắc kiểm tra sức chứa/hết chỗ của khu khi gia hạn được đặc tả riêng tại [03-extension-capacity.md](./03-extension-capacity.md).

---

## 3. Quy tắc nghiệp vụ

1. **Điều kiện trạng thái và thời hạn đơn:**
   - Đơn phải tồn tại trong DB (`404` nếu không tồn tại).
   - Trạng thái hiện tại của đơn phải là `RESERVED` hoặc `ACTIVE` (`COMPLETED` hoặc `CANCELLED` → `409`).
   - Đơn chưa quá hạn tại thời điểm gia hạn: `endDate >= TODAY` (với `TODAY` lấy từ `DESKHUB_TODAY` qua `BookingService.getToday()`; nếu `endDate < TODAY` → `409`).
   - Số lần đã gia hạn chưa đạt trần: `extensionCount < 3` (tối đa `3` lần; nếu `>= 3` → `409`).

2. **Hạn mức tổng số ngày mỗi khách (tối đa 20 ngày):**
   - Xác định tất cả các đơn của cùng khách hàng (so sánh `customerName` sau khi `trim()` và không phân biệt hoa/thường) có trạng thái `RESERVED` hoặc `ACTIVE`.
   - **Không** tính các đơn `CANCELLED` hoặc `COMPLETED`.
   - **Không** đếm trùng đơn hiện tại đang gia hạn.
   - Công thức:
     $$\text{totalHeldDays} = \sum_{\text{other} \neq \text{current}} \text{lengthOf}(\text{other.startDate}, \text{other.endDate}) + \text{lengthOf}(\text{current.startDate}, \text{newEndDate})$$
     với $\text{lengthOf}(s, e) = (e - s) + 1$ và $\text{newEndDate} = \text{oldEndDate} + \text{extraDays}$.
   - Nếu `totalHeldDays > 20` → trả `409`.

3. **Kiểm tra sức chứa khu khi gia hạn:**
   - Áp dụng đầy đủ quy tắc tại [03-extension-capacity.md](./03-extension-capacity.md).

4. **Công thức tính phí gia hạn (không mutate `Zone`):**
   - `5` ngày thêm đầu tiên (`1..min(extraDays, 5)`): `100%` `zone.dailyRate` mỗi ngày.
   - Từ ngày thêm thứ `6` trở đi (`6..extraDays`): `70%` `zone.dailyRate` mỗi ngày (`Math.round(dailyRate * 0.7)`).
   - **Tuyệt đối không** gọi `zone.setDailyRate(...)` hoặc làm thay đổi `zones.daily_rate` trong DB.
   - Cập nhật đơn:
     - `booking.endDate = newEndDate`
     - `booking.extensionCount = booking.extensionCount + 1`
     - `booking.extensionFee = booking.extensionFee + fee`

5. **Lịch sử gia hạn (`extension_logs`) & Xem chi tiết:**
   - Trong cùng transaction `@Transactional`, lưu 1 bản ghi vào bảng `extension_logs`:
     - `id`: `BIGINT AUTO_INCREMENT PRIMARY KEY`
     - `booking_id`: `BIGINT NOT NULL`, FK → `bookings(id)`
     - `old_end_date`: `DATE NOT NULL`
     - `new_end_date`: `DATE NOT NULL`
     - `extra_days`: `INT NOT NULL`
     - `fee`: `INT NOT NULL`
     - `created_at`: `DATE NOT NULL` (`TODAY`)
   - `GET /api/bookings/{id}` trả về thông tin đơn và danh sách lịch sử gia hạn sắp theo `id` tăng dần.

---

## 4. Input / Output

### 4.1. `POST /api/bookings/{id}/extend`
- **Path param:** `id` (Long)
- **Request Body (JSON):**
  ```json
  { "extraDays": 3 }
  ```
- **Response `200 OK`:**
  ```json
  {
    "booking": { "...": "..." },
    "fee": 450000,
    "history": [
      {
        "id": 1,
        "bookingId": 10,
        "oldEndDate": "2026-12-20",
        "newEndDate": "2026-12-23",
        "extraDays": 3,
        "fee": 450000,
        "createdAt": "2026-12-15"
      }
    ]
  }
  ```

### 4.2. `GET /api/bookings/{id}`
- **Path param:** `id` (Long)
- **Response `200 OK`:**
  ```json
  {
    "booking": { "...": "..." },
    "history": [ "..." ]
  }
  ```

### 4.3. Response lỗi
- Mọi lỗi trả JSON `{ "error": "<Thông báo tiếng Việt>" }` với HTTP status `400`, `404`, hoặc `409`.

---

## 5. Validation
- `extraDays` bắt buộc phải tồn tại trong JSON body và phải là **số nguyên** (`isIntegralNumber() && canConvertToInt()`) trong đoạn `[1, 10]`.
- Từ chối số thập phân (vd `2.5`), chuỗi (vd `"3"`), `null`, thiếu trường, `<= 0`, hoặc `> 10` → trả `400`.
- Thiếu request body hoặc JSON sai cú pháp → trả `400`.

---

## 6. Trường hợp thành công
1. Gia hạn `1..5` ngày: đơn `#10` (`ACTIVE`, `dailyRate = 100000`, `endDate = 2026-12-20`) gia hạn `2` ngày → `200`, `fee = 200000`, `endDate = 2026-12-22`, `extensionCount = 1`, có 1 bản ghi trong `extension_logs`.
2. Gia hạn `6..10` ngày: đơn đủ điều kiện thêm `7` ngày → `fee = 5 * dailyRate + 2 * Math.round(dailyRate * 0.7)`; `zones.daily_rate` trong DB giữ nguyên.
3. Khách có đơn `CANCELLED` (vd `Ly Hoang Yen`: đơn `#11` `RESERVED` 4 ngày + đơn `#12` `CANCELLED` 12 ngày): đơn `#12` không tính vào hạn mức 20 ngày khi gia hạn đơn `#11`.
4. `GET /api/bookings/10` sau khi gia hạn → `200`, trả thông tin đơn và danh sách `history` theo thứ tự tăng dần.

---

## 7. Trường hợp thất bại
1. `extraDays` là `0`, `11`, `2.5`, `"3"`, `null` hoặc thiếu body → `400`.
2. Đơn không tồn tại (`id = 999`) → `404`.
3. Đơn ở trạng thái `COMPLETED` hoặc `CANCELLED` → `409`.
4. Đơn đã quá hạn (`#5`, `endDate = 2026-12-14 < TODAY`) → `409`.
5. Đơn đã gia hạn 3 lần (`#9`, `extensionCount = 3`) → `409`.
6. Tổng ngày `RESERVED`/`ACTIVE` của khách sau gia hạn `> 20` (vd `Nguyen Minh Anh` có `#1` 5 ngày + `#7` 10 ngày = 15 ngày, gia hạn `#1` thêm `6` ngày thành `21` ngày) → `409`.

---

## 8. Acceptance Criteria
- [ ] Bảng `extension_logs` được tạo đúng cấu trúc và lưu đầy đủ dữ liệu khi gia hạn thành công.
- [ ] `POST /api/bookings/{id}/extend` xử lý đúng toàn bộ validation (`400`), không tìm thấy (`404`), xung đột nghiệp vụ (`409`), và tính phí bậc `100%`/`70%` không mutate `Zone`.
- [ ] `GET /api/bookings/{id}` trả về chi tiết đơn và lịch sử gia hạn đúng thứ tự.
- [ ] Giao diện React cho phép gia hạn và xem chi tiết/lịch sử gia hạn với thông báo tiếng Việt, `npm run build` thành công.
