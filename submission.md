# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 13
- **Họ và tên:** Trần An Ninh
- **Lớp:** HN-K24-CNTT3
- **Link repository GitHub:** https://github.com/ninhpoh/HN-KS24-CNTT3_AIDD_Hackathon01-13
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** OpenJDK 21.0.12.1 (project target Java 17), Node.js v22.18.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp gia hạn khi khu đã hết chỗ (mục 4.3):

```text
1. Tệp quy ước dự án:
   - AGENTS.md (quy ước dự án & quy tắc nghiệp vụ cốt lõi; repository không có tệp rule.md riêng)

2. Các tệp đặc tả (Specs):
   - docs/specs/deskhub-booking.md (Đặc tả tổng thể hệ thống)
   - docs/specs/02-booking-extension.md (Đặc tả gia hạn đơn & lịch sử gia hạn)
   - docs/specs/03-extension-capacity.md (Đặc tả kiểm tra sức chứa khu vực khi gia hạn)
   - docs/specs/04-booking-checkout.md (Đặc tả trả chỗ / check-out)
   - docs/specs/05-monthly-report.md (Đặc tả báo cáo tháng)

3. Các tệp kế hoạch triển khai (Plans):
   - docs/plans/implementation-plan.md (Kế hoạch triển khai tổng thể 10 bước)
   - docs/plans/02-extension-database.md (Kế hoạch database cho gia hạn & extension_logs)
   - docs/plans/03-extension-backend.md (Kế hoạch backend cho gia hạn & lịch sử)
   - docs/plans/04-extension-frontend.md (Kế hoạch frontend cho gia hạn & chi tiết đơn)
   - docs/plans/05-booking-checkout.md (Kế hoạch chức năng trả chỗ)
   - docs/plans/06-monthly-report.md (Kế hoạch báo cáo tháng)
   - docs/plans/07-integration-testing.md (Kế hoạch kiểm thử tích hợp)

4. Tệp và mục chứa quyết định về trường hợp gia hạn khi khu đã hết chỗ (mục 4.3):
   - Tệp: docs/specs/deskhub-booking.md — Mục "5. Quy tắc tự quyết về gia hạn khi hết chỗ (Mục 4.3)" (gồm 5.1 Câu hỏi đặt ra, 5.2 Quyết định đã chốt, 5.3 Lý do, 5.4 Ca kiểm thử dự kiến).
   - Tệp đặc tả chi tiết: docs/specs/03-extension-capacity.md — Mục "3. Quy tắc nghiệp vụ" (và Mục 4–7).
   - Tóm tắt quyết định: Không cho phép gia hạn (trả HTTP 409 Conflict) nếu bất kỳ ngày nào trong khoảng thêm mới [oldEndDate + 1, newEndDate] đã đạt đủ seatCount (tính trên các đơn RESERVED và ACTIVE khác cùng zone); không cập nhật đơn và không ghi extension_logs khi bị từ chối.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm tên khách, lọc loại khu, check-in)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: tìm `bui`, tìm có dấu cách ở đầu, loại khu sai, check-in chưa tới ngày, check-in đơn không tồn tại).

```shell
# 1. Tìm tên khách "bui"
curl "http://localhost:8080/api/bookings?q=bui"

# 2. Tìm tên khách có dấu cách ở đầu/cuối
curl "http://localhost:8080/api/bookings?q=%20%20bui%20%20"

# 3. Lọc loại khu hợp lệ (PRIVATE)
curl "http://localhost:8080/api/bookings?zoneType=PRIVATE"

# 4. Lọc loại khu sai (INVALID)
curl "http://localhost:8080/api/bookings?zoneType=INVALID"

# 5. Check-in đơn hợp lệ (#23 tạo mới với startDate=2026-12-15, endDate=2026-12-16)
curl -X POST http://localhost:8080/api/bookings/23/checkin

# 6. Check-in đơn chưa tới ngày (#2, startDate=2026-12-17 > TODAY=2026-12-15)
curl -X POST http://localhost:8080/api/bookings/2/checkin

# 7. Check-in đơn không tồn tại (#9999)
curl -X POST http://localhost:8080/api/bookings/9999/checkin
```

```text
1. GET /api/bookings?q=bui -> HTTP 200
   Response: {"bookings":[#8 (Bui Thanh Mai, ACTIVE), #22 (Bui Thanh Mai, COMPLETED)]}
   -> PASS – Tìm không phân biệt hoa/thường, trả đúng 2 đơn của Bui Thanh Mai.

2. GET /api/bookings?q=%20%20bui%20%20 -> HTTP 200
   Response: {"bookings":[#8 (Bui Thanh Mai, ACTIVE), #22 (Bui Thanh Mai, COMPLETED)]}
   -> PASS – Trim khoảng trắng đầu/cuối trước khi tìm, kết quả giống ca 1.

3. GET /api/bookings?zoneType=PRIVATE -> HTTP 200
   Response: {"bookings":[#3, #4, #9, #14, #17]} (đều thuộc zoneType=PRIVATE)
   -> PASS – Lọc đúng 5 đơn khu PRIVATE.

4. GET /api/bookings?zoneType=INVALID -> HTTP 400
   Response: {"error":"Loại khu không hợp lệ"}
   -> PASS – Từ chối tham số zoneType sai bằng HTTP 400 và thông báo tiếng Việt.

5. POST /api/bookings/23/checkin -> HTTP 200
   Response: {"booking":{"id":23,...,"status":"ACTIVE",...}}
   -> PASS – Đơn RESERVED trong khoảng [startDate, endDate] chuyển sang ACTIVE.

6. POST /api/bookings/2/checkin -> HTTP 409
   Response: {"error":"Ngày hiện tại không nằm trong thời gian thuê của đơn"}
   -> PASS – Từ chối check-in đơn chưa đến ngày thuê bằng HTTP 409.

7. POST /api/bookings/9999/checkin -> HTTP 404
   Response: {"error":"Không tìm thấy đơn đặt chỗ"}
   -> PASS – Trả HTTP 404 khi đơn không tồn tại.
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Ghi các ca: thêm 1–5 ngày, thêm từ 6 ngày, vượt hạn mức 20 ngày của khách, khách có đơn đã huỷ, gia hạn lần 4, số ngày thêm sai, đơn quá hạn, xem lịch sử.

```shell
# 1. Gia hạn thêm 1–5 ngày (#1, Nguyen Minh Anh, Open Hall A dailyRate=120000, +5 ngày)
curl -X POST http://localhost:8080/api/bookings/1/extend -H "Content-Type: application/json" -d '{"extraDays":5}'

# 2. Gia hạn từ 6 ngày trở lên (#11, Ly Hoang Yen có đơn #12 CANCELLED, Quiet Room 2 dailyRate=180000, +8 ngày)
curl -X POST http://localhost:8080/api/bookings/11/extend -H "Content-Type: application/json" -d '{"extraDays":8}'
curl http://localhost:8080/api/zones

# 3. Vượt hạn mức 20 ngày của khách (#1 trước khi gia hạn đang giữ 5+10=15 ngày, xin +6 ngày -> 21 > 20)
curl -X POST http://localhost:8080/api/bookings/1/extend -H "Content-Type: application/json" -d '{"extraDays":6}'

# 4. Gia hạn lần thứ 4 (#9, extensionCount=3)
curl -X POST http://localhost:8080/api/bookings/9/extend -H "Content-Type: application/json" -d '{"extraDays":1}'

# 5. Số ngày thêm sai (0, 2.5, "3")
curl -X POST http://localhost:8080/api/bookings/1/extend -H "Content-Type: application/json" -d '{"extraDays":0}'
curl -X POST http://localhost:8080/api/bookings/1/extend -H "Content-Type: application/json" -d '{"extraDays":2.5}'
curl -X POST http://localhost:8080/api/bookings/1/extend -H "Content-Type: application/json" -d '{"extraDays":"3"}'

# 6. Đơn quá hạn (#21, endDate=2026-12-13 < TODAY=2026-12-15) & đơn CANCELLED (#12)
curl -X POST http://localhost:8080/api/bookings/21/extend -H "Content-Type: application/json" -d '{"extraDays":1}'
curl -X POST http://localhost:8080/api/bookings/12/extend -H "Content-Type: application/json" -d '{"extraDays":1}'

# 7. Xem chi tiết đơn và lịch sử gia hạn (#1)
curl http://localhost:8080/api/bookings/1

# 8. Gia hạn còn chỗ (#3, Private Booth 1, +1 ngày: 2026-12-17 trống)
curl -X POST http://localhost:8080/api/bookings/3/extend -H "Content-Type: application/json" -d '{"extraDays":1}'
```

```text
1. POST /api/bookings/1/extend {"extraDays":5} -> HTTP 200
   Response: {"booking":{"id":1,"endDate":"2026-12-24","extensionCount":1,"extensionFee":600000,...},"fee":600000,"history":[{"id":2,"oldEndDate":"2026-12-19","newEndDate":"2026-12-24","extraDays":5,"fee":600000,"createdAt":"2026-12-15","bookingId":1}]}
   -> PASS – Tính 5 * 120000 = 600000, lưu history id=2 vào extension_logs.

2. POST /api/bookings/11/extend {"extraDays":8} -> HTTP 200
   Response: {"booking":{"id":11,"endDate":"2026-12-27","extensionCount":1,"extensionFee":1278000,...},"fee":1278000,"history":[{"id":3,"oldEndDate":"2026-12-19","newEndDate":"2026-12-27","extraDays":8,"fee":1278000,"createdAt":"2026-12-15","bookingId":11}]}
   GET /api/zones -> Zone #4 dailyRate vẫn là 180000 (không bị mutate).
   -> PASS – 5 ngày đầu 100% (900000) + 3 ngày sau 70% (378000) = 1278000; không cộng đơn #12 CANCELLED vào hạn mức 20 ngày.

3. POST /api/bookings/1/extend {"extraDays":6} -> HTTP 409
   Response: {"error":"Tổng số ngày thuê của khách hàng không được vượt quá 20 ngày"}
   -> PASS – Chặn vượt tổng 20 ngày giữ chỗ của khách.

4. POST /api/bookings/9/extend {"extraDays":1} -> HTTP 409
   Response: {"error":"Đơn đã đạt tối đa 3 lần gia hạn"}
   -> PASS – Chặn gia hạn lần thứ 4.

5. POST /api/bookings/1/extend {"extraDays":0} / 2.5 / "3" -> HTTP 400
   Response: {"error":"Số ngày gia hạn phải là số nguyên từ 1 đến 10"}
   -> PASS – Từ chối số 0, số thập phân và chuỗi.

6. POST /api/bookings/21/extend {"extraDays":1} -> HTTP 409
   Response: {"error":"Đơn đã quá hạn kết thúc, vui lòng trả chỗ thay vì gia hạn"}
   POST /api/bookings/12/extend {"extraDays":1} -> HTTP 409
   Response: {"error":"Chỉ đơn ở trạng thái Đã đặt hoặc Đang ngồi mới được gia hạn"}
   -> PASS – Chặn đơn quá hạn và đơn CANCELLED.

7. GET /api/bookings/1 -> HTTP 200
   Response: {"booking":{"id":1,...,"extensionCount":1,"extensionFee":600000},"history":[{"id":2,"oldEndDate":"2026-12-19","newEndDate":"2026-12-24","extraDays":5,"fee":600000,"createdAt":"2026-12-15","bookingId":1}]}
   -> PASS – Trả chi tiết đơn kèm lịch sử gia hạn từ MySQL.

8. POST /api/bookings/3/extend {"extraDays":1} -> HTTP 200
   Response: {"booking":{"id":3,"endDate":"2026-12-17","extensionCount":1,"extensionFee":300000},"fee":300000,"history":[{"id":1,"oldEndDate":"2026-12-16","newEndDate":"2026-12-17","extraDays":1,"fee":300000,"createdAt":"2026-12-15","bookingId":3}]}
   -> PASS – Ngày 2026-12-17 còn 0/1 chỗ nên gia hạn thành công.
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả chỗ và báo cáo)

Ghi các ca: quá hạn 1–3 ngày, quá hạn từ 4 ngày (chạm trần 3 ngày), mất thẻ, thiếu `cardReturned`, trả chỗ đơn chưa check-in, gia hạn khi khu đã hết chỗ (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

```shell
# 1. Kiểm tra kết quả trả chỗ quá hạn 1 ngày (#5, Vo Lan Chi, endDate=2026-12-14, checkoutDate=2026-12-15)
#    và quá hạn 5 ngày chạm trần 3 ngày (#6, Hoang Duc Anh, endDate=2026-12-10, checkoutDate=2026-12-15)
curl http://localhost:8080/api/bookings/5
curl http://localhost:8080/api/bookings/6

# 2. Trả chỗ mất thẻ (#8, Bui Thanh Mai, endDate=2026-12-15, deposit=400000)
curl -X POST http://localhost:8080/api/bookings/8/checkout -H "Content-Type: application/json" -d '{"cardReturned":false}'

# 3. Thiếu cardReturned (#8)
curl -X POST http://localhost:8080/api/bookings/8/checkout -H "Content-Type: application/json" -d '{}'

# 4. Trả chỗ đơn chưa check-in (#2 RESERVED) & đơn đã COMPLETED (#5)
curl -X POST http://localhost:8080/api/bookings/2/checkout -H "Content-Type: application/json" -d '{"cardReturned":true}'
curl -X POST http://localhost:8080/api/bookings/5/checkout -H "Content-Type: application/json" -d '{"cardReturned":true}'

# 5. Gia hạn khi khu đã hết chỗ (#3, Private Booth 1, +2 ngày: 2026-12-18 đã có #4)
curl -X POST http://localhost:8080/api/bookings/3/extend -H "Content-Type: application/json" -d '{"extraDays":2}'
curl http://localhost:8080/api/bookings/3

# 6. Báo cáo tháng có dữ liệu (2026-11, 2026-12), không có dữ liệu (2026-01), và sai tham số (2026-13, abc)
curl "http://localhost:8080/api/reports/monthly?month=2026-11"
curl "http://localhost:8080/api/reports/monthly?month=2026-12"
curl "http://localhost:8080/api/reports/monthly?month=2026-01"
curl "http://localhost:8080/api/reports/monthly?month=2026-13"
curl "http://localhost:8080/api/reports/monthly?month=abc"
```

```text
1. GET /api/bookings/5 -> HTTP 200
   Response: {"booking":{"id":5,"status":"COMPLETED","overstayFee":100000,"cardFee":0,"refundAmount":100000,"extraCharge":0,"checkoutDate":"2026-12-15"},...}
   GET /api/bookings/6 -> HTTP 200
   Response: {"booking":{"id":6,"status":"COMPLETED","overstayFee":540000,"cardFee":200000,"refundAmount":0,"extraCharge":240000,"checkoutDate":"2026-12-15"},...}
   -> PASS – #5 quá hạn 1 ngày (100000), hoàn 100000; #6 quá hạn 5 ngày chạm trần 3*180000=540000 + mất thẻ 200000 = 740000, thu thêm 240000 (cũng đã kiểm chứng qua unit tests BookingServiceTest).

2. POST /api/bookings/8/checkout {"cardReturned":false} -> HTTP 200
   Response: {"booking":{"id":8,"status":"COMPLETED","overstayFee":0,"cardFee":200000,"refundAmount":200000,"extraCharge":0,"checkoutDate":"2026-12-15",...}}
   -> PASS – Mất thẻ tính cardFee=200000, đối trừ cọc 400000 -> refundAmount=200000.

3. POST /api/bookings/8/checkout {} -> HTTP 400
   Response: {"error":"Vui lòng chọn trạng thái trả thẻ (cardReturned)"}
   -> PASS – Bắt buộc truyền boolean cardReturned.

4. POST /api/bookings/2/checkout {"cardReturned":true} -> HTTP 409
   Response: {"error":"Chỉ đơn ở trạng thái Đang ngồi mới được trả chỗ"}
   POST /api/bookings/5/checkout {"cardReturned":true} -> HTTP 409
   Response: {"error":"Chỉ đơn ở trạng thái Đang ngồi mới được trả chỗ"}
   -> PASS – Chặn trả chỗ đơn RESERVED và đơn đã COMPLETED.

5. POST /api/bookings/3/extend {"extraDays":2} -> HTTP 409
   Response: {"error":"Khu vực đã hết chỗ trong một hoặc nhiều ngày được gia hạn"}
   GET /api/bookings/3 (ngay sau khi bị từ chối) -> endDate="2026-12-16", extensionCount=0, history=[]
   -> PASS – Từ chối 409 và không sửa booking hay ghi extension_logs.

6. GET /api/reports/monthly?month=2026-11 -> HTTP 200
   Response: {"month":"2026-11","totalBookings":4,"totalRevenue":4190000,"byZoneType":[{"zoneType":"OPEN","bookingCount":2,"revenue":1340000},{"zoneType":"QUIET","bookingCount":1,"revenue":750000},{"zoneType":"PRIVATE","bookingCount":1,"revenue":2100000}]}
   GET /api/reports/monthly?month=2026-12 -> HTTP 200
   Response: {"month":"2026-12","totalBookings":6,"totalRevenue":7690000,"byZoneType":[{"zoneType":"OPEN","bookingCount":2,"revenue":1300000},{"zoneType":"QUIET","bookingCount":3,"revenue":4390000},{"zoneType":"PRIVATE","bookingCount":1,"revenue":2000000}]}
   GET /api/reports/monthly?month=2026-01 -> HTTP 200
   Response: {"month":"2026-01","totalBookings":0,"totalRevenue":0,"byZoneType":[{"zoneType":"OPEN","bookingCount":0,"revenue":0},{"zoneType":"QUIET","bookingCount":0,"revenue":0},{"zoneType":"PRIVATE","bookingCount":0,"revenue":0}]}
   GET /api/reports/monthly?month=2026-13 & ?month=abc -> HTTP 400
   Response: {"error":"Tháng báo cáo phải có định dạng YYYY-MM hợp lệ"}
   -> PASS – Thống kê đúng đơn COMPLETED theo checkoutDate, luôn đủ 3 nhóm OPEN/QUIET/PRIVATE, từ chối tham số sai.
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
| --- | ------ | ------ | ----- |
| 1 | `BookingService.calculateExtensionFee` (sample-agent.diff):<br>`zone.setDailyRate((int) Math.round(zone.getDailyRate() * 0.7));` | Do `extendBooking` có `@Transactional` và `zone` là entity JPA đang được quản lý, việc gọi `zone.setDailyRate(...)` sẽ ghi đè trực tiếp cột `daily_rate` của khu xuống 70% vào MySQL khi giao dịch commit (vi phạm mục 4.4 `rule.md`). Mọi đơn tạo mới, gia hạn hoặc tính phạt quá hạn sau đó trong khu này đều bị tính sai giá.<br>Ví dụ (`init.sql`): Đơn `#10` (Ngo Bao Chau, khu `2` – Open Hall B, `daily_rate = 100.000`, `ACTIVE`) gia hạn `extraDays = 8`. Lần này tính `fee = 5×100.000 + 3×70.000 = 710.000`, nhưng sau khi lưu thì `daily_rate` của khu `2` trong DB bị đổi thành `70.000`. Nếu sau đó đơn `#5` (Vo Lan Chi, khu `2`, quá hạn 1 ngày) trả chỗ, `overstayFee` bị tính thành `70.000` thay vì `100.000`; hoặc tạo đơn mới 5 ngày ở khu `2` chỉ tính `350.000` thay vì `500.000`. | Không gọi `zone.setDailyRate(...)`, dùng biến cục bộ để tính giá giảm 70%:<br>`int dailyRate = zone.getDailyRate();`<br>`int fee = dailyRate * Math.min(extraDays, FULL_PRICE_EXTRA_DAYS);`<br>`if (extraDays > FULL_PRICE_EXTRA_DAYS) {`<br>`int discountedRate = (int) Math.round(dailyRate * 0.7);`<br>`fee += discountedRate * (extraDays - FULL_PRICE_EXTRA_DAYS);`<br>`}` |
| 2 | `BookingRepository` & `BookingService.heldDaysOfOtherBookings` (sample-agent.diff, L297-L301):<br>`bookingRepository.findByCustomerNameAndStatusNot(booking.getCustomerName(), BookingStatus.COMPLETED)` | Chỉ loại trừ trạng thái `COMPLETED`, nên vẫn cộng cả các đơn `CANCELLED` của khách vào tổng số ngày giữ chỗ (vi phạm mục 1.5 và 4.3 `rule.md`: đơn `CANCELLED` không giữ chỗ và không được cộng vào hạn mức 20 ngày). Khách có đơn đã huỷ sẽ bị từ chối gia hạn oan với lỗi `409`.<br>Ví dụ (`init.sql`): Khách `Ly Hoang Yen` có đơn `#11` (`12-16` → `12-19`, 4 ngày, `RESERVED`) và đơn `#12` (`12-20` → `12-31`, 12 ngày, `CANCELLED`). Khi gia hạn `#11` thêm `8` ngày (thành 12 ngày `<= 20`), đúng ra phải được phép, nhưng hàm lại cộng thêm 12 ngày của đơn `#12` (`CANCELLED`) làm tổng vượt 20 ngày và trả lỗi `409`. | Chỉ truy vấn các đơn có trạng thái giữ chỗ (`RESERVED`, `ACTIVE`):<br>Trong `BookingRepository`: đổi sang `List<Booking> findByCustomerNameAndStatusIn(String customerName, List<BookingStatus> statuses);`<br>Trong `BookingService`: truyền `ACTIVE_STATUSES` (`List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE)`). |
| 3 | `BookingService.heldDaysOfOtherBookings` & `extendBooking` (sample-agent.diff, L321):<br>Không lọc bỏ chính đơn đang gia hạn trong `heldDaysOfOtherBookings(booking)` rồi cộng thêm `lengthOf(booking.getStartDate(), newEndDate)` | Vì `booking` hiện tại có trạng thái `RESERVED` hoặc `ACTIVE` (khác `COMPLETED`), truy vấn trong `heldDaysOfOtherBookings` trả về cả chính `booking` đang gia hạn. Sau đó dòng 321 cộng tiếp `lengthOf(startDate, newEndDate)`, dẫn đến đếm trùng số ngày gốc của chính đơn đang gia hạn, khiến tổng ngày giữ chỗ bị đội lên và trả lỗi `409` sai.<br>Ví dụ (`init.sql`): Khách `Nguyen Minh Anh` có đơn `#1` (`12-15` → `12-19`, 5 ngày, `RESERVED`) và đơn `#7` (`12-22` → `12-31`, 10 ngày, `RESERVED`). Khi gia hạn `#1` thêm `5` ngày (`newEndDate = 12-24`, tổng đúng là `10 + 10 = 20` ngày → hợp lệ), `heldDaysOfOtherBookings(#1)` tính `5 + 10 = 15` ngày, cộng thêm `10` ngày mới thành `25 > 20` nên bị chặn `409`. Tương tự, đơn `#10` (Ngo Bao Chau, chỉ có 1 đơn 7 ngày) gia hạn `8` ngày (tổng đúng 15 ngày) cũng bị tính thành `7 + 15 = 22 > 20` và bị chặn `409`. | Lọc bỏ chính đơn hiện tại trong `heldDaysOfOtherBookings(Booking booking)`:<br>`return bookingRepository.findByCustomerNameAndStatusIn(booking.getCustomerName(), ACTIVE_STATUSES).stream()`<br>` .filter(other -> !other.getId().equals(booking.getId()))`<br>` .mapToInt(other -> lengthOf(other.getStartDate(), other.getEndDate()))`<br>` .sum();` |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
1. git log --oneline:
7598b85 feat: implement checkout and monthly reports
e4d7ec7 feat: implement booking extensions and history
ce28460 created spec-plan-v2
d82dd20 feat: improve booking search and check-in
9657c7e created spec-plan
e4ecf29 chore: initial starter kit

2. git log --reverse --oneline:
e4ecf29 chore: initial starter kit
9657c7e created spec-plan
d82dd20 feat: improve booking search and check-in
ce28460 created spec-plan-v2
e4d7ec7 feat: implement booking extensions and history
7598b85 feat: implement checkout and monthly reports

3. git diff --stat e4ecf29 HEAD:
 AGENTS.md                                          |  80 +++
 .../com/deskhub/controller/BookingController.java  |  33 +-
 .../com/deskhub/controller/ReportController.java   |  23 +
 .../java/com/deskhub/dto/BookingDetailResult.java  |   7 +
 .../com/deskhub/dto/CheckoutBookingRequest.java    |  22 +
 .../java/com/deskhub/dto/ExtendBookingRequest.java |  22 +
 .../java/com/deskhub/dto/ExtendBookingResult.java  |   7 +
 .../java/com/deskhub/dto/MonthlyReportResult.java  |   5 +
 .../main/java/com/deskhub/dto/ZoneTypeReport.java  |   5 +
 .../main/java/com/deskhub/model/ExtensionLog.java  |  95 ++++
 .../com/deskhub/repository/BookingRepository.java  |   2 +
 .../deskhub/repository/ExtensionLogRepository.java |  12 +
 .../java/com/deskhub/service/BookingService.java   | 229 ++++++++-
 .../deskhub/controller/BookingControllerTest.java  | 208 ++++++++
 .../deskhub/controller/ReportControllerTest.java   |  65 +++
 .../com/deskhub/service/BookingServiceTest.java    | 536 +++++++++++++++++++++
 deskhub-booking/frontend/src/App.jsx               | 343 ++++++++++++-
 deskhub-booking/frontend/src/api/bookingsApi.js    |  44 +-
 deskhub-booking/frontend/src/styles.css            |   5 +
 docs/plans/02-extension-database.md                |  54 +++
 docs/plans/03-extension-backend.md                 |  68 +++
 docs/plans/04-extension-frontend.md                |  58 +++
 docs/plans/05-booking-checkout.md                  |  63 +++
 docs/plans/06-monthly-report.md                    |  58 +++
 docs/plans/07-integration-testing.md               |  60 +++
 docs/plans/implementation-plan.md                  | 296 ++++++++++++
 docs/specs/02-booking-extension.md                 | 137 ++++++
 docs/specs/03-extension-capacity.md                |  70 +++
 docs/specs/04-booking-checkout.md                  |  96 ++++
 docs/specs/05-monthly-report.md                    | 100 ++++
 docs/specs/deskhub-booking.md                      | 205 ++++++++
 submission.md                                      |   8 +-
 32 files changed, 2990 insertions(+), 26 deletions(-)

4. git status:
On branch feat/4.2-extension
Changes not staged for commit:
  modified:   submission.md

5. Frontend build (cd deskhub-booking/frontend && npm run build):
vite v5.4.21 building for production...
✓ 32 modules transformed.
dist/index.html                   0.42 kB | gzip:  0.28 kB
dist/assets/index-Bu0RGmkH.css    1.31 kB | gzip:  0.57 kB
dist/assets/index-CSIGU8Um.js   154.57 kB | gzip: 49.12 kB
✓ built in 549ms (exit 0)

6. Backend test & build (cd deskhub-booking/backend && .\gradlew.bat test --rerun-tasks && .\gradlew.bat build):
BUILD SUCCESSFUL
- BookingControllerTest: 9 passed, 0 failed, 0 skipped
- ReportControllerTest: 2 passed, 0 failed, 0 skipped
- BookingServiceTest: 31 passed, 0 failed, 0 skipped
Tổng cộng: 42/42 tests PASS.

7. Nhận xét phạm vi sửa:
Toàn bộ 32 tệp thay đổi (tài liệu specs/plans, AGENTS.md, backend Java/tests, frontend React và submission.md) đều nằm đúng phạm vi đề 13; không có tệp nào ngoài phạm vi và không có tệp .env hay thông tin nhạy cảm nào bị đưa vào Git (sample-agent.diff và .env giữ nguyên).
```
