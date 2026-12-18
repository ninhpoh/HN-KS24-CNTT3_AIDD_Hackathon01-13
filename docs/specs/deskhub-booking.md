# Đặc tả hệ thống DeskHub Booking (Hackathon 01 – Đề số 13)

Tài liệu này đặc tả đầy đủ yêu cầu nghiệp vụ, thiết kế API, cấu trúc dữ liệu, trường hợp biên/lỗi và quyết định thiết kế cho hệ thống **DeskHub Booking** theo đề thi Hackathon 01 – Đề số 13 và quy ước tại [AGENTS.md](../../AGENTS.md).

---

## 1. Mục tiêu và phạm vi

### 1.1. Mục tiêu
Hoàn thiện hệ thống quản lý thuê chỗ ngồi co-working **DeskHub Booking** trên nền tảng hiện có (Java 17 + Spring Boot 3.3.5, MySQL, React 18 + Vite 5), đáp ứng đầy đủ 3 nhóm nghiệp vụ trọng tâm:
- **Mục 4.1:** Tìm kiếm tên khách chuẩn hóa, lọc theo loại khu (`zoneType`), và nghiệp vụ Check-in đơn đặt chỗ.
- **Mục 4.2:** Gia hạn đơn thuê chỗ theo bậc giá, kiểm soát hạn mức ngày giữ chỗ và số lần gia hạn, lưu lịch sử gia hạn (`extension_logs`) và xem chi tiết đơn.
- **Mục 4.3:** Trả chỗ (Check-out) kèm tính phạt quá hạn/mất thẻ, đối trừ tiền cọc, và Báo cáo doanh thu/hoạt động theo tháng.

### 1.2. Phạm vi & Phân loại hiện trạng chức năng

| Nhóm | Chức năng | Trạng thái | Ghi chú |
|---|---|---|---|
| Hệ thống | `GET /api/health` (trả `ok`, `today` từ `DESKHUB_TODAY`) | **Đã có** | Giữ nguyên hành vi |
| Khu vực | `GET /api/zones` (danh sách khu theo `id` tăng dần) | **Đã có** | Giữ nguyên hành vi |
| Tạo đơn | `POST /api/bookings` (tạo đơn `RESERVED`, kiểm tra ngày & `isZoneFull`) | **Đã có** | Giữ nguyên hành vi; đồng bộ thông báo lỗi tiếng Việt |
| Danh sách & Lọc | `GET /api/bookings?status=&q=` | **Cần sửa** | Sửa `q` (trim + không phân biệt hoa/thường); bổ sung tham số `zoneType`; cập nhật UI |
| Check-in | `POST /api/bookings/{id}/checkin` + nút thao tác UI | **Cần xây mới** | Chuyển `RESERVED` → `ACTIVE` trong khoảng `[startDate, endDate]` |
| Chi tiết & Lịch sử | `GET /api/bookings/{id}` + modal/panel chi tiết trên UI | **Cần xây mới** | Trả thông tin đơn + danh sách `extension_logs` |
| Gia hạn | `POST /api/bookings/{id}/extend` + bảng `extension_logs` + UI | **Cần xây mới** | Kiểm tra hợp lệ, hạn mức 20 ngày, tối đa 3 lần, hết chỗ, tính phí bậc |
| Trả chỗ | `POST /api/bookings/{id}/checkout` + UI trả chỗ | **Cần xây mới** | Tính phạt quá hạn (trần 3 ngày), phí mất thẻ, đối trừ cọc, `COMPLETED` |
| Báo cáo tháng | `GET /api/reports/monthly?year=&month=` + UI báo cáo | **Cần xây mới** | Kiểm tra tham số, tổng hợp số đơn và doanh thu theo tháng |

### 1.3. Ràng buộc chung
- Ngày hiện tại (`TODAY`) **bắt buộc** lấy từ `DESKHUB_TODAY` thông qua `BookingService.getToday()` (mặc định `2026-12-15`). Không dùng `LocalDate.now()`, `new Date()`, `Date.now()`.
- Giao diện và thông báo lỗi (Backend & Frontend) dùng **tiếng Việt**.
- Tên class, method, biến, file, endpoint, bảng/cột DB mới dùng **tiếng Anh**.
- Không sửa `.env` và `sample-agent.diff`.

---

## 2. Quy tắc nghiệp vụ

### 2.1. Mục 4.1 — Tìm kiếm, lọc loại khu và Check-in

1. **Tìm kiếm tên khách (`q`) và lọc (`status`, `zoneType`):**
   - Tham số `q`: thực hiện `trim()` khoảng trắng hai đầu và so khớp **không phân biệt hoa/thường** (`contains` trên `customerName` đã chuẩn hóa `Locale.ROOT`). Nếu `q` rỗng hoặc toàn khoảng trắng thì bỏ qua lọc theo tên.
   - Tham số `status`: nếu có giá trị khác rỗng, phải thuộc enum `BookingStatus` (`RESERVED`, `ACTIVE`, `COMPLETED`, `CANCELLED`); sai trả `400`.
   - Tham số `zoneType`: nếu có giá trị khác rỗng, phải thuộc enum `ZoneType` (`OPEN`, `QUIET`, `PRIVATE`); sai trả `400`.
   - Có thể kết hợp đồng thời `status`, `zoneType` và `q`.

2. **Check-in (`POST /api/bookings/{id}/checkin`):**
   - Đơn phải tồn tại trong DB (không tồn tại -> `404`).
   - Trạng thái hiện tại của đơn bắt buộc là `RESERVED` (khác `RESERVED` -> `409`).
   - Ngày hiện tại `TODAY` phải nằm trong khoảng thuê: `startDate <= TODAY <= endDate` (nếu `TODAY < startDate` hoặc `TODAY > endDate` -> `409`).
   - Khi hợp lệ: chuyển `status` sang `ACTIVE` và lưu DB.

### 2.2. Mục 4.2 — Gia hạn và lịch sử gia hạn

1. **Kiểm tra đầu vào `extraDays`:**
   - Bắt buộc là **số nguyên JSON** trong khoảng `1` đến `10` (`1 <= extraDays <= 10`).
   - Từ chối số thập phân (vd `2.5`), chuỗi (vd `"3"`), `null`, `<= 0` hoặc `> 10` -> trả `400`.

2. **Điều kiện trạng thái và thời hạn đơn:**
   - Đơn phải tồn tại -> không tồn tại trả `404`.
   - Trạng thái phải là `RESERVED` hoặc `ACTIVE` (`COMPLETED` hoặc `CANCELLED` -> `409`).
   - Đơn chưa quá hạn tại thời điểm gia hạn: `endDate >= TODAY` (nếu `endDate < TODAY` -> `409`, yêu cầu trả chỗ thay vì gia hạn).
   - Số lần đã gia hạn chưa đạt trần: `extensionCount < 3` (nếu `>= 3` -> `409`).

3. **Hạn mức tổng số ngày khách đang giữ (tối đa 20 ngày):**
   - Xác định tất cả các đơn của cùng khách hàng (so sánh `customerName` sau khi `trim()` và không phân biệt hoa/thường) có trạng thái `RESERVED` hoặc `ACTIVE`.
   - **Không** tính các đơn `CANCELLED` hoặc `COMPLETED`.
   - **Không** đếm trùng đơn hiện tại đang gia hạn.
   - Công thức:
     $$\text{totalHeldDays} = \sum_{\text{other} \neq \text{current}} \text{lengthOf}(\text{other.startDate}, \text{other.endDate}) + \text{lengthOf}(\text{current.startDate}, \text{newEndDate})$$
     với $\text{lengthOf}(s, e) = (e - s) + 1$ ngày và $\text{newEndDate} = \text{oldEndDate} + \text{extraDays}$.
   - Nếu `totalHeldDays > 20` -> trả `409`.

4. **Kiểm tra còn chỗ trong khu khi gia hạn:**
   - Phải kiểm tra tất cả các ngày được thêm vào $[\text{oldEndDate} + 1, \text{newEndDate}]$ (chi tiết tại Mục 5). Nếu có ít nhất 1 ngày đạt đủ `seatCount` -> trả `409`.

5. **Tính phí gia hạn (không mutate entity `Zone`):**
   - `5` ngày thêm đầu tiên (`1..min(extraDays, 5)`): tính `100%` `zone.dailyRate` mỗi ngày.
   - Từ ngày thêm thứ `6` trở đi (`6..extraDays`): tính `70%` `zone.dailyRate` mỗi ngày (`Math.round(dailyRate * 0.7)`).
   - Cộng dồn:
     - `booking.endDate = newEndDate`
     - `booking.extensionCount = booking.extensionCount + 1`
     - `booking.extensionFee = booking.extensionFee + fee`
   - **Tuyệt đối không** gọi `zone.setDailyRate(...)` trong quá trình tính toán.

6. **Ghi lịch sử gia hạn (`extension_logs`) & Xem chi tiết:**
   - Trong cùng transaction `@Transactional`, lưu 1 bản ghi vào `extension_logs` gồm: `bookingId`, `oldEndDate`, `newEndDate`, `extraDays`, `fee`, `createdAt = TODAY`.
   - `GET /api/bookings/{id}` trả về thông tin đơn và danh sách lịch sử gia hạn sắp theo thứ tự thời gian/ID tăng dần.

### 2.3. Mục 4.3 — Trả chỗ (Check-out) và Báo cáo tháng

1. **Trả chỗ (`POST /api/bookings/{id}/checkout`):**
   - Đơn phải tồn tại -> `404`.
   - Trạng thái hiện tại bắt buộc là `ACTIVE` (`RESERVED` chưa check-in, `COMPLETED`, `CANCELLED` -> `409`).
   - Request body bắt buộc có trường boolean `cardReturned` (`true` hoặc `false`). Nếu thiếu body, thiếu `cardReturned`, hoặc `cardReturned` không phải kiểu boolean -> `400`.
   - **Phạt quá hạn (`overstayFee`):**
     - Số ngày quá hạn: $\text{overstayDays} = \max(0, \text{TODAY} - \text{endDate})$.
     - Trần tối đa `3` ngày: $\text{chargeableDays} = \min(\text{overstayDays}, 3)$.
     - $\text{overstayFee} = \text{chargeableDays} \times \text{zone.dailyRate}$.
     - Trường hợp trả chỗ sớm ($\text{TODAY} < \text{endDate}$): $\text{overstayFee} = 0$, giữ nguyên `bookingFee` và `extensionFee` (không hoàn tiền thuê các ngày chưa sử dụng).
   - **Phí mất thẻ (`cardFee`):**
     - Nếu `cardReturned == false`: `cardFee = 200000` (200.000 VND).
     - Nếu `cardReturned == true`: `cardFee = 0`.
   - **Đối trừ tiền cọc (`deposit`):**
     - $\text{totalPenalty} = \text{overstayFee} + \text{cardFee}$.
     - Nếu $\text{deposit} \ge \text{totalPenalty}$: `refundAmount = deposit - totalPenalty`, `extraCharge = 0`.
     - Nếu $\text{deposit} < \text{totalPenalty}$: `refundAmount = 0`, `extraCharge = totalPenalty - deposit`.
   - Cập nhật đơn: `status = COMPLETED`, `checkoutDate = TODAY`, lưu `overstayFee`, `cardFee`, `refundAmount`, `extraCharge`.

2. **Báo cáo tháng (`GET /api/reports/monthly`):**
   - Nhận query params `year` (số nguyên `2000..2100`) và `month` (số nguyên `1..12`). Thiếu hoặc sai định dạng/miền giá trị -> `400`.
   - Tổng hợp dữ liệu tháng `(year, month)`:
     - Các đơn hoạt động (không tính `CANCELLED`) có `startDate` trong tháng: đếm `totalBookings` (và phân rã `reservedCount`, `activeCount`, `completedCount`), tính tổng `totalBookingFee`, `totalExtensionFee`.
     - Các đơn `CANCELLED` có `startDate` trong tháng: đếm riêng `cancelledCount` (không cộng doanh thu).
     - Các đơn `COMPLETED` có `checkoutDate` trong tháng: tính tổng `totalOverstayFee`, `totalCardFee`, `totalRefundAmount`, `totalExtraCharge`.
     - `totalRevenue = totalBookingFee + totalExtensionFee + totalOverstayFee + totalCardFee`.
     - Thống kê chi tiết theo từng loại khu (`OPEN`, `QUIET`, `PRIVATE`) gồm số đơn và doanh thu.

---

## 3. API và dữ liệu

### 3.1. Cấu trúc Database

- **Bảng hiện có:** `zones`, `bookings` (giữ nguyên schema trong [init.sql](../../deskhub-booking/database/init.sql)).
- **Bảng mới `extension_logs`:**

| Cột | Kiểu SQL | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | `BIGINT` | `AUTO_INCREMENT PRIMARY KEY` | Khóa chính |
| `booking_id` | `BIGINT` | `NOT NULL`, FK → `bookings(id)` | Mã đơn thuê |
| `old_end_date` | `DATE` | `NOT NULL` | Ngày kết thúc trước khi gia hạn |
| `new_end_date` | `DATE` | `NOT NULL` | Ngày kết thúc sau khi gia hạn |
| `extra_days` | `INT` | `NOT NULL` | Số ngày gia hạn thêm (`1..10`) |
| `fee` | `INT` | `NOT NULL` | Phí phát sinh của lần gia hạn này |
| `created_at` | `DATE` | `NOT NULL` | Ngày thực hiện (`TODAY`) |

### 3.2. Danh sách API Endpoints

| Method & Path | Trạng thái | Query / Body | Response thành công |
|---|---|---|---|
| `GET /api/health` | Đã có | — | `200`: `{ "ok": true, "today": "YYYY-MM-DD" }` |
| `GET /api/zones` | Đã có | — | `200`: `{ "zones": [...] }` |
| `GET /api/bookings` | Cần sửa | `?status=&zoneType=&q=` | `200`: `{ "bookings": [...] }` |
| `POST /api/bookings` | Đã có | `{ zoneId, customerName, startDate, endDate }` | `201`: `{ "booking": {...} }` |
| `GET /api/bookings/{id}` | Cần xây mới | Path `id` | `200`: `{ "booking": {...}, "history": [...] }` |
| `POST /api/bookings/{id}/checkin` | Cần xây mới | Path `id` | `200`: `{ "booking": {...} }` |
| `POST /api/bookings/{id}/extend` | Cần xây mới | `{ "extraDays": 3 }` | `200`: `{ "booking": {...}, "fee": ..., "history": [...] }` |
| `POST /api/bookings/{id}/checkout` | Cần xây mới | `{ "cardReturned": true }` | `200`: `{ "booking": {...} }` |
| `GET /api/reports/monthly` | Cần xây mới | `?year=2026&month=12` | `200`: `{ "year": ..., "month": ..., ... }` |

Mọi lỗi nghiệp vụ/validation trả JSON thống nhất `{ "error": "<Thông báo tiếng Việt>" }` kèm HTTP status `400`, `404`, hoặc `409`.

---

## 4. Các trường hợp biên và lỗi

| Nhóm | Tình huống kiểm tra | HTTP Status | Kết quả mong đợi |
|---|---|---|---|
| Tìm kiếm & lọc | `q=bui` hoặc `q="  bui  "` | `200` | Trả về các đơn có tên khách chứa `bui` (không phân biệt hoa/thường) |
| Tìm kiếm & lọc | `zoneType=INVALID` hoặc `status=INVALID` | `400` | Báo lỗi tham số lọc không hợp lệ (tiếng Việt) |
| Check-in | Đơn không tồn tại | `404` | Báo lỗi không tìm thấy đơn |
| Check-in | Đơn ở trạng thái `ACTIVE`/`COMPLETED`/`CANCELLED` | `409` | Từ chối check-in |
| Check-in | `TODAY < startDate` hoặc `TODAY > endDate` | `409` | Từ chối check-in ngoài thời gian thuê |
| Gia hạn | `extraDays` là `0`, `11`, `2.5`, `"3"`, hoặc thiếu | `400` | Từ chối, chỉ nhận số nguyên `1..10` |
| Gia hạn | Đơn `COMPLETED`/`CANCELLED` hoặc `endDate < TODAY` | `409` | Từ chối gia hạn |
| Gia hạn | `extensionCount >= 3` (lần thứ 4) | `409` | Từ chối vì vượt tối đa 3 lần |
| Gia hạn | Tổng ngày `RESERVED`/`ACTIVE` của khách > `20` | `409` | Từ chối vì vượt hạn mức 20 ngày |
| Gia hạn | Khách có đơn `CANCELLED` trước đó | `200` | Đơn `CANCELLED` không bị tính vào hạn mức 20 ngày |
| Gia hạn | `extraDays` từ `6..10` | `200` | 5 ngày đầu `100%`, ngày 6+ `70%`; `zone.dailyRate` trong DB không đổi |
| Trả chỗ | Thiếu `cardReturned` hoặc sai kiểu (vd `"true"`) | `400` | Báo lỗi bắt buộc nhập trạng thái trả thẻ |
| Trả chỗ | Đơn `RESERVED` (chưa check-in) hoặc `COMPLETED`/`CANCELLED` | `409` | Chỉ cho phép trả chỗ đơn `ACTIVE` |
| Trả chỗ | Quá hạn `1..3` ngày | `200` | `overstayFee = days * dailyRate`, đối trừ cọc |
| Trả chỗ | Quá hạn `>= 4` ngày | `200` | Chạm trần `3 * dailyRate`, đối trừ cọc (có thể phát sinh `extraCharge`) |
| Trả chỗ | Mất thẻ (`cardReturned: false`) | `200` | `cardFee = 200000`, đối trừ cọc |
| Báo cáo tháng | Thiếu `year`/`month`, `month=0`, `month=13`, `month=abc` | `400` | Báo lỗi tham số tháng/năm không hợp lệ |

---

## 5. Quy tắc tự quyết về gia hạn khi hết chỗ (Mục 4.3)

### 5.1. Câu hỏi đặt ra
Khi khách hàng yêu cầu gia hạn một đơn `RESERVED` hoặc `ACTIVE` thêm `extraDays` ngày (từ `oldEndDate + 1` đến `newEndDate`), nếu khu vực (`Zone`) của đơn đó **đã hết chỗ** trong khoảng thời gian mới thì hệ thống phải xử lý như thế nào?

### 5.2. Quyết định đã chốt
- **Không cho phép gia hạn** nếu bất kỳ ngày nào trong khoảng được thêm vào (`[oldEndDate + 1, newEndDate]`) đã đạt đủ `seatCount` (tính trên các đơn `RESERVED` và `ACTIVE` khác của cùng `zone`).
- **Phải kiểm tra tất cả các ngày được thêm vào** từ `oldEndDate + 1` đến `newEndDate`.
- Nếu có **ít nhất một ngày hết chỗ**, trả về **HTTP `409` (Conflict)** với thông báo lỗi tiếng Việt.
- Khi bị từ chối, **không cập nhật đơn** (`endDate`, `extensionCount`, `extensionFee` giữ nguyên) và **không ghi bản ghi vào `extension_logs`**.
- Nếu **tất cả các ngày được thêm vào đều còn chỗ**, cho phép gia hạn bình thường.

### 5.3. Lý do
- Đảm bảo tính nhất quán sức chứa vật lý của từng khu (`usedSeats <= seatCount` trên mọi ngày), tránh tình trạng bán vượt chỗ (overbooking) khi một đơn gia hạn đè lên lịch của đơn `RESERVED` đã đặt sẵn cho những ngày kế tiếp (ví dụ với `Private Booth` chỉ có `seatCount = 1`).
- Chỉ kiểm tra khoảng `[oldEndDate + 1, newEndDate]` (không đếm xung đột trên khoảng cũ `[startDate, oldEndDate]`, vì chính đơn hiện tại đã chiếm chỗ trong khoảng cũ).

### 5.4. Ca kiểm thử dự kiến (với dữ liệu mẫu `DESKHUB_TODAY = 2026-12-15`)
1. **Ca từ chối (HTTP `409`):**
   - Trong `init.sql`, khu `5` (`Private Booth 1`, `seatCount = 1`) có:
     - Đơn `#3` (`Pham Gia Huy`, `ACTIVE`, `2026-12-10` → `2026-12-16`)
     - Đơn `#4` (`Le Thu Ha`, `RESERVED`, `2026-12-18` → `2026-12-22`)
   - Thao tác: Gia hạn đơn `#3` thêm `extraDays = 2` (khoảng thêm: `2026-12-17` → `2026-12-18`).
   - Kết quả: Ngày `2026-12-17` còn trống (`0/1`), nhưng ngày `2026-12-18` đã có đơn `#4` chiếm đủ `1/1` chỗ → Hệ thống trả HTTP `409`, đơn `#3` giữ nguyên `endDate = 2026-12-16`, `extensionCount = 0`, không thêm bản ghi vào `extension_logs`.
2. **Ca thành công (HTTP `200`):**
   - Thao tác: Gia hạn đơn `#3` thêm `extraDays = 1` (khoảng thêm chỉ có `2026-12-17`).
   - Kết quả: Ngày `2026-12-17` còn chỗ (`0/1`) → Gia hạn thành công, `endDate = 2026-12-17`, `extensionCount = 1`, `extensionFee = 300000`, ghi 1 bản ghi vào `extension_logs`.
