# Báo Cáo Chuyển Nghiệp Vụ Xác Thực Sang Server (`AUTH_MIGRATION_REPORT.md`)

- **Branch:** `feature/server-side-auth` (tách từ `master` tại tag `v-after-refactor` / `e28dec0`)
- **Mục tiêu:** Chuyển toàn bộ nghiệp vụ đăng nhập, đăng ký, gửi OTP, xác minh OTP, quên/đổi mật khẩu, băm mật khẩu (SHA-256) và truy cập DB/Mail sang phía Server; Client chỉ giao tiếp qua TCP Socket, sẵn sàng cho mô hình chạy qua mạng LAN mà không giữ kết nối MySQL hay thông tin SMTP.

---

## 1. Sơ đồ luồng xác thực trước và sau

### 1.1. Trước khi chuyển đổi

```text
[Client FX: Login/Controller/Controller]
   │
   ├──(Login / Check Exists / Register / Update Password)
   │      ├── băm mật khẩu trực tiếp bằng SHA256Example.toSHA256()
   │      └── gọi Login/Sql/Database ──► DataBaseConnection ──► [MySQL: wavetalk]
   │
   └──(Quên mật khẩu)
          ├── gọi Login/Sql/Database.getEmailByUsername() ──► [MySQL]
          ├── gọi Login/Mail/MailSender.sendPasswordResetEmail() ──► [Gmail SMTP]
          └── giữ OTP trong biến cục bộ Controller (so khớp tại Client)
```

### 1.2. Sau khi chuyển đổi (`feature/server-side-auth`)

```text
[Client FX: Login/Controller/Controller]
   │  (luồng nền + Platform.runLater, disable nút khi đang gửi)
   ▼
[Login/Network/AuthClient] ◄── [Client/Config/ServerConfig]
   │                           (-Dwavetalk.host/port hoặc client.properties, mặc định localhost:1234)
   │ TCP Socket ngắn (connect/read timeout), mở đầu bằng Protocol.AUTH_PREFIX ("__AUTH__")
   ▼
[Server/Handler/ClientSessionHandler]
   ├── Nếu firstToken != AUTH_PREFIX ──► luồng phiên Chat/Post/Friend cũ (giữ nguyên 100%)
   └── Nếu firstToken == AUTH_PREFIX ──► [Server/Controller/AuthController]
                                              ├── AuthRateLimiter (5 lần sai/1 phút -> chặn IP 1 phút)
                                              ├── PasswordValidator + SHA256Example (chạy trên Server)
                                              ├── AuthRepository ──► DataBaseConnection ──► [MySQL: wavetalk]
                                              ├── OtpService (RAM Server, TTL 5 phút OTP + 5 phút reset)
                                              └── MailService ──► [Gmail SMTP]
```

*(Sau khi đăng nhập/đăng ký thành công, Client nhận `UserInfo(id, username, email, avatarUrl)`, nạp vào `UserSession` rồi mở màn hình chính `hello-view.fxml` để `ChatSocketClient` kết nối phiên chat tới `ServerConfig.getHost():ServerConfig.getPort()`.)*

---

## 2. Danh sách gói tin mới và định dạng

Tất cả gói tin xác thực khai báo trong `Util/Protocol.java`, dùng kết nối TCP ngắn, chuỗi đầu tiên luôn là `Protocol.AUTH_PREFIX = "__AUTH__"`. Phía Server dùng `AuthController.readBoundedUTF` giới hạn `1024` byte/trường (`2048` byte cho `avatarUrl`) và `socket.setSoTimeout(10_000)` ms để tránh treo thread hoặc cấp phát bộ nhớ quá lớn; Client dùng connect timeout `5_000` ms, read timeout `10_000` ms (`20_000` ms cho `AUTH_SEND_OTP`).

| Lệnh (`Protocol.*`) | Client → Server (thứ tự trường UTF/giá trị) | Server → Client (thứ tự đọc) | Mã kết quả (`code`) |
| --- | --- | --- | --- |
| `AUTH_LOGIN` | `AUTH_PREFIX`, `AUTH_LOGIN`, `loginInput`, `password` | `boolean ok`, `code`, `message` *(nếu `ok`: `userId`, `username`, `email`, `avatarUrl`)* | `OK`, `INVALID_CREDENTIALS`, `INVALID_INPUT`, `RATE_LIMITED`, `SERVER_ERROR` |
| `AUTH_CHECK_EXISTS` | `AUTH_PREFIX`, `AUTH_CHECK_EXISTS`, `username`, `email` | `boolean ok`, `code`, `message`, `boolean exists` | `OK`, `USER_EXISTS`, `INVALID_INPUT`, `SERVER_ERROR` |
| `AUTH_REGISTER` | `AUTH_PREFIX`, `AUTH_REGISTER`, `username`, `password`, `email`, `avatarUrl` | `boolean ok`, `code`, `message` *(nếu `ok`: `userId`, `username`, `email`, `avatarUrl`)* | `OK`, `USER_EXISTS`, `INVALID_INPUT`, `SERVER_ERROR` |
| `AUTH_SEND_OTP` | `AUTH_PREFIX`, `AUTH_SEND_OTP`, `loginInput` | `boolean ok`, `code`, `message` *(nếu `ok`: `email`)* | `OK`, `USER_NOT_FOUND`, `MAIL_ERROR`, `INVALID_INPUT`, `SERVER_ERROR` |
| `AUTH_VERIFY_OTP` | `AUTH_PREFIX`, `AUTH_VERIFY_OTP`, `email`, `otp` | `boolean ok`, `code`, `message` | `OK`, `INVALID_OTP`, `OTP_EXPIRED`, `RATE_LIMITED`, `INVALID_INPUT` |
| `AUTH_RESET_PASSWORD` | `AUTH_PREFIX`, `AUTH_RESET_PASSWORD`, `email`, `newPassword` | `boolean ok`, `code`, `message` | `OK`, `INVALID_OTP`, `OTP_EXPIRED`, `INVALID_INPUT`, `SERVER_ERROR` |

---

## 3. Bảng file thay đổi / thêm mới / giữ nguyên

| File | Trạng thái | Mô tả thay đổi / vai trò |
| --- | --- | --- |
| `.gitignore` | Cập nhật | Bổ sung `client.properties` (không commit cấu hình IP cục bộ) |
| `client.properties.example` | Thêm mới | Mẫu file cấu hình `host=localhost`, `port=1234` cho Client |
| `Util/Protocol.java` | Cập nhật | Thêm `AUTH_PREFIX`, 6 lệnh `AUTH_*`, 10 mã kết quả `AUTH_*` |
| `Util/Constants.java` | Cập nhật | Thêm timeout socket auth, giới hạn byte chuỗi auth, `OTP_EXPIRY_MILLIS = 5 phút`, ngưỡng rate limit |
| `Client/Config/ServerConfig.java` | Thêm mới | Đọc `host`/`port` theo thứ tự `-Dwavetalk.*` → `client.properties` → mặc định `localhost:1234` |
| `Client/Controller/Chat_App_Controller.java` | Cập nhật | Kết nối chat qua `ServerConfig.getHost()` & `ServerConfig.getPort()` |
| `Client/Network/ChatSocketClient.java` | Cập nhật | Cập nhật log lỗi kết nối hiển thị động `host + ":" + port` |
| `Server/Repository/AuthRepository.java` | Thêm mới | Truy vấn MySQL bảng `users` cho toàn bộ thao tác xác thực (trả về `UserRecord`) |
| `Server/Service/OtpService.java` | Thêm mới | Sinh OTP 6–8 ký tự, lưu RAM theo email, kiểm soát TTL 5 phút cho cả bước verify và reset |
| `Server/Service/MailService.java` | Thêm mới | Interface gửi OTP kèm implementation Gmail SMTP phía Server (tách để mock trong test) |
| `Server/Service/AuthRateLimiter.java` | Thêm mới | Giới hạn tối đa 5 lần sai/1 phút theo IP cho `AUTH_LOGIN` & `AUTH_VERIFY_OTP`, chặn 1 phút |
| `Server/Controller/AuthController.java` | Thêm mới | Xử lý 6 lệnh auth, đọc chuỗi có giới hạn độ dài, kiểm tra mật khẩu, băm SHA-256 trên Server |
| `Server/Handler/ClientSessionHandler.java` | Cập nhật | Kiểm tra `Protocol.AUTH_PREFIX` ở token đầu tiên để rẽ nhánh sang `AuthController` |
| `Server/Server.java` | Cập nhật | Khởi tạo `AuthController` và thêm constructor overload cho phép inject `MailService` khi test |
| `Login/Network/AuthClient.java` | Thêm mới | Gửi/nhận các gói `AUTH_*` qua TCP với connect/read timeout |
| `Login/Controller/Controller.java` | Cập nhật | Gỡ `Database`, `MailSender`, `SHA256Example`; gọi `AuthClient` trên luồng nền + `Platform.runLater` |
| `src/test/.../OtpServiceTest.java` | Thêm mới | 5 unit test cho `OtpService` (TTL, verify, reset 1 lần) và `AuthRateLimiter` |
| `src/test/.../AuthIntegrationTest.java` | Thêm mới | 5 integration test qua TCP + MySQL `wavetalk` + `MailService` mock (tự dọn DB sau mỗi test) |
| `AUTH_MIGRATION_REPORT.md` | Thêm mới | Báo cáo tổng kết chuyển xác thực sang Server |

*(Không thay đổi `pom.xml`, `module-info.java`, `.fxml`, `.css`, `MessagingIntegrationTest.java`, và không xóa bất kỳ file cũ nào.)*

---

## 4. Kết quả build và test trước vs sau

Lệnh kiểm tra sau mỗi bước: `.\mvnw.cmd clean test -B`.

| Giai đoạn | Commit | File nguồn chính biên dịch | Kết quả JUnit | Ghi chú |
| --- | --- | ---: | --- | --- |
| Baseline (`master`) | `e28dec0` | 54 | `5/5` (`MessagingIntegrationTest`) | `BUILD SUCCESS` |
| Bước 1 | `d0129bb` | 55 | `5/5` (`MessagingIntegrationTest`) | `BUILD SUCCESS` |
| Bước 2 | `e51fa6b` | 59 | `10/10` (`Messaging` 5/5, `OtpService` 5/5) | `BUILD SUCCESS` |
| Bước 3 | `67d88e5` | 60 | `10/10` | `BUILD SUCCESS` |
| Bước 4 | `b669d3d` | 61 | `10/10` | `BUILD SUCCESS` + User test tay xác nhận OK |
| Bước 5 | `5a76a5e` | 61 | `15/15` (`AuthIntegration` 5/5, `Messaging` 5/5, `OtpService` 5/5) | `BUILD SUCCESS`, 0 lỗi |

---

## 5. Những chỗ Client còn tham chiếu DB hoặc Mail và lý do

Kết quả kiểm tra toàn bộ cây `Client/` và `Login/`:
- **Trong toàn bộ luồng chạy chính của Client/Login** ([Controller.java](file:///c:/Inteliji%20Java/App_Chat-master/App_Chat-master/src/main/java/com/example/social_network_application/Login/Controller/Controller.java), [AuthClient.java](file:///c:/Inteliji%20Java/App_Chat-master/App_Chat-master/src/main/java/com/example/social_network_application/Login/Network/AuthClient.java), [ServerConfig.java](file:///c:/Inteliji%20Java/App_Chat-master/App_Chat-master/src/main/java/com/example/social_network_application/Client/Config/ServerConfig.java), [Chat_App_Controller.java](file:///c:/Inteliji%20Java/App_Chat-master/App_Chat-master/src/main/java/com/example/social_network_application/Client/Controller/Chat_App_Controller.java), [ChatSocketClient.java](file:///c:/Inteliji%20Java/App_Chat-master/App_Chat-master/src/main/java/com/example/social_network_application/Client/Network/ChatSocketClient.java), `Client/UI/*`, `Client/Service/*`): **0 tham chiếu** tới `java.sql.*`, `DataBaseConnection`, `Login.Sql.Database`, `MailSender`, `jakarta.mail.*` hay `SHA256Example`.
- **Chỉ còn tồn tại trong 4 file cũ giữ nguyên theo nguyên tắc không xóa file:**
  1. `Client/Sql/sqlClient.java`: class cũ không có nơi gọi.
  2. `Login/Sql/Database.java`: class truy cập DB cũ, hiện không còn nơi nào gọi.
  3. `Login/Mail/MailSender.java`: class gửi mail SMTP cũ, hiện không còn nơi nào gọi ở luồng chính (`Server` đã dùng `Server/Service/MailService.java`).
  4. `Login/Ma_Hoa/SHA256Example.java`: giữ nguyên vị trí cũ để không đổi cấu trúc class đang có, hiện **chỉ được gọi từ phía Server** (`Server/Controller/AuthController.java`).
- **Trong `module-info.java`:** giữ nguyên `requires java.sql;` và `requires jakarta.mail;` vì dự án hiện đang là một module Maven dùng chung cho cả Server và Client.

---

## 6. Vấn đề phát hiện nhưng chưa sửa

1. **Thông tin nhạy cảm vẫn hardcode ở phía Server:**
   - `Server/Service/MailService.java` (và file cũ `Login/Mail/MailSender.java`) vẫn chứa trực tiếp email/App Password Gmail; `Database/DataBaseConnection.java` vẫn hardcode URL MySQL, user `root`, password rỗng.
2. **Thuật toán băm mật khẩu SHA-256 không có salt:**
   - Theo nguyên tắc tương thích tài khoản cũ, vẫn giữ SHA-256 trần ở `AuthController` (chưa nâng cấp sang BCrypt/Argon2).
3. **Kênh TCP chưa mã hóa (không TLS) & phiên chat chưa xác thực session token:**
   - Mật khẩu trong gói `AUTH_LOGIN` / `AUTH_REGISTER` / `AUTH_RESET_PASSWORD` truyền dưới dạng plaintext qua TCP thuần giữa Client và Server.
   - Khi mở kết nối phiên chat, `ClientSessionHandler` vẫn tin `id` và `username` do Client tự khai báo, chưa đối chiếu session token do bước đăng nhập cấp.
4. **Ảnh đại diện và ảnh bài viết vẫn lưu đường dẫn ổ đĩa cục bộ (`C:/...`):**
   - Trong `Login/Controller/Controller.java` (`button_Add_Picture`) và đăng/sửa bài viết, chuỗi lưu vào DB là đường dẫn file trên máy người dùng gửi lên; khi chạy nhiều Client trên các máy khác nhau qua LAN, Client khác sẽ không đọc được ảnh đó.
5. **Một số điểm UI/phụ thuộc module khác:**
   - Nếu đăng ký/reset bị lỗi kết nối khi đang ở màn hình phụ (`pane_Avatar` hoặc `pane_Otp`), người dùng ở lại pane đó để bấm thử lại (chưa có nút quay về ở `pane_Avatar` theo thiết kế gốc của `Login.fxml`).
   - `Client/Controller/ChatController.java` (file cũ không dùng) vẫn chứa `new Socket("localhost", 1234)`.
   - Maven tiếp tục cảnh báo `mysql-connector-j-9.1.0.jar` và `fontawesomefx-8.2.jar` là automodules.

---

## 7. Việc cần con người quyết định tiếp theo

1. **Bước 3 (rất cần cho chạy LAN thật) — Upload & lưu trữ ảnh/avatar lên Server:**
   - Hiện avatar khi đăng ký và ảnh bài viết chỉ gửi chuỗi đường dẫn local (`C:/...`).
   - **Đề xuất:** Khi đăng ký/đăng bài/sửa bài, Client gửi bytes ảnh qua TCP lên Server; Server lưu vào thư mục media (ví dụ `server-data/uploads/`) với tên file duy nhất và trả URL/ID ảnh cho các Client tải về qua socket (hoặc cache cục bộ trên Client).
2. **Bảo mật phiên chat & đường truyền:**
   - Khi `AUTH_LOGIN` / `AUTH_REGISTER` thành công, Server sinh `sessionToken` ngẫu nhiên (TTL theo phiên) để `ChatSocketClient` gửi kèm khi mở kết nối chat, ngăn giả mạo `userId`.
   - Cân nhắc chuyển mật khẩu cũ sang BCrypt/Argon2 (nâng cấp dần mỗi lần user đăng nhập thành công) và bọc TLS (`SSLServerSocket` / `SSLSocket`) nếu chạy ngoài mạng tin cậy.
3. **Tách cấu hình nhạy cảm ra môi trường / file ngoài cho Server:**
   - Đọc cấu hình MySQL và Gmail SMTP của Server từ biến môi trường hoặc `server.properties` (thêm vào `.gitignore`) thay vì hardcode trong mã nguồn.
4. **Tách build/module Client và Server riêng (khi đóng gói phân phối LAN):**
   - Tách thành multi-module Maven (`common`, `server`, `client`) hoặc 2 profile build riêng để bản Client gửi cho người dùng cuối không đóng gói kèm driver MySQL, `DataBaseConnection`, `MailService`, hay các file legacy (`sqlClient.java`, `Login/Sql/Database.java`, `Login/Mail/MailSender.java`).
5. **Giao diện nhập IP Server (tùy chọn):**
   - Hiện Client đã cấu hình IP được bằng `client.properties` hoặc `-Dwavetalk.host=...` mà không sửa UI. Nếu muốn người dùng phổ thông nhập IP trực tiếp trên màn hình Login, cần quyết định bổ sung ô nhập/hộp thoại cấu hình vào `Login.fxml`.
