# Báo Cáo Chuyển Đổi Tầng Vận Chuyển Sang Java RMI (`feature/rmi`)

Báo cáo tổng kết quá trình thay thế tầng vận chuyển TCP Socket tự viết sang **Java RMI** (có `sessionToken`, `ClientCallback` đẩy realtime, `ObjectInputFilter` và timeout socket factory) cho dự án **WaveTalk** trên nhánh `feature/rmi` (tách từ `master` tại tag `v-after-jpackage`, commit `5df30c9`).

---

## 1. Sơ đồ luồng trước và sau

### Trước (TCP Socket tự viết — `DataInputStream` / `DataOutputStream`)
```text
+--------------------+    TCP Socket (cổng 1234)     +------------------------------+
| Client (JavaFX UI) |------------------------------>| ServerSocket (cổng 1234)     |
|                    |  - AuthClient (kết nối ngắn)  |  -> ClientSessionHandler     |
| - Login Controller |  - MediaClient (kết nối ngắn) |     - "__AUTH__" -> AuthCtrl |
| - Chat Controller  |  - ChatSocketClient (1 socket |     - "__MEDIA__" -> Media   |
|                    |    dài nhận mọi gói đẩy về)   |     - Chat + tin userId gán  |
+--------------------+                               |       trực tiếp theo socket  |
                                                     +------------------------------+
```

### Sau (Java RMI + `sessionToken` + `ClientCallback`)
```text
+--------------------+   RMI Registry :1099 & Services :1100   +-----------------------------------+
| Client (JavaFX UI) |---------------------------------------->| RmiServer (java.rmi.server.host)  |
|                    | 1) RmiAuthClient -> AuthService         | - Registry :1099 (TrackingSSF)    |
| - UserSession      |    login/register -> nhận sessionToken  | - AuthServiceImpl  :1100 (filter) |
|   (lưu sessionToken| 2) RmiMediaClient -> MediaService       | - MediaServiceImpl :1100 (filter) |
|    in-memory)      |    upload(sessionToken, ...) / download | - ChatServiceImpl  :1100 (filter) |
|                    | 3) ChatRmiClient -> ChatService         | - SessionRegistry (multi-device)  |
| - ClientCallback   |<----------------------------------------| - Async per-session dispatch queue|
|   (cổng 0 mặc định)|   Callback đẩy realtime + ping/heartbeat| - Heartbeat reaper (20s / 65s)    |
+--------------------+   (UnicastRemoteObject.unexport on exit)+-----------------------------------+
```

**Điểm khác biệt kiến trúc chính:**
1. **`sessionToken` (256-bit `SecureRandom` Base64URL):** cấp khi `login` / `register` / `registerWithAvatar`, lưu trong `SessionRegistry` phía Server và `UserSession` phía Client; mọi thao tác chat, bài viết, bạn bè và upload media bắt buộc phải gửi kèm `sessionToken` hợp lệ thay vì tin `userId` client tự khai.
2. **Đa thiết bị đồng thời (`multi-device`):** một `userId` có thể đăng nhập nhiều phiên cùng lúc; sự kiện đẩy realtime gửi tới **tất cả** phiên đang mở của `userId` đó, và chỉ phát trạng thái offline tới bạn bè khi phiên cuối cùng ngắt kết nối hoặc chết callback.
3. **Đẩy realtime bất đồng bộ + dọn callback hỏng:** mỗi phiên có hàng đợi gửi FIFO riêng nên một client nghẽn/rút mạng không làm treo người gửi; `RemoteException` khi đẩy callback tự động gỡ phiên hỏng. Khi Client đăng xuất hoặc đóng cửa sổ, `ChatRmiClient.disconnect()` gọi `UnicastRemoteObject.unexportObject(callbackImpl, true)` để không còn tiến trình chạy ngầm.

---

## 2. Bảng ánh xạ gói tin cũ → phương thức RMI, DTO & bộ lọc an toàn

### 2.1. `AuthService` (`WaveTalkAuthService`)
| Lệnh TCP cũ (`Protocol`) | Phương thức RMI | Kết quả trả về (`Serializable`) |
|---|---|---|
| `AUTH_LOGIN` | `login(loginInput, password)` | `AuthResponseDto` (kèm `UserInfoDto` & `sessionToken`) |
| `AUTH_CHECK_EXISTS` | `checkExists(username, email)` | `AuthResponseDto` (`exists`) |
| `AUTH_REGISTER` | `register(username, password, email, avatarUrl)` | `AuthResponseDto` (kèm `sessionToken`) |
| `AUTH_REGISTER_WITH_AVATAR` | `registerWithAvatar(username, password, email, fileName, bytes)` | `AuthResponseDto` (kèm `sessionToken`) |
| `AUTH_SEND_OTP` | `sendOtp(loginInput)` | `AuthResponseDto` (`email`) |
| `AUTH_VERIFY_OTP` | `verifyOtp(email, otp)` | `AuthResponseDto` |
| `AUTH_RESET_PASSWORD` | `resetPassword(email, newPassword)` | `AuthResponseDto` |

*Quy tắc giữ nguyên:* OTP TTL 5 phút, băm SHA-256 ở Server, rate limit 5 lần sai/1 phút theo `RemoteServer.getClientHost()`, giới hạn chuỗi và ảnh 5 MB, dọn file avatar nếu đăng ký DB lỗi, không log mật khẩu rõ/OTP.

### 2.2. `MediaService` (`WaveTalkMediaService`)
| Lệnh TCP cũ (`Protocol`) | Phương thức RMI | Kết quả trả về (`Serializable`) |
|---|---|---|
| `MEDIA_UPLOAD` | `upload(sessionToken, originalFileName, data)` | `MediaUploadResponseDto` (`mediaId`) |
| `MEDIA_DOWNLOAD` | `download(mediaId)` | `MediaDownloadResponseDto` (`data`) |

*Quy tắc giữ nguyên + siết thêm:* kiểm tra `sessionToken` qua `SessionRegistry` khi upload (`MEDIA_UNAUTHORIZED`), giới hạn 5 MB, whitelist đuôi + magic bytes, sinh UUID + chống path traversal, `Semaphore(16)`, rate limit upload 30/phút & download 180/phút theo IP.

### 2.3. `ChatService` (`WaveTalkChatService`) & `ClientCallback`
| Nhóm lệnh TCP cũ | Phương thức `ChatService` | Đẩy realtime (`ClientCallback`) / Trả về |
|---|---|---|
| Handshake / `DISCONNECT` / Ping | `registerSession(token, ClientCallback)`, `disconnect(token)`, `ping(token)` | `ClientCallback.ping()` |
| `MESSAGE`, `IMAGE`, `FILE`, `VOICE` | `sendPrivateText/Image/File/Voice(token, receiverId, ...)` | `onPrivateText/Image/File/Voice(...)` (≤ 10 MB) |
| `GET_MESSAGES` | `getMessages(token, partnerId)` | Trả về `List<HistoryMessageDto>` |
| `TONG`, `TONG_IMAGE/FILE/VOICE/EMOJI` | `sendPublicText/Image/File/Voice/Emoji(token, ...)` | `onPublicText/Image/File/Voice/Emoji(...)` (≤ 10 MB) |
| `GET_FRIENDS`, `GET_CLIENTS`, `GET_FRIEND_REQUESTS`, `GET_SUGGESTED_FRIENDS`, `SEARCH_USERS` | `getFriends`, `getOnlineClients`, `getFriendRequests`, `getSuggestedFriends`, `searchUsers` | Trả về `List<FriendEntryDto>` / `List<UserSummaryDto>` |
| `ADD_FRIEND`, `ACCEPT_FRIEND`, `REJECT_FRIEND`, `REMOVE_FRIEND` | `addFriend`, `acceptFriend`, `rejectFriend`, `removeFriend` | `onNewFriendRequest`, `onFriendAccepted`, `onFriendRemoved`, `onFriendList`, `onSuggestedFriends`, `onFriendStatus` |
| `GET_POST`, `POST_TCN`, `PHAT_POST`, `ADD_COMMENT`, `EDIT_POST`, `DELETE_POST` | `getAllPosts`, `getUserPosts`, `addPost`, `addComment`, `editPost`, `deletePost` | Trả về `List<PostDto>` / đẩy `onNewComment`, `onPostEdited`, `onPostDeleted`, `onServerError` |

### 2.4. An toàn tuần tự hóa (`RmiSerialFilter` & `TimeoutRMIClientSocketFactory`)
- **Whitelist `ObjectInputFilter` (`RmiSerialFilter`):** chỉ cho phép các `record` trong `Rmi.Dto.*`, `java.lang.String`/`Boolean`/`Integer`/`Long`/`Record`/`Object`, `ArrayList`/`CollSer`/`ImmutableCollections`, `Object[]` (`≤ 50_000`) và `byte[]` (`≤ 6 MB` cho Auth/Media, `≤ 11 MB` cho Chat/Callback). Riêng `chatFilter()` cho phép proxy stub của `ClientCallback` (`Proxy`, `RemoteObjectInvocationHandler`, `RemoteObject`, `TimeoutRMIClientSocketFactory`). Mọi lớp khác bị `REJECTED`.
- **Timeout socket:** `TimeoutRMIClientSocketFactory` đặt connect timeout `5s`, read timeout `15s` (Chat/Media/Callback) và `25s` (Auth dùng chung cổng export `1100` để đủ thời gian gửi mail SMTP).

---

## 3. Cấu hình cổng, địa chỉ LAN & Firewall

| Phía chạy | Tham số / Khóa cấu hình | Mặc định | Ghi chú |
|---|---|---|---|
| **Server** | `rmi.registry.port` / `-Dwavetalk.rmi.registry.port` | `1099` | RMI Registry (`TrackingRMIServerSocketFactory`) |
| **Server** | `rmi.export.port` / `-Dwavetalk.rmi.export.port` | `1100` | Cả 3 service dùng chung `TimeoutRMIClientSocketFactory` nên ghép kênh trên 1 cổng TCP `1100` |
| **Server** | `rmi.hostname` / `-Djava.rmi.server.hostname` / `-Dwavetalk.server.hostname` | Tự dò IPv4 LAN | Bỏ qua adapter ảo (`VMware`, `VirtualBox`, `WSL`, `Docker`, `Hyper-V`, `VPN`, `Loopback`) và in ra log lúc khởi động |
| **Client** | `host` / `-Dwavetalk.host` | `localhost` | Địa chỉ IP LAN máy Server trong `client.properties` |
| **Client** | `rmi.port` / `-Dwavetalk.rmi.port` | `1099` | Tách riêng với khóa `port=1234` cũ |
| **Client** | `client.callback.port` / `-Dwavetalk.client.callback.port` | `0` | OS tự chọn cổng trống; có thể đặt cố định (ví dụ `1101`) nếu cần rule firewall theo cổng |
| **Client** | `client.hostname` / `-Dwavetalk.client.hostname` | Tự dò outbound IPv4 | Dùng `DatagramSocket.connect` chọn đúng card mạng đi tới Server (hoặc cấu hình tay khi có VPN/VMware/WSL) |

**Cổng cần mở Windows Firewall (mạng Private / LAN):**
- **Máy Server (Inbound TCP):** mở **`1099`** và **`1100`**.
- **Máy Client (Inbound — bắt buộc cho RMI Callback):** bấm **Allow access** (mạng **Private**) cho **`WaveTalk.exe`** (hoặc `java.exe` khi chạy bằng JAR) khi Windows hỏi lần đầu; nếu dùng số cổng cố định `client.callback.port=1101` thì mở Inbound TCP `1101`.

**Lệnh chạy tại thư mục gốc** (`C:\Inteliji Java\App_Chat-master\App_Chat-master`):
- Build & đóng gói JAR + libs: `.\mvnw.cmd package -DskipTests -B`
- Chạy Server: `java -cp "server\target\server-1.0-SNAPSHOT.jar;server\target\libs\*" com.example.social_network_application.Server.Server`
- Chạy Client (JDK): `java --module-path "client\target\client-1.0-SNAPSHOT.jar;client\target\libs" -m com.example.wavetalk.client/com.example.social_network_application.Login.Application.Main_Application`
- Tạo gói Windows độc lập (`WaveTalk-Client.zip`): `powershell -ExecutionPolicy Bypass -File scripts\package-client.ps1`

---

## 4. Kết quả build, test & đóng gói `WaveTalk.exe`

### 4.1. Chuỗi commit trên nhánh `feature/rmi`
1. `98c25b0` — `feat(rmi): add RMI contracts, DTOs, serial filter and server skeleton`
2. `d746704` — `feat(rmi): migrate authentication to Java RMI`
3. `b26c161` — `feat(rmi): migrate media upload and download to Java RMI`
4. `7cb3c34` — `feat(rmi): migrate chat, posts, friends and callbacks to RMI`
5. `7cce041` — `refactor(rmi): decouple RMI clients from TCP types and remove TCP integration tests`
6. `7f8fe47` — `chore(rmi): remove unused TCP client classes`
7. `e2009e3` — `chore(rmi): remove unused TCP server controllers, handler and protocol constants`
8. `228cd97` — `chore(rmi): update jpackage script and client guide for RMI`

### 4.2. Kết quả Test (`.\mvnw.cmd clean test -B`)
- **Trước (`v-after-jpackage` — TCP Socket):** `24/24` pass (8 unit test + 16 integration test TCP).
- **Trong Bước 3 (TCP + RMI song song):** `39/39` pass (24 test cũ + 15 integration test RMI).
- **Sau khi dọn tầng TCP cũ (Bước 4):** **`23/23` pass** (`0` failures, `0` errors) — gồm:
  - `AuthRmiIntegrationTest`: 5/5 pass
  - `MediaRmiIntegrationTest`: 5/5 pass
  - `MessagingRmiIntegrationTest`: 5/5 pass
  - `MediaStorageServiceTest`: 3/3 pass
  - `OtpServiceTest`: 5/5 pass
  *(Số lượng giảm 1 test so với mốc 24 ban đầu do thay 16 test TCP ở 3 file cũ bằng 15 test RMI toàn diện hơn ở 3 file mới; toàn bộ nghiệp vụ bảo mật và luồng chat đều được phủ đầy đủ.)*

### 4.3. Kết quả đóng gói & kiểm chứng `WaveTalk.exe` / `WaveTalk-Client.zip`
- `scripts/package-client.ps1` đã thêm **`java.rmi`** vào `--add-modules` (xác nhận trong `dist/WaveTalk-Client/runtime/release`).
- **Dung lượng sau đóng gói:**
  - Thư mục `dist/WaveTalk-Client/`: **83.78 MB** (87,849,983 bytes)
  - File nén `dist/WaveTalk-Client.zip`: **33.95 MB** (35,599,574 bytes), tổng **154 mục**
- **Kiểm tra file cấm:** **0 vi phạm** (không chứa `client.properties` thật, `server.properties`, `uploads/`, jar `server`, `mysql`, `jakarta.mail`).
- **Kiểm chứng chạy thực tế:**
  - Server chạy thực tế ghi log: `[RMI SERVER] java.rmi.server.hostname = 192.168.1.14 (auto-detected LAN IPv4)` và `[RMI SERVER] Registry port = 1099, Export port = 1100` (cả 2 cổng trạng thái `Listen`).
  - `WaveTalk.exe` khởi chạy trong môi trường xóa `PATH` & `JAVA_HOME`: mở cửa sổ `LOGIN your acount` bình thường, `STDOUT=0`, `STDERR=0`.
  - Đóng cửa sổ (`CloseMainWindow()`): tiến trình thoát hẳn sau **600ms**, **`0` tiến trình `WaveTalk` chạy ngầm**.

---

## 5. Vấn đề phát hiện nhưng chưa sửa (nằm ngoài phạm vi)

1. **RMI truyền qua mạng không mã hóa TLS:** giao tiếp RMI đang chạy plain TCP trong LAN (chưa bọc `SslRMIClientSocketFactory` / `SslRMIServerSocketFactory`); chỉ phù hợp mạng LAN tin cậy.
2. **Thông tin DB/Gmail và SHA-256 không salt:** vẫn giữ nguyên cấu hình trong `DataBaseConnection`, `MailService` và thuật toán SHA-256 không salt để tương thích tài khoản hiện có.
3. **`MEDIA_DOWNLOAD` chưa yêu cầu `sessionToken`:** ảnh được bảo vệ bằng tên UUID khó đoán và rate limit IP 180 req/phút (chưa gắn quyền sở hữu).
4. **Dọn file ảnh cũ & `uploads/` / `messages.content` dạng byte:** sửa/xóa bài viết chưa xóa ảnh cũ trong `uploads/`; tin nhắn chat lưu lịch sử và truyền `byte[]` trực tiếp (tối đa 10 MB) trong bộ nhớ RMI.
5. **Các launcher phụ trong `client` và `MessageRepository` chưa dọn:** `Main_Application2`, `Main_Application3`, `Chat_App`, `ClientApp`, `MessageRepository` (chỉ còn dùng gọi `getAllPosts()` nếu có) vẫn giữ nguyên.

---

## 6. Việc cần quyết định tiếp theo

1. **Test tay trên 2 máy thật trong LAN với `dist/WaveTalk-Client.zip` mới** (giải nén sang máy thứ 2 chưa cần cài Java, cấu hình `client.properties` trỏ IP LAN Server, bấm *Allow access (Private)* trên Firewall và kiểm tra chat/bài viết/avatar realtime).
2. **Merge `feature/rmi` vào `master` và gắn tag mới** (ví dụ `v-after-rmi`) sau khi hài lòng với bản test 2 máy.
3. **Nâng cấp bảo mật dài hạn (nếu mở rộng ra ngoài LAN):** cân nhắc cấu hình SSL/TLS cho RMI socket factory hoặc dùng Reverse Proxy / VPN WireGuard/Tailscale kèm `rmi.hostname` và `client.hostname`.
