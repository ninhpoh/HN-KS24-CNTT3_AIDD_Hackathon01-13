# Kế hoạch 02: Database & Entity cho Gia hạn (extension_logs)

> **Ngữ cảnh:** Phần Nhóm 1 (4.1) đã hoàn thành. Kế hoạch này chỉ tạo tầng dữ liệu cho lịch sử gia hạn để các bước Backend/Frontend sau sử dụng độc lập.

---

## 1. Mục tiêu
Tạo entity `ExtensionLog` ánh xạ bảng `extension_logs` và repository `ExtensionLogRepository` (cùng các query hỗ trợ nếu cần trên `BookingRepository`) theo đúng quy ước `AGENTS.md`.

---

## 2. Specification liên quan
- [AGENTS.md](../../AGENTS.md)
- [02-booking-extension.md](../specs/02-booking-extension.md)

---

## 3. File dự kiến thay đổi
- `deskhub-booking/backend/src/main/java/com/deskhub/model/ExtensionLog.java` (tạo mới)
- `deskhub-booking/backend/src/main/java/com/deskhub/repository/ExtensionLogRepository.java` (tạo mới)
- `deskhub-booking/backend/src/main/java/com/deskhub/repository/BookingRepository.java` (bổ sung method nếu cần, không sửa query cũ)

---

## 4. Danh sách Task theo thứ tự
1. **Task 1 — Tạo entity `ExtensionLog`:**
   - Ánh xạ `@Table(name = "extension_logs")` với các cột: `id` (`BIGINT`, `IDENTITY`), `bookingId` (`booking_id`, `NOT NULL`), `oldEndDate` (`old_end_date`, `LocalDate`, `NOT NULL`), `newEndDate` (`new_end_date`, `LocalDate`, `NOT NULL`), `extraDays` (`extra_days`, `int`, `NOT NULL`), `fee` (`int`, `NOT NULL`), `createdAt` (`created_at`, `LocalDate`, `NOT NULL`).
   - Đặt tên class/field theo `PascalCase`/`camelCase`, cột SQL theo `snake_case`.
2. **Task 2 — Tạo `ExtensionLogRepository`:**
   - Kế thừa `JpaRepository<ExtensionLog, Long>`.
   - Khai báo `List<ExtensionLog> findByBookingIdOrderByIdAsc(Long bookingId);`.
3. **Task 3 — Kiểm tra biên dịch & schema:**
   - Biên dịch bằng Gradle và kiểm tra Hibernate `ddl-auto=update` tạo bảng `extension_logs` khi khởi động Backend.

---

## 5. Cách kiểm chứng
```powershell
cd deskhub-booking\backend
.\gradlew.bat compileJava test
```
Nếu chạy cùng MySQL: kiểm tra `SHOW TABLES;` và `DESCRIBE extension_logs;` trong `deskhub_db`.

---

## 6. Test case
- **Thành công:** `compileJava` và `test` pass; bảng `extension_logs` có đủ 7 cột đúng kiểu dữ liệu và khóa ngoại/ràng buộc `NOT NULL`.
- **Thất bại:** Sai tên cột (`snake_case`) hoặc sai kiểu dữ liệu làm Hibernate báo lỗi khi khởi động.

---

## 7. Điều kiện hoàn thành
- [ ] `ExtensionLog.java` và `ExtensionLogRepository.java` đã tạo đúng chuẩn.
- [ ] `.\gradlew.bat test` pass, không ảnh hưởng các chức năng Nhóm 1 đã có.
