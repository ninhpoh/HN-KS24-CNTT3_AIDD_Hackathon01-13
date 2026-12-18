# Kế hoạch triển khai DeskHub Booking (Đề số 13)

> **Dành cho agentic workers:** Sử dụng `superpowers:executing-plans` hoặc `superpowers:subagent-driven-development` để thực thi tuần tự từng bước sau khi kế hoạch được duyệt. Dùng checkbox (`- [ ]`) để theo dõi tiến độ.

**Goal:** Hoàn thiện đầy đủ các chức năng mục 4.1, 4.2 và 4.3 của DeskHub Booking trên nền tảng Java 17 / Spring Boot 3.3.5 + React 18 / Vite 5 + MySQL, giữ nguyên toàn bộ chức năng đang hoạt động.

**Architecture:** Giữ nguyên kiến trúc phân tầng hiện có (`Controller` -> `Service` -> `Repository` -> MySQL) ở Backend và `App.jsx` + `bookingsApi.js` ở Frontend. Bổ sung bảng `extension_logs` qua JPA (`ExtensionLog`), các DTO/endpoint mới trên `BookingController` và `ReportController`, cùng các thao tác/panel tương ứng trên `App.jsx`.

**Tech Stack:** Java 17, Spring Boot 3.3.5 (Spring Web, Spring Data JPA), MySQL (`deskhub_db`), Gradle, React 18, Vite 5.

**Spec:** [docs/specs/deskhub-booking.md](../specs/deskhub-booking.md) và [AGENTS.md](../../AGENTS.md)

## Global Constraints
- Ngôn ngữ giao diện (UI) và thông báo lỗi (Backend & Frontend) là **tiếng Việt**.
- Tên class, method, biến, file, endpoint và đối tượng DB mới dùng **tiếng Anh** (`camelCase` / `PascalCase` / `snake_case`).
- `TODAY` bắt buộc lấy từ `DESKHUB_TODAY` qua `BookingService.getToday()` (mặc định `2026-12-15`); tuyệt đối không dùng `LocalDate.now()`, `new Date()`, `Date.now()`.
- Không hardcode ID, ngày tháng, giá tiền, tiền cọc, phí thẻ hay dữ liệu mẫu trong logic.
- Không phá vỡ các API đang hoạt động (`GET /api/health`, `GET /api/zones`, `GET /api/bookings`, `POST /api/bookings`).
- Không sửa `.env` và `sample-agent.diff`.
- Mọi thay đổi nghiệp vụ phải được kiểm chứng bằng cách chạy thật trên MySQL + Spring Boot + Vite/`npm run build`.

## Review Focus
- `extraDays` gửi dưới dạng số thập phân (`2.5`) hoặc chuỗi (`"3"`) phải bị từ chối với HTTP `400`, không để Jackson tự ép kiểu.
- Phí gia hạn từ ngày thứ 6 (`70% * dailyRate`) tuyệt đối không được gọi `zone.setDailyRate(...)` làm biến đổi dữ liệu bảng `zones` trong DB.
- Hạn mức 20 ngày của khách chỉ đếm `RESERVED` và `ACTIVE` (so sánh tên khách `trim + ignoreCase`), không đếm `CANCELLED`/`COMPLETED` và không đếm trùng đơn hiện tại.
- Gia hạn khi khu hết chỗ phải kiểm tra toàn bộ `[oldEndDate + 1, newEndDate]` trên các đơn `RESERVED`/`ACTIVE` khác; nếu bất kỳ ngày nào đủ `seatCount` thì trả `409` và không ghi `extension_logs`.
- Trả chỗ thiếu `cardReturned` hoặc truyền kiểu chuỗi `"true"` phải bị từ chối `400` (không tự mặc định `false`/`true`).

---

## Danh sách 10 bước triển khai

### Bước 1: Kiểm tra và sửa tìm kiếm khách hàng
- [ ] **File dự kiến thay đổi:**
  - `deskhub-booking/backend/src/main/java/com/deskhub/service/BookingService.java`
  - `deskhub-booking/backend/src/main/java/com/deskhub/exception/GlobalExceptionHandler.java` (nếu cần đồng bộ thông báo lỗi tiếng Việt ở các phần chạm tới)
- **Công việc cụ thể:**
  - Trong `BookingService.listBookings(...)`: chuẩn hóa tham số `keyword` (`q`) bằng `trim().toLowerCase(Locale.ROOT)`.
  - Nếu chuỗi sau `trim()` rỗng thì không lọc; ngược lại so khớp `booking.getCustomerName().toLowerCase(Locale.ROOT).contains(normalizedKeyword)`.
  - Giữ nguyên hành vi lọc `status` hiện có (trả `400` tiếng Việt nếu `status` không hợp lệ).
- **Điều kiện hoàn thành:**
  - Tìm `q=bui` hoặc `q="  bui  "` trả về đúng đơn của `Bui Thanh Mai` (#8, #22) và giữ nguyên kết quả khi `q` rỗng.
- **Test case thành công:**
  - `GET /api/bookings?q=bui` → `200`, trả danh sách gồm đơn `#8` và `#22`.
  - `GET /api/bookings?q=%20%20bui%20%20` → `200`, trả danh sách gồm đơn `#8` và `#22`.
- **Test case thất bại:**
  - `GET /api/bookings?status=INVALID` → `400`, JSON `{ "error": "..." }` tiếng Việt.
- **Lệnh kiểm tra:**
  ```powershell
  Invoke-RestMethod -Uri "http://localhost:8080/api/bookings?q=bui"
  Invoke-RestMethod -Uri "http://localhost:8080/api/bookings?q=%20%20bui%20%20"
  ```

---

### Bước 2: Thêm lọc `zoneType`
- [ ] **File dự kiến thay đổi:**
  - `deskhub-booking/backend/src/main/java/com/deskhub/controller/BookingController.java`
  - `deskhub-booking/backend/src/main/java/com/deskhub/service/BookingService.java`
  - `deskhub-booking/frontend/src/api/bookingsApi.js`
  - `deskhub-booking/frontend/src/App.jsx`
- **Công việc cụ thể:**
  - Backend: thêm `@RequestParam(required = false) String zoneType` vào `BookingController.listBookings(...)` và truyền vào `BookingService.listBookings(status, zoneType, q)`.
  - Trong `BookingService`: parse `ZoneType.valueOf(zoneTypeFilter.trim())`; nếu giá trị khác rỗng mà không hợp lệ thì ném `ApiException(HttpStatus.BAD_REQUEST, "Loại khu không hợp lệ")`. Lọc kết hợp cùng `status` và `q`.
  - Frontend: cập nhật `fetchBookings({ status, zoneType, q })` trong `bookingsApi.js` và thêm dropdown chọn loại khu (`Tất cả loại khu`, `OPEN`, `QUIET`, `PRIVATE`) vào `.filter-row` trong `App.jsx`.
- **Điều kiện hoàn thành:**
  - Lọc được đơn theo `zoneType` đơn lẻ hoặc kết hợp với `status`, `q` trên cả API và UI; tham số sai trả `400` tiếng Việt.
- **Test case thành công:**
  - `GET /api/bookings?zoneType=PRIVATE` → `200`, chỉ trả các đơn thuộc khu `Private Booth 1` / `Private Booth 2`.
  - `GET /api/bookings?zoneType=QUIET&status=ACTIVE` → `200`, chỉ trả đơn `ACTIVE` ở khu `QUIET`.
- **Test case thất bại:**
  - `GET /api/bookings?zoneType=VIP` → `400`, JSON `{ "error": "Loại khu không hợp lệ" }`.
- **Lệnh kiểm tra:**
  ```powershell
  Invoke-RestMethod -Uri "http://localhost:8080/api/bookings?zoneType=PRIVATE"
  curl.exe -i "http://localhost:8080/api/bookings?zoneType=VIP"
  ```

---

### Bước 3: Xây dựng chức năng Check-in
- [ ] **File dự kiến thay đổi:**
  - `deskhub-booking/backend/src/main/java/com/deskhub/controller/BookingController.java`
  - `deskhub-booking/backend/src/main/java/com/deskhub/service/BookingService.java`
  - `deskhub-booking/frontend/src/api/bookingsApi.js`
  - `deskhub-booking/frontend/src/App.jsx`
- **Công việc cụ thể:**
  - Backend: thêm `POST /api/bookings/{id}/checkin` trong `BookingController` gọi `BookingService.checkInBooking(Long bookingId)`.
  - Kiểm tra: đơn tồn tại (`404` nếu không), `status == RESERVED` (`409` nếu khác), `startDate <= getToday() <= endDate` (`409` nếu chưa tới hoặc đã quá ngày). Cập nhật `status = ACTIVE` và lưu DB.
  - Frontend: thêm `checkInBooking(id)` trong `bookingsApi.js`; thêm cột thao tác với nút **Check-in** cho đơn `RESERVED` trên `App.jsx`, hiển thị banner kết quả/lỗi tiếng Việt và reload danh sách.
- **Điều kiện hoàn thành:**
  - Đơn `RESERVED` trong hạn check-in chuyển sang `ACTIVE`; các ca sai trạng thái, sai ngày, không tồn tại đều bị chặn đúng mã HTTP.
- **Test case thành công:**
  - Với `DESKHUB_TODAY=2026-12-15`, `POST /api/bookings/1/checkin` (đơn `#1`: `RESERVED`, `2026-12-15` → `2026-12-19`) → `200`, `booking.status = "ACTIVE"`.
- **Test case thất bại:**
  - `POST /api/bookings/2/checkin` (đơn `#2`: `RESERVED`, `startDate = 2026-12-17 > TODAY`) → `409`, báo chưa tới ngày check-in.
  - `POST /api/bookings/999/checkin` → `404`, báo không tìm thấy đơn.
  - `POST /api/bookings/3/checkin` (đơn `#3` đang `ACTIVE`) → `409`, báo chỉ đơn đã đặt mới được check-in.
- **Lệnh kiểm tra:**
  ```powershell
  curl.exe -i -X POST "http://localhost:8080/api/bookings/1/checkin"
  curl.exe -i -X POST "http://localhost:8080/api/bookings/2/checkin"
  curl.exe -i -X POST "http://localhost:8080/api/bookings/999/checkin"
  ```

---

### Bước 4: Xây dựng database và API gia hạn
- [ ] **File dự kiến thay đổi:**
  - `deskhub-booking/backend/src/main/java/com/deskhub/model/ExtensionLog.java` (tạo mới)
  - `deskhub-booking/backend/src/main/java/com/deskhub/repository/ExtensionLogRepository.java` (tạo mới)
  - `deskhub-booking/backend/src/main/java/com/deskhub/repository/BookingRepository.java`
  - `deskhub-booking/backend/src/main/java/com/deskhub/dto/ExtendBookingRequest.java` (tạo mới)
  - `deskhub-booking/backend/src/main/java/com/deskhub/service/BookingService.java`
  - `deskhub-booking/backend/src/main/java/com/deskhub/controller/BookingController.java`
- **Công việc cụ thể:**
  - Tạo entity `ExtensionLog` ánh xạ bảng `extension_logs` (`id`, `bookingId`, `oldEndDate`, `newEndDate`, `extraDays`, `fee`, `createdAt`) và `ExtensionLogRepository` (`findByBookingIdOrderByIdAsc`). Hibernate `ddl-auto=update` sẽ tự tạo bảng.
  - Tạo `ExtendBookingRequest` giữ `extraDays` dưới dạng `JsonNode`, chỉ trả về `Integer` khi `isIntegralNumber() && canConvertToInt()`.
  - Thêm `POST /api/bookings/{id}/extend` gọi `@Transactional BookingService.extendBooking(Long bookingId, Integer extraDays)`:
    1. Kiểm tra `extraDays` thuộc `1..10` (`400`).
    2. Tìm đơn (`404`), kiểm tra `status` là `RESERVED` hoặc `ACTIVE` (`409`), `endDate >= today` (`409`), `extensionCount < 3` (`409`).
    3. Tính tổng ngày giữ chỗ của khách (so sánh `customerName` `trim + ignoreCase`, chỉ tính `RESERVED`/`ACTIVE`, loại trừ `booking.id` hiện tại rồi cộng `lengthOf(booking.startDate, newEndDate)`). Nếu `> 20` → `409`.
    4. Kiểm tra hết chỗ trên `[oldEndDate + 1, newEndDate]` (loại trừ `booking.id` hiện tại) bằng helper kiểm tra sức chứa khu. Nếu bất kỳ ngày nào `used >= zone.seatCount` → `409`.
    5. Tính phí bằng biến cục bộ `dailyRate` (không gọi `zone.setDailyRate(...)`): `1..5` ngày đầu `100%`, từ ngày `6` trở đi `Math.round(dailyRate * 0.7)`.
    6. Cập nhật `endDate`, `extensionCount`, `extensionFee`, lưu `Booking` và lưu `ExtensionLog`.
- **Điều kiện hoàn thành:**
  - API gia hạn tính đúng phí bậc, không đổi `zones.daily_rate` trong DB, chặn đúng mọi ca quá hạn/lần 4/quá 20 ngày/hết chỗ/sai kiểu `extraDays`.
- **Test case thành công:**
  - Gia hạn `1–5` ngày: đơn `#3` (`ACTIVE`, `dailyRate = 300000`) thêm `1` ngày → `200`, `fee = 300000`, `endDate = 2026-12-17`.
  - Gia hạn `>= 6` ngày: đơn đủ điều kiện thêm `7` ngày (`5 * rate + 2 * round(0.7 * rate)`) → `200`, `zones.daily_rate` không đổi.
- **Test case thất bại:**
  - `extraDays = 2.5`, `"3"`, `0`, `11` → `400`.
  - Đơn `#5` (`endDate = 2026-12-14 < TODAY`) → `409`.
  - Đơn `#9` (`extensionCount = 3`) → `409`.
  - Đơn `#3` thêm `2` ngày (chạm ngày `2026-12-18` đã có đơn `#4` ở `Private Booth 1`) → `409` (hết chỗ).
  - Khách vượt tổng 20 ngày (vd đơn `#1` + `#7` của `Nguyen Minh Anh` tổng đang 15 ngày, gia hạn thêm `6` ngày thành 21 ngày) → `409`.
- **Lệnh kiểm tra:**
  ```powershell
  curl.exe -i -X POST "http://localhost:8080/api/bookings/3/extend" -H "Content-Type: application/json" -d "{\"extraDays\": 1}"
  curl.exe -i -X POST "http://localhost:8080/api/bookings/3/extend" -H "Content-Type: application/json" -d "{\"extraDays\": 2}"
  curl.exe -i -X POST "http://localhost:8080/api/bookings/9/extend" -H "Content-Type: application/json" -d "{\"extraDays\": 1}"
  curl.exe -i -X POST "http://localhost:8080/api/bookings/5/extend" -H "Content-Type: application/json" -d "{\"extraDays\": 1}"
  curl.exe -i -X POST "http://localhost:8080/api/bookings/1/extend" -H "Content-Type: application/json" -d "{\"extraDays\": 2.5}"
  ```

---

### Bước 5: Xây dựng lịch sử gia hạn
- [ ] **File dự kiến thay đổi:**
  - `deskhub-booking/backend/src/main/java/com/deskhub/service/BookingService.java`
  - `deskhub-booking/backend/src/main/java/com/deskhub/controller/BookingController.java`
- **Công việc cụ thể:**
  - Thêm `GET /api/bookings/{id}` trong `BookingController` gọi `BookingService.getBookingDetail(Long bookingId)`.
  - Trả về `{ "booking": booking, "history": extensionLogRepository.findByBookingIdOrderByIdAsc(bookingId) }`.
  - Nếu `id` không tồn tại → ném `ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn đặt chỗ")`.
- **Điều kiện hoàn thành:**
  - API chi tiết trả đầy đủ thông tin đơn và danh sách lịch sử gia hạn đúng thứ tự sau khi gia hạn.
- **Test case thành công:**
  - `GET /api/bookings/3` sau khi gia hạn ở Bước 4 → `200`, `history` có 1 phần tử với `oldEndDate`, `newEndDate`, `extraDays`, `fee`, `createdAt`.
- **Test case thất bại:**
  - `GET /api/bookings/999` → `404`.
- **Lệnh kiểm tra:**
  ```powershell
  Invoke-RestMethod -Uri "http://localhost:8080/api/bookings/3"
  curl.exe -i "http://localhost:8080/api/bookings/999"
  ```

---

### Bước 6: Xây dựng giao diện gia hạn và lịch sử
- [ ] **File dự kiến thay đổi:**
  - `deskhub-booking/frontend/src/api/bookingsApi.js`
  - `deskhub-booking/frontend/src/App.jsx`
  - `deskhub-booking/frontend/src/styles.css`
- **Công việc cụ thể:**
  - Thêm `fetchBookingDetail(id)` và `extendBooking(id, extraDays)` vào `bookingsApi.js`.
  - Trên `App.jsx`:
    - Thêm nút **Gia hạn** cho đơn `RESERVED` hoặc `ACTIVE` (nhập số ngày thêm `1..10`, gửi API, hiện banner thành công/lỗi tiếng Việt và reload bảng).
    - Thêm nút **Chi tiết / Lịch sử** mở panel/modal hiển thị thông tin đơn + bảng lịch sử gia hạn (`oldEndDate -> newEndDate`, `extraDays`, `fee`, `createdAt`).
- **Điều kiện hoàn thành:**
  - Thao tác gia hạn và xem lịch sử trên UI chạy thông suốt, hiển thị đúng tiếng Việt, `npm run build` thành công.
- **Test case thành công:**
  - Mở UI, bấm **Gia hạn** đơn `#10` thêm `2` ngày → banner thành công, `endDate` cập nhật, mở **Chi tiết** thấy dòng lịch sử vừa tạo.
- **Test case thất bại:**
  - Nhập `11` hoặc gia hạn đơn `#9` (đã 3 lần) → UI hiển thị banner lỗi tiếng Việt từ Backend.
- **Lệnh kiểm tra:**
  ```powershell
  cd deskhub-booking\frontend; npm run build
  ```

---

### Bước 7: Xây dựng API trả chỗ và tính tiền
- [ ] **File dự kiến thay đổi:**
  - `deskhub-booking/backend/src/main/java/com/deskhub/dto/CheckoutBookingRequest.java` (tạo mới)
  - `deskhub-booking/backend/src/main/java/com/deskhub/service/BookingService.java`
  - `deskhub-booking/backend/src/main/java/com/deskhub/controller/BookingController.java`
- **Công việc cụ thể:**
  - Tạo `CheckoutBookingRequest` dùng `JsonNode cardReturned`, chỉ trả về `Boolean` khi `cardReturned != null && cardReturned.isBoolean()` (từ chối thiếu trường hoặc chuỗi `"true"`).
  - Thêm `POST /api/bookings/{id}/checkout` gọi `BookingService.checkoutBooking(Long bookingId, Boolean cardReturned)`:
    1. Kiểm tra `cardReturned != null` (`400`).
    2. Tìm đơn (`404`), kiểm tra `status == ACTIVE` (`409` nếu chưa check-in hoặc đã hoàn tất/huỷ).
    3. Tính `overstayDays = Math.max(0, (int) ChronoUnit.DAYS.between(booking.getEndDate(), getToday()))`, `overstayFee = Math.min(overstayDays, 3) * zone.getDailyRate()`.
    4. Tính `cardFee = cardReturned ? 0 : 200000`.
    5. Đối trừ `deposit` với `totalPenalty = overstayFee + cardFee` để gán `refundAmount` và `extraCharge`.
    6. Đặt `status = COMPLETED`, `checkoutDate = getToday()`, lưu DB.
- **Điều kiện hoàn thành:**
  - Tính đúng tiền phạt quá hạn (trần 3 ngày), phí mất thẻ `200.000 VND`, hoàn cọc / thu thêm, và chặn đúng các ca lỗi.
- **Test case thành công:**
  - Đơn `#5` (`ACTIVE`, `endDate = 2026-12-14`, `dailyRate = 100000`, `deposit = 200000`, `TODAY = 2026-12-15` → quá hạn 1 ngày) trả thẻ (`cardReturned = true`) → `overstayFee = 100000`, `cardFee = 0`, `refundAmount = 100000`, `extraCharge = 0`, `status = COMPLETED`.
  - Đơn `#6` (`ACTIVE`, `endDate = 2026-12-10`, `dailyRate = 180000`, `deposit = 500000`, `TODAY = 2026-12-15` → quá hạn 5 ngày, chạm trần 3 ngày) mất thẻ (`cardReturned = false`) → `overstayFee = 540000`, `cardFee = 200000`, `refundAmount = 0`, `extraCharge = 240000`.
- **Test case thất bại:**
  - `POST /api/bookings/8/checkout` với `{}` (thiếu `cardReturned`) → `400`.
  - `POST /api/bookings/1/checkout` (đơn `RESERVED`, chưa check-in) với `{"cardReturned": true}` → `409`.
- **Lệnh kiểm tra:**
  ```powershell
  curl.exe -i -X POST "http://localhost:8080/api/bookings/5/checkout" -H "Content-Type: application/json" -d "{\"cardReturned\": true}"
  curl.exe -i -X POST "http://localhost:8080/api/bookings/6/checkout" -H "Content-Type: application/json" -d "{\"cardReturned\": false}"
  curl.exe -i -X POST "http://localhost:8080/api/bookings/8/checkout" -H "Content-Type: application/json" -d "{}"
  ```

---

### Bước 8: Xây dựng báo cáo tháng
- [ ] **File dự kiến thay đổi:**
  - `deskhub-booking/backend/src/main/java/com/deskhub/controller/ReportController.java` (tạo mới)
  - `deskhub-booking/backend/src/main/java/com/deskhub/service/BookingService.java`
- **Công việc cụ thể:**
  - Thêm `GET /api/reports/monthly` nhận `@RequestParam(required = false) String year` và `@RequestParam(required = false) String month`.
  - Kiểm tra `year` (`2000..2100`) và `month` (`1..12`) phải là số nguyên hợp lệ; thiếu hoặc sai → `400` tiếng Việt.
  - Tổng hợp từ DB theo quy tắc đã chốt trong spec:
    - Đơn `!= CANCELLED` có `startDate` trong tháng: `totalBookings`, `reservedCount`, `activeCount`, `completedCount`, `totalBookingFee`, `totalExtensionFee`.
    - Đơn `CANCELLED` có `startDate` trong tháng: `cancelledCount`.
    - Đơn `COMPLETED` có `checkoutDate` trong tháng: `totalOverstayFee`, `totalCardFee`, `totalRefundAmount`, `totalExtraCharge`.
    - `totalRevenue = totalBookingFee + totalExtensionFee + totalOverstayFee + totalCardFee`.
    - Tổng hợp theo từng `ZoneType` (`OPEN`, `QUIET`, `PRIVATE`).
- **Điều kiện hoàn thành:**
  - Trả về đúng số liệu cho tháng `11/2026` và `12/2026` theo dữ liệu DB; tham số sai trả `400`.
- **Test case thành công:**
  - `GET /api/reports/monthly?year=2026&month=11` → `200`, khớp 4 đơn hoàn tất (`#13, #14, #15, #22`) và 1 đơn huỷ (`#18` vào `cancelledCount`), không cộng đơn `#18` vào doanh thu.
- **Test case thất bại:**
  - `GET /api/reports/monthly?year=2026&month=13` → `400`.
  - `GET /api/reports/monthly?year=2026` (thiếu `month`) → `400`.
- **Lệnh kiểm tra:**
  ```powershell
  Invoke-RestMethod -Uri "http://localhost:8080/api/reports/monthly?year=2026&month=11"
  curl.exe -i "http://localhost:8080/api/reports/monthly?year=2026&month=13"
  ```

---

### Bước 9: Xây dựng giao diện trả chỗ và báo cáo
- [ ] **File dự kiến thay đổi:**
  - `deskhub-booking/frontend/src/api/bookingsApi.js`
  - `deskhub-booking/frontend/src/App.jsx`
  - `deskhub-booking/frontend/src/styles.css`
- **Công việc cụ thể:**
  - Thêm `checkoutBooking(id, cardReturned)` và `fetchMonthlyReport(year, month)` vào `bookingsApi.js`.
  - Trên `App.jsx`:
    - Thêm nút **Trả chỗ** cho đơn `ACTIVE` (kèm chọn/tick `Đã trả thẻ` hoặc `Mất thẻ` trước khi xác nhận), hiển thị rõ `refundAmount` / `extraCharge` trên banner và trong chi tiết đơn.
    - Thêm card **Báo cáo tháng** (chọn tháng/năm + nút xem báo cáo, hiển thị các chỉ số tổng hợp và bảng theo loại khu bằng tiếng Việt, định dạng tiền `VND`).
- **Điều kiện hoàn thành:**
  - Người dùng thao tác trả chỗ và xem báo cáo tháng trực tiếp trên trình duyệt không lỗi console; `npm run build` thành công.
- **Test case thành công:**
  - Chọn tháng `11` năm `2026` bấm xem báo cáo → hiển thị đúng số liệu tháng 11/2026.
  - Bấm trả chỗ một đơn `ACTIVE` với tùy chọn mất thẻ → trạng thái chuyển `Đã trả chỗ`, hiển thị phí mất thẻ và tiền hoàn/thu thêm.
- **Test case thất bại:**
  - Nhập tháng `0` hoặc `13` (nếu gửi qua API/input) → hiển thị thông báo lỗi tiếng Việt.
- **Lệnh kiểm tra:**
  ```powershell
  cd deskhub-booking\frontend; npm run build
  ```

---

### Bước 10: Kiểm thử tích hợp toàn hệ thống
- [ ] **File dự kiến thay đổi:**
  - Không sửa code nghiệp vụ nếu mọi ca kiểm thử đạt; chỉ cập nhật `submission.md` nếu được yêu cầu ở bước nộp bài.
- **Công việc cụ thể:**
  - Reset sạch DB bằng `deskhub-booking/database/init.sql`.
  - Khởi động Backend Spring Boot (chạy từ `deskhub-booking/backend/`) và kiểm tra `GET /api/health`.
  - Chạy toàn bộ kịch bản kiểm thử thật cho mục **4.1**, **4.2**, **4.3** (cả ca thành công và ca lỗi, bao gồm ca gia hạn khi khu hết chỗ) và kiểm tra lại `zones.daily_rate` trong DB không bị thay đổi.
  - Chạy `npm run build` ở `deskhub-booking/frontend` và kiểm tra giao diện thực tế trên `http://localhost:5173`.
  - Kiểm tra `git status` và `git diff` xác nhận không sửa `.env`, `sample-agent.diff` và không phá vỡ API cũ.
- **Điều kiện hoàn thành:**
  - Toàn bộ ca kiểm thử 4.1, 4.2, 4.3 pass trên dữ liệu chạy thật; `npm run build` pass; `git status` sạch phạm vi.
- **Test case thành công:**
  - Tất cả API cũ (`health`, `zones`, `bookings` GET/POST) và mới (`checkin`, `extend`, `detail`, `checkout`, `reports/monthly`) hoạt động đúng trên dữ liệu reset từ `init.sql`.
- **Test case thất bại:**
  - Không còn lỗi `500` hay sai lệch số tiền/trạng thái ở bất kỳ ca biên nào trong Mục 4 của spec.
- **Lệnh kiểm tra:**
  ```powershell
  cd deskhub-booking\backend; .\gradlew.bat test
  cd deskhub-booking\frontend; npm run build
  git status
  ```
