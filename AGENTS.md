# AGENTS.md — DeskHub Booking (Hackathon 01 – Đề số 13)

Tài liệu này quy định các nguyên tắc bắt buộc cho mọi tác nhân (agent) và lập trình viên khi làm việc trên dự án **DeskHub Booking**.

---

## 1. Cấu trúc dự án

```text
starter-kit/
├── AGENTS.md                  # Quy ước dự án (tài liệu này)
├── submission.md              # Phiếu nộp bài Hackathon 01 – Đề 13
├── sample-agent.diff          # Bản diff mẫu có lỗi dùng để phản biện (KHÔNG SỬA)
└── deskhub-booking/
    ├── .env                   # Biến môi trường cục bộ (KHÔNG SỬA, KHÔNG COMMIT)
    ├── .env.example           # Mẫu biến môi trường
    ├── database/
    │   └── init.sql           # Script khởi tạo & seed dữ liệu mẫu MySQL (deskhub_db)
    ├── backend/               # Java 17 + Spring Boot 3.3.5 (Gradle), cổng 8080
    └── frontend/              # React 18 + Vite 5, cổng 5173 (proxy /api -> :8080)
```

---

## 2. Công nghệ & Kiến trúc (Bắt buộc giữ nguyên)

- **Backend:** Java 17, Spring Boot 3.3.5 (Spring Web, Spring Data JPA), MySQL (`mysql-connector-j`), Gradle.
- **Frontend:** React 18 (`react`, `react-dom`), Vite 5 (`@vitejs/plugin-react`), JavaScript (JSX), gọi API qua `fetch` trong `frontend/src/api/bookingsApi.js`.
- **Database:** MySQL (`deskhub_db`), schema gốc gồm `zones` và `bookings` (được phép bổ sung bảng/cột mới bằng JPA hoặc SQL khi cần cho nghiệp vụ mới như `extension_logs`).
- **Không tự ý thay đổi công nghệ hoặc kiến trúc hiện tại** (không chuyển sang framework khác, không thêm thư viện nặng/không cần thiết, không đổi cấu trúc package/thư mục gốc).

---

## 3. Quy ước ngôn ngữ & đặt tên

- **Giao diện (UI) và thông báo lỗi (Backend & Frontend):** Bắt buộc sử dụng **tiếng Việt** rõ ràng, nhất quán.
- **Tên class, method, biến, file, endpoint và đối tượng database (bảng, cột, enum) mới:** Bắt buộc sử dụng **tiếng Anh** theo đúng convention hiện có (`camelCase` cho Java/JS, `snake_case` cho cột/bảng SQL, `PascalCase` cho class/component).

---

## 4. Quy tắc nghiệp vụ & dữ liệu cốt lõi

1. **Ngày hệ thống (`TODAY`):**
   - Mọi logic nghiệp vụ liên quan đến ngày hiện tại (tạo đơn, check-in, gia hạn, trả chỗ, báo cáo) **bắt buộc** lấy `TODAY` từ biến môi trường `DESKHUB_TODAY` (cấu hình qua `deskhub.today` trong `BookingService.getToday()`).
   - **Tuyệt đối không** dùng `LocalDate.now()`, `new Date()`, `Date.now()` hay hardcode ngày.
2. **Không hardcode dữ liệu:**
   - Không hardcode ID, ngày tháng, giá tiền, tiền cọc, phí thẻ hay dữ liệu mẫu trong logic xử lý. Luôn đọc từ database hoặc cấu hình chuẩn.
3. **Không phá vỡ API và chức năng đang hoạt động:**
   - Giữ nguyên hành vi đúng của `GET /api/health`, `GET /api/zones`, `GET /api/bookings`, `POST /api/bookings` và giao diện tạo đơn/danh sách hiện có.
4. **Các quy tắc nghiệp vụ trọng tâm (Đề 13):**
   - **Tìm kiếm & lọc (`4.1`):** Tìm `q` theo tên khách phải trim khoảng trắng và không phân biệt hoa/thường; hỗ trợ lọc `zoneType` (`OPEN`, `QUIET`, `PRIVATE`) và báo lỗi `400` nếu tham số lọc không hợp lệ.
   - **Check-in (`4.1`):** Chỉ đơn `RESERVED` và `startDate <= TODAY <= endDate` mới được check-in sang `ACTIVE`.
   - **Gia hạn & lịch sử (`4.2`):**
     - `extraDays` phải là số nguyên từ `1` đến `10` (từ chối số thập phân hoặc chuỗi).
     - Chỉ gia hạn đơn `RESERVED` hoặc `ACTIVE`, chưa quá hạn (`endDate >= TODAY`), tối đa `3` lần gia hạn.
     - Tổng số ngày khách đang giữ (chỉ tính các đơn `RESERVED` và `ACTIVE`, **không** tính `CANCELLED`/`COMPLETED` và không đếm trùng đơn hiện tại) sau khi gia hạn không vượt quá `20` ngày.
     - Phí gia hạn: 5 ngày thêm đầu tính `100%` `dailyRate`, từ ngày thêm thứ 6 tính `70%` `dailyRate` — **không** được mutate `dailyRate` trên entity `Zone`.
     - Phải kiểm tra quy tắc còn chỗ trong khu khi gia hạn (theo quyết định thiết kế đã chốt ở mục 4.3).
     - Ghi nhận lịch sử gia hạn vào `extension_logs` và trả về qua API chi tiết đơn.
   - **Trả chỗ & báo cáo (`4.3`):**
     - Chỉ đơn `ACTIVE` mới được trả chỗ; bắt buộc có trường `cardReturned` (boolean).
     - Phạt quá hạn: `min(max(0, TODAY - endDate), 3) * dailyRate` (trần tối đa 3 ngày).
     - Phí mất thẻ: `200.000 VND` nếu `cardReturned == false`, ngược lại `0`.
     - Đối trừ vào tiền cọc để tính `refundAmount` hoặc `extraCharge`, chuyển trạng thái sang `COMPLETED` và lưu `checkoutDate = TODAY`.
     - Báo cáo tháng: kiểm tra hợp lệ tham số tháng/năm và tổng hợp đúng dữ liệu phát sinh.

---

## 5. Phạm vi sửa đổi & Bảo mật

- **KHÔNG sửa `.env`**, không ghi đè hoặc commit bí mật/thông tin kết nối DB.
- **KHÔNG sửa `sample-agent.diff`** (tệp đề bài dùng cho phần phản biện ở mục 4.4).
- Chỉ sửa các tệp trong phạm vi nhiệm vụ được giao.

---

## 6. Kiểm chứng bắt buộc

- **Mọi thay đổi nghiệp vụ phải được kiểm chứng bằng cách chạy thật** (khởi động MySQL với `init.sql`, chạy Backend Spring Boot, chạy Frontend `npm run build` / Vite, gọi API hoặc thao tác UI thực tế cho cả ca thành công lẫn ca lỗi).
- Không báo cáo hoàn thành nếu chưa chạy kiểm chứng sau lần chỉnh sửa cuối cùng.
