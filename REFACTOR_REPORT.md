# Báo Cáo Refactor Dự Án WaveTalk (`Social_Network_Application`)

- **Branch:** `refactor/restructure` (tách từ baseline commit `2dec9c6`)
- **Phạm vi:** Tái cấu trúc mã nguồn JavaFX + TCP Socket + MySQL theo hướng tách lớp trách nhiệm (UI, Network, Service, Controller, Handler, Repository, Constants/Protocol), giữ nguyên 100% hành vi, giao diện FXML/CSS, schema DB, public API và cấu hình build (`pom.xml`, `module-info.java`).

---

## 1. Cấu trúc thư mục trước và sau

### 1.1. Trước khi refactor (Baseline `2dec9c6`)

```text
App_Chat-master/
├── .gitignore
├── debug_voice_2025-05-06T19-17-15.167947100.wav
├── mvnw / mvnw.cmd
├── pom.xml
└── src/
    ├── main/
    │   ├── java/
    │   │   ├── module-info.java
    │   │   └── com/example/social_network_application/
    │   │       ├── PhotoPostApp.java
    │   │       ├── Client/
    │   │       │   ├── HoverEffectUtil.java
    │   │       │   ├── Controller/
    │   │       │   │   ├── ChatController.java
    │   │       │   │   ├── Chat_App_Controller.java
    │   │       │   │   └── MessageHandler.java
    │   │       │   ├── Main/
    │   │       │   │   ├── Chat_App.java
    │   │       │   │   ├── Client.java
    │   │       │   │   └── ClientApp.java
    │   │       │   ├── Model/
    │   │       │   │   ├── Client.java
    │   │       │   │   └── UserSession.java
    │   │       │   ├── Sql/
    │   │       │   │   └── sqlClient.java
    │   │       │   ├── Util/
    │   │       │   │   ├── AudioRecorder.java
    │   │       │   │   ├── AvatarManager.java
    │   │       │   │   └── FileUtils.java
    │   │       │   ├── View/
    │   │       │   │   ├── NetworkManager.java
    │   │       │   │   └── NetworkView.java
    │   │       │   └── Xu_Ly/
    │   │       │       └── Xu_Ly_SK.java
    │   │       ├── Database/
    │   │       │   └── DataBaseConnection.java
    │   │       ├── Login/
    │   │       │   ├── Application/ (Main_Application.java, Main_Application2.java, Main_Application3.java)
    │   │       │   ├── Controller/ (Controller.java)
    │   │       │   ├── Ma_Hoa/ (SHA256Example.java)
    │   │       │   ├── Mail/ (MailSender.java)
    │   │       │   ├── Sql/ (Database.java)
    │   │       │   └── Xuly/ (Xu_Ly.java)
    │   │       ├── Server/
    │   │       │   ├── Server.java
    │   │       │   ├── Controller/ (ClientController.java, MessageController.java)
    │   │       │   ├── Model/ (Client.java, Comment.java, Message.java, MessageRepository.java, Post.java)
    │   │       │   └── View/ (NetworkView.java, Save_View.java)
    │   │       └── Util/
    │   │           └── Constants.java
    │   └── resources/com/example/social_network_application/
    │       ├── Client.fxml, Login.fxml, hello-view.fxml
    │       ├── login.css, style.css
    │       └── Image/ (a.jpg, aa.png, b.jpg, c.jpg, d.jpg)
    └── test/java/com/example/social_network_application/
        └── MessagingIntegrationTest.java
```

### 1.2. Sau khi refactor (`fef766d`)

> Chú thích: `[NEW]` là file mới tạo; `[FACADE]` là file giữ nguyên public API cũ và ủy quyền sang lớp mới; các file legacy/bản cũ được giữ nguyên theo Lựa chọn A.

```text
App_Chat-master/
├── .gitignore                                (cập nhật bỏ qua .idea/)
├── REFACTOR_REPORT.md                        [NEW - báo cáo này]
├── debug_voice_2025-05-06T19-17-15.167947100.wav
├── mvnw / mvnw.cmd
├── pom.xml                                   (không đổi)
└── src/
    ├── main/
    │   ├── java/
    │   │   ├── module-info.java              (không đổi)
    │   │   └── com/example/social_network_application/
    │   │       ├── PhotoPostApp.java
    │   │       ├── Client/
    │   │       │   ├── HoverEffectUtil.java
    │   │       │   ├── Controller/
    │   │       │   │   ├── ChatController.java
    │   │       │   │   ├── Chat_App_Controller.java      (đã thu gọn còn 977 dòng)
    │   │       │   │   └── MessageHandler.java
    │   │       │   ├── Main/ (Chat_App.java, Client.java, ClientApp.java)
    │   │       │   ├── Model/ (Client.java, UserSession.java)
    │   │       │   ├── Network/
    │   │       │   │   └── ChatSocketClient.java         [NEW]
    │   │       │   ├── Service/
    │   │       │   │   └── VoiceRecorderService.java     [NEW]
    │   │       │   ├── Sql/ (sqlClient.java)
    │   │       │   ├── UI/
    │   │       │   │   ├── AvatarFactory.java            [NEW]
    │   │       │   │   ├── ChatMessageRenderer.java      [NEW]
    │   │       │   │   ├── FriendListRenderer.java       [NEW]
    │   │       │   │   ├── PostCardFactory.java          [NEW]
    │   │       │   │   ├── PostComposerFactory.java      [NEW]
    │   │       │   │   ├── ProfilePageFactory.java       [NEW]
    │   │       │   │   └── ScrollPaneHelper.java         [NEW]
    │   │       │   ├── Util/ (AudioRecorder.java, AvatarManager.java, FileUtils.java)
    │   │       │   ├── View/ (NetworkManager.java, NetworkView.java)
    │   │       │   └── Xu_Ly/
    │   │       │       └── Xu_Ly_SK.java                 [FACADE] (còn 131 dòng)
    │   │       ├── Database/ (DataBaseConnection.java)
    │   │       ├── Login/
    │   │       │   ├── Application/ (Main_Application.java, Main_Application2.java, Main_Application3.java)
    │   │       │   ├── Controller/ (Controller.java)
    │   │       │   ├── Ma_Hoa/ (SHA256Example.java)
    │   │       │   ├── Mail/ (MailSender.java)
    │   │       │   ├── Service/
    │   │       │   │   └── PasswordValidator.java        [NEW]
    │   │       │   ├── Sql/ (Database.java)
    │   │       │   └── Xuly/ (Xu_Ly.java)
    │   │       ├── Server/
    │   │       │   ├── Server.java                       (còn 88 dòng)
    │   │       │   ├── Controller/
    │   │       │   │   ├── ClientController.java
    │   │       │   │   ├── MessageController.java
    │   │       │   │   └── PostController.java           [NEW]
    │   │       │   ├── Handler/
    │   │       │   │   └── ClientSessionHandler.java     [NEW]
    │   │       │   ├── Model/
    │   │       │   │   ├── Client.java, Comment.java, Message.java, Post.java
    │   │       │   │   └── MessageRepository.java        [FACADE] (còn 91 dòng)
    │   │       │   ├── Repository/
    │   │       │   │   ├── ChatMessageRepository.java    [NEW]
    │   │       │   │   ├── FriendRepository.java         [NEW]
    │   │       │   │   └── PostRepository.java           [NEW]
    │   │       │   └── View/ (NetworkView.java, Save_View.java)
    │   │       └── Util/
    │   │           ├── Constants.java                    (bổ sung hằng số kích thước/audio/buffer)
    │   │           └── Protocol.java                     [NEW]
    │   └── resources/com/example/social_network_application/  (không đổi)
    └── test/java/com/example/social_network_application/
        └── MessagingIntegrationTest.java                      (không đổi)
```

---

## 2. Bảng ánh xạ file cũ → file mới

| File / thành phần cũ | Vai trò trước refactor | File mới / đích sau refactor | Trạng thái file cũ |
| --- | --- | --- | --- |
| Chuỗi lệnh TCP & magic numbers rải rác (`Server`, `ClientController`, `MessageController`, `Server/View/NetworkView`, `Chat_App_Controller`) | Hardcode chuỗi giao thức, cổng, kích thước ảnh, tham số audio, giới hạn file | `Util/Protocol.java` (60 dòng) & `Util/Constants.java` | Đã thay bằng hằng số `Protocol.*` / `Constants.*` |
| `Server/Model/MessageRepository.java` (499 dòng) | Trộn lẫn SQL của tin nhắn 1-1, bài viết/bình luận, và bạn bè/tìm kiếm | `Server/Repository/ChatMessageRepository.java` (81 dòng)<br>`Server/Repository/PostRepository.java` (241 dòng)<br>`Server/Repository/FriendRepository.java` (207 dòng) | Giữ làm `[FACADE]` (91 dòng), giữ 100% public static/instance method |
| `Server/Server.java` (397 dòng) | Khởi tạo socket server, vòng lặp phiên client, xử lý gói bài viết/bình luận & dispatch lệnh | `Server/Handler/ClientSessionHandler.java` (228 dòng)<br>`Server/Controller/PostController.java` (126 dòng)<br>Helper ghi gói trong `Server/Controller/MessageController.java` (293 → 218 dòng) | Còn 88 dòng (chỉ khởi tạo server & accept socket) |
| `Chat_App_Controller.java` & `Xu_Ly_SK.java` (avatar tròn + cuộn chuột ScrollPane) | Lặp logic vẽ avatar tròn/chữ cái đầu & cấu hình lăn chuột | `Client/UI/AvatarFactory.java` (51 dòng)<br>`Client/UI/ScrollPaneHelper.java` (30 dòng) | Ủy quyền sang 2 helper dùng chung |
| `Login/Controller/Controller.java` (324 dòng) | Kiểm tra hợp lệ mật khẩu trực tiếp trong controller | `Login/Service/PasswordValidator.java` (27 dòng) | Controller gọi `PasswordValidator` (còn 314 dòng) |
| `Client/Xu_Ly/Xu_Ly_SK.java` (634 dòng) | Dựng card bài viết/bình luận/sửa bài, khung đăng bài, trang cá nhân; có import chéo `Server.View.NetworkView` | `Client/UI/PostCardFactory.java` (435 dòng)<br>`Client/UI/PostComposerFactory.java` (119 dòng)<br>`Client/UI/ProfilePageFactory.java` (79 dòng) | Giữ làm `[FACADE]` (131 dòng), đã gỡ import `Server.View.NetworkView` & field thừa `out`/`networkView` |
| `Client/Controller/Chat_App_Controller.java` (ghi âm & phát WAV) | Quản lý `TargetDataLine`, header RIFF/WAV, phát `Clip` | `Client/Service/VoiceRecorderService.java` (188 dòng) | Ủy quyền qua `voiceRecorderService` |
| `Client/Controller/Chat_App_Controller.java` (dựng UI chat & bạn bè) | Dựng bong bóng text/ảnh/file/voice, hộp thoại lưu file, hàng bạn bè/lời mời, badge chưa đọc, filter, avatar header | `Client/UI/ChatMessageRenderer.java` (204 dòng)<br>`Client/UI/FriendListRenderer.java` (243 dòng) | Ủy quyền qua `messageRenderer` & `friendListRenderer` |
| `Client/Controller/Chat_App_Controller.java` (mạng TCP & `receiveLoop`) | Quản lý `Socket`, `DataInputStream`, `DataOutputStream`, `outLock`, đọc/ghi gói tin | `Client/Network/ChatSocketClient.java` (374 dòng) | Còn 977 dòng (chủ yếu gắn `@FXML`, điều phối UI & callback) |

---

## 3. Danh sách thay đổi theo từng bước (Bước 0 → Bước 8)

| Bước | Commit | Message & Nội dung chính |
| --- | --- | --- |
| **Bước 0** | `2dec9c6` | `chore: baseline before refactor` — Khởi tạo Git, bổ sung `.idea/` vào `.gitignore`, ghi nhận baseline trước refactor (`38` file nguồn chính, `5/5` test pass), tạo branch `refactor/restructure`. |
| **Bước 1** | `7a744ac` | `refactor: centralize protocol and application constants` — Tạo `Util/Protocol.java`, mở rộng `Util/Constants.java`, thay các chuỗi lệnh & hằng số rải rác ở Server và Client. |
| **Bước 2** | `d955c6e` | `refactor: split MessageRepository into domain repositories with facade` — Tách truy vấn SQL thành `ChatMessageRepository`, `PostRepository`, `FriendRepository`; giữ `MessageRepository` làm facade. |
| **Bước 3** | `ec2962c` | `refactor: extract PostController and ClientSessionHandler from Server` — Tách xử lý kết nối từng client sang `ClientSessionHandler` và nghiệp vụ bài viết/bình luận sang `PostController`; gom helper ghi gói tin trong `MessageController`; thu gọn `Server.java`. |
| **Bước 4** | `06accf4` | `refactor: extract AvatarFactory, ScrollPaneHelper, and PasswordValidator` — Tạo 3 utility/service dùng chung ở `Client/UI` và `Login/Service`. |
| **Bước 5** | `6c4ab2e` | `refactor: split Xu_Ly_SK into PostCardFactory, PostComposerFactory, and ProfilePageFactory` — Tách dựng UI bài viết, đăng bài, trang cá nhân sang `Client/UI`; giữ `Xu_Ly_SK` làm facade và gỡ import chéo `Server.View.NetworkView`. |
| **Bước 6** | `c467d7c` | `refactor: extract VoiceRecorderService from Chat_App_Controller` — Tách logic micro, WAV header và phát `Clip` sang `Client/Service/VoiceRecorderService.java`. |
| **Bước 7** | `8ea9ba2` | `refactor: extract ChatMessageRenderer and FriendListRenderer from Chat_App_Controller` — Tách render tin nhắn/lưu media và render danh sách bạn bè/badge/trạng thái sang `Client/UI`. |
| **Bước 8** | `fef766d` | `refactor: extract ChatSocketClient from Chat_App_Controller` — Tách toàn bộ TCP I/O, `outLock` và `receiveLoop` sang `Client/Network/ChatSocketClient.java` (không phụ thuộc `javafx.*`). |

---

## 4. Kết quả build và test: Baseline vs sau từng bước

Lệnh kiểm tra chuẩn sau mỗi bước: `.\mvnw.cmd clean test -B` (chạy `com.example.social_network_application.MessagingIntegrationTest` trên JVM với MySQL local).

| Thời điểm | Commit | Số file nguồn chính biên dịch | Kết quả JUnit | Ghi chú |
| --- | --- | ---: | --- | --- |
| Baseline (Bước 0) | `2dec9c6` | 38 | `5/5` pass (0 fail, 0 error, 0 skip) | `BUILD SUCCESS` |
| Sau Bước 1 | `7a744ac` | 39 | `5/5` pass (0 fail, 0 error, 0 skip) | `BUILD SUCCESS` |
| Sau Bước 2 | `d955c6e` | 42 | `5/5` pass (0 fail, 0 error, 0 skip) | `BUILD SUCCESS` |
| Sau Bước 3 | `ec2962c` | 44 | `5/5` pass (0 fail, 0 error, 0 skip) | `BUILD SUCCESS` |
| Sau Bước 4 | `06accf4` | 47 | `5/5` pass (0 fail, 0 error, 0 skip) | `BUILD SUCCESS` + User xác nhận test tay |
| Sau Bước 5 | `6c4ab2e` | 50 | `5/5` pass (0 fail, 0 error, 0 skip) | `BUILD SUCCESS` |
| Sau Bước 6 | `c467d7c` | 51 | `5/5` pass (0 fail, 0 error, 0 skip) | `BUILD SUCCESS` |
| Sau Bước 7 | `8ea9ba2` | 53 | `5/5` pass (0 fail, 0 error, 0 skip) | `BUILD SUCCESS` + User xác nhận test tay |
| Sau Bước 8 | `fef766d` | 54 | `5/5` pass (0 fail, 0 error, 0 skip) | `BUILD SUCCESS` + User xác nhận test tay |

---

## 5. Bug và vấn đề bảo mật phát hiện nhưng KHÔNG sửa

Theo nguyên tắc không đổi hành vi/không tự ý sửa bug trong đợt refactor, các vấn đề sau chỉ được ghi nhận lại:

1. **Thông tin nhạy cảm (credentials) hardcode trong mã nguồn:**
   - `Login/Mail/MailSender.java`: hardcode địa chỉ Gmail (`fromEmail`) và App Password Gmail (`appPassword`) trực tiếp trong class.
   - `Database/DataBaseConnection.java` (và các lớp kết nối SQL khác): hardcode URL `jdbc:mysql://localhost:3306/wavetalk`, user `root`, password rỗng trong code thay vì đọc từ biến môi trường/file cấu hình ngoài.
2. **Băm mật khẩu bằng SHA-256 không có salt:**
   - `Login/Ma_Hoa/SHA256Example.java` tính SHA-256 trực tiếp trên chuỗi mật khẩu không kèm salt và không dùng key-stretching (dễ bị dò bằng rainbow table).
3. **Server tin tưởng hoàn toàn danh tính client tự khai báo & không mã hóa đường truyền:**
   - Khi kết nối TCP, `ClientSessionHandler` nhận trực tiếp `userId` và `username` từ client gửi lên mà không xác thực session/token từ bước đăng nhập; bất kỳ socket nào biết `userId` đều có thể gửi gói tin mạo danh.
   - Kết nối TCP thuần dùng `Socket` không qua TLS.
4. **Đường dẫn ảnh lưu theo đường dẫn tuyệt đối trên ổ đĩa local:**
   - `picture` của bài viết và `urlAvatar` lưu đường dẫn tuyệt đối trên máy người đăng (ví dụ `C:\...`), nên nếu chạy Client trên 2 máy tính vật lý khác nhau sẽ không đọc được tệp ảnh của nhau.
5. **Một số nút / chức năng giao diện chưa hoàn thiện logic:**
   - Nút `"Chỉnh sửa thông tin"` trong `ProfilePageFactory` (trước đây ở `Xu_Ly_SK`) chỉ dựng nút UI, chưa gắn sự kiện mở hộp thoại cập nhật hồ sơ.
   - Chat tổng (`TONG`, `TONG_IMAGE`, `TONG_FILE`, `TONG_VOICE`) chỉ broadcast tức thời cho client đang online, chưa lưu lịch sử vào DB như chat 1-1.
6. **An toàn kích thước mảng byte & luồng JavaFX:**
   - `ChatSocketClient.readBinaryPayload()` thực hiện `new byte[(int) size]` từ `long size` mà chưa kiểm tra cận trên (`Constants.MAX_FILE_SIZE` hoặc `Integer.MAX_VALUE`), có nguy cơ tràn `int` hoặc `OutOfMemoryError` nếu nhận gói hỏng.
   - Ở nhánh nhận `POST` và `POST_TCN` (`Chat_App_Controller.createPacketListener`), các node bài viết được tạo qua `Xu_Ly_SK.createPostView(...)` trên luồng nền trước khi đưa vào `Platform.runLater(...)`; tuy hiện tại không văng ngoại lệ khi chưa gắn vào `Scene`, theo chuẩn JavaFX nên tạo toàn bộ node UI trên FX Application Thread.
7. **Cảnh báo auto-module của Maven:**
   - `maven-compiler-plugin` cảnh báo `mysql-connector-j-9.1.0.jar` và `fontawesomefx-8.2.jar` là filename-based automodules trong `module-info.java`.

---

## 6. Những việc cần con người quyết định

### 6.1. Danh sách file thừa / bản cũ đang giữ nguyên (theo Lựa chọn A)

| Đường dẫn | Ghi chú hiện trạng | Đề xuất xử lý |
| --- | --- | --- |
| `src/main/java/com/example/social_network_application/Client/HoverEffectUtil.java` | Lớp tiện ích hover cũ không còn nơi gọi | Kiểm tra lại tham chiếu FXML/runtime rồi xóa hoặc dọn vào archive |
| `src/main/java/com/example/social_network_application/Client/Sql/sqlClient.java` | Code truy vấn SQL cũ phía client | Xác nhận không còn dùng ở bản mới rồi gỡ bỏ |
| `src/main/java/com/example/social_network_application/Server/View/Save_View.java` | Bản view cũ phía server | Xem xét xóa nếu không còn tham chiếu |
| `src/main/java/com/example/social_network_application/Login/Xuly/Xu_Ly.java` | Lớp xử lý cũ của luồng Login | Kiểm tra `Login.fxml` / `Main_Application*` trước khi xóa |
| `src/main/java/com/example/social_network_application/Client/View/NetworkView.java` | Giao diện mạng bản cũ phía client | Xác nhận không còn dùng rồi xóa |
| `src/main/java/com/example/social_network_application/Client/Controller/MessageHandler.java` | Handler tin nhắn bản cũ | Xem xét xóa khi đã dùng `ChatMessageRenderer` & `ChatSocketClient` |
| `src/main/java/com/example/social_network_application/Client/View/NetworkManager.java` | Lớp quản lý mạng cũ phía client | Xem xét xóa khi đã có `ChatSocketClient` |
| `src/main/java/com/example/social_network_application/Client/Util/AudioRecorder.java` | Lớp ghi âm cũ không được `Chat_App_Controller` gọi | Xóa sau khi xác nhận `VoiceRecorderService` thay thế hoàn toàn |
| `src/main/java/com/example/social_network_application/Client/Util/FileUtils.java` | Tiện ích file bản cũ | Xem xét xóa nếu không dùng |
| `src/main/java/com/example/social_network_application/Client/Controller/ChatController.java` | Controller chat cũ (song song với `Chat_App_Controller`) | Kiểm tra không gắn vào FXML chính rồi xóa |
| `src/main/resources/com/example/social_network_application/Client.fxml` | Giao diện FXML cũ (ứng dụng chính đang dùng `hello-view.fxml`) | Xóa cùng `ChatController.java` nếu không dùng |
| `src/main/java/com/example/social_network_application/Client/Main/Client.java` | Entry point/test cũ phía client (song song với `ClientApp.java` / `Main_Application*.java`) | Thống nhất giữ 1–2 entry point chính, bỏ bớt launcher trùng |
| `src/main/java/com/example/social_network_application/Client/Util/AvatarManager.java` | Quản lý avatar bản cũ | Xem xét xóa khi đã có `AvatarFactory` |
| `src/main/java/com/example/social_network_application/PhotoPostApp.java` | Demo thử nghiệm độc lập ngoài luồng chính | Xóa hoặc chuyển ra thư mục scratch/demo |
| `debug_voice_2025-05-06T19-17-15.167947100.wav` | File âm thanh debug còn sót ở thư mục gốc | Xóa khỏi repo và thêm `*.wav` debug nếu cần |

*(Ngoài ra, hai lớp facade `Client/Xu_Ly/Xu_Ly_SK.java` và `Server/Model/MessageRepository.java` có thể giữ dài hạn để tương thích ngược hoặc chuyển toàn bộ caller sang dùng trực tiếp `Client.UI.*` / `Server.Repository.*` ở đợt sau.)*

### 6.2. Bảng số dòng trước / sau của các file lớn

Đo chính xác bằng `git show 2dec9c6:<file>` (trước refactor) và `(Get-Content <file>).Count` (sau Bước 8):

| File | Trước (`2dec9c6`) | Sau (`fef766d`) | Chênh lệch |
| --- | ---: | ---: | ---: |
| `Client/Controller/Chat_App_Controller.java` | 1702 | 977 | -725 dòng (-42.6%) |
| `Client/Xu_Ly/Xu_Ly_SK.java` | 634 | 131 | -503 dòng (-79.3%) |
| `Server/Model/MessageRepository.java` | 499 | 91 | -408 dòng (-81.8%) |
| `Server/Server.java` | 397 | 88 | -309 dòng (-77.8%) |
| `Server/Controller/MessageController.java` | 293 | 218 | -75 dòng (-25.6%) |
| `Login/Controller/Controller.java` | 324 | 314 | -10 dòng (-3.1%) |

### 6.3. Đề xuất các bước refactor tiếp theo (cho đợt riêng — chưa thực hiện)

1. **Tiếp tục chia nhỏ `Chat_App_Controller.java` (977 dòng):** Tách các khối điều phối sự kiện lớn (`createPacketListener`, xử lý tab Bạn bè, tab Bài viết/Trang cá nhân, gửi media) thành các presenter/service theo tính năng để `Chat_App_Controller` chỉ làm cầu nối FXML (~200–300 dòng), đồng thời dời việc dựng node bài viết (`createPostView`) vào hẳn bên trong `Platform.runLater`.
2. **Loại bỏ dần các facade trung gian (`Xu_Ly_SK`, `MessageRepository`):** Khi không còn nhu cầu giữ API cũ, cho `Chat_App_Controller` gọi trực tiếp `PostCardFactory` / `PostComposerFactory` / `ProfilePageFactory` và cho `Server` gọi trực tiếp `ChatMessageRepository` / `PostRepository` / `FriendRepository`.
3. **Chuẩn hóa tên package/class và `module-info.java`:** Chuyển tên package có chữ hoa/tiếng Việt không dấu (`Client.Xu_Ly`, `Login.Ma_Hoa`, `Database`...) sang quy ước chữ thường chuẩn Java, đồng bộ cập nhật `module-info.java` và thuộc tính `fx:controller` trong FXML.
4. **Mở rộng test tự động cho tầng Client & Repository:** Viết unit test cho `ChatSocketClient` (giả lập stream), `VoiceRecorderService` (kiểm tra WAV header/RIFF), `PasswordValidator`, và tách DB test riêng biệt thay vì dùng chung database `wavetalk`.
5. **Đợt xử lý bảo mật & hạ tầng media riêng:** Di chuyển mật khẩu Gmail/DB ra biến môi trường hoặc file cấu hình bị ignore, đổi `SHA256Example` sang BCrypt/Argon2 kèm salt, bổ sung token xác thực sau đăng nhập trên TCP, và truyền/lưu file ảnh qua Server thay vì dùng đường dẫn ổ đĩa cục bộ.
