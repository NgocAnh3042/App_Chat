# WaveTalk — Hướng dẫn cài đặt và chạy dự án

## Kiến trúc Maven
Dự án gồm 3 module trong `App_Chat-master/`:
- `common`: DTO, API Java RMI (`AuthService`, `ChatService`, `MediaService`, `ClientCallback`), `ChatRmiClient`, `RmiAuthClient`, `RmiMediaClient`, cấu hình và bộ lọc an toàn RMI.
- `server`: `com.example.social_network_application.Server.Server`, tầng repository JDBC (`wavetalk`), gửi OTP qua Jakarta Mail và lưu trữ ảnh trên server.
- `client`: `com.example.social_network_application.Login.Application.Main_Application` (JavaFX, FXML, CSS sáng).

Yêu cầu môi trường:
- **JDK 21 trở lên** (trong IntelliJ chọn Project SDK = JDK 21/22/23; cấu hình Maven compiler target 21).
- **MySQL 8+** chạy tại `localhost:3306` (hoặc cấu hình qua `server.properties` / biến môi trường).

---

## 1. Khởi tạo / Nâng cấp Database MySQL
- **Với database mới**: chạy script [database/init_wavetalk.sql](database/init_wavetalk.sql) để tạo database `wavetalk` và 5 bảng: `users`, `friends`, `messages`, `posts`, `comments`.
- **Với database đã có dữ liệu**: chạy script [database/migrate_wavetalk.sql](database/migrate_wavetalk.sql). Script kiểm tra và chỉ bổ sung bảng/cột/index còn thiếu (không `DROP TABLE`, không xóa dữ liệu).

```bash
mysql -u root -p < database/init_wavetalk.sql
```
Hoặc để nâng cấp database sẵn có:
```bash
mysql -u root -p < database/migrate_wavetalk.sql
```

---

## 2. Cấu hình Server và Client
- **Server** (tuỳ chọn, đặt tại thư mục chạy server): sao chép `server.properties.example` thành `server.properties` để chỉnh:
  - `rmi.registry.port=1099`, `rmi.export.port=1100`, `rmi.hostname` (nếu chạy LAN)
  - `db.url`, `db.user`, `db.password` (hoặc dùng `WAVETALK_DB_URL`, `WAVETALK_DB_USER`, `WAVETALK_DB_PASSWORD`)
  - `mail.smtp.*` (hoặc dùng `WAVETALK_MAIL_SMTP_USERNAME`, `WAVETALK_MAIL_SMTP_PASSWORD`)
- **Client** (tuỳ chọn, đặt tại thư mục chạy client): sao chép `client.properties.example` thành `client.properties` để trỏ `host=<IP_SERVER>` và `rmi.port=1099` (mặc định `localhost:1099`).

---

## 3. Chạy trên IntelliJ IDEA
Thư mục mở project là thư mục cha chứa `.idea` và `App_Chat-master/`. Các cấu hình chạy đã sẵn sàng:
1. Chạy **server** (`com.example.social_network_application.Server.Server`, module `server`).
2. Chạy **client1** (`com.example.social_network_application.Login.Application.Main_Application`, module `client`).
3. Chạy **client2** (`com.example.social_network_application.Login.Application.Main_Application`, module `client`) để kiểm tra 2 tài khoản realtime.

---

## 4. Build và kiểm tra bằng Maven
Đặt `JAVA_HOME` tới JDK 21+ (ví dụ JDK 22/23), sau đó từ `App_Chat-master/`:
```powershell
mvn clean test-compile
mvn test
mvn -pl client javafx:run
```
