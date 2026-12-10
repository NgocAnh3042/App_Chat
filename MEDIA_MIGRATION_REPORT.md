# Báo Cáo Lưu Trữ & Truyền Tải Media Qua Server (`MEDIA_MIGRATION_REPORT.md`)

- **Branch:** `feature/server-media` (tách từ `master` tại tag `v-after-server-auth` / `5f0ba7a`)
- **Mục tiêu:** Thay thế việc lưu đường dẫn ổ đĩa cục bộ (`C:\...`) cho **avatar người dùng** và **ảnh bài viết** bằng cơ chế upload lên Server (`uploads/`), DB chỉ lưu `<UUID>.<ext>`, và Client tải về hiển thị kèm cache cục bộ (`~/.wavetalk/cache`), đảm bảo chạy đa máy trong mạng LAN mà giữ nguyên 100% giao diện.

---

## 1. Sơ đồ luồng ảnh trước và sau

### 1.1. Trước khi chuyển đổi

```text
[Client Máy A]
  ├── Đăng ký / Đăng bài / Sửa bài
  │     └── FileChooser ──► lấy đường dẫn tuyệt đối "C:/Users/MayA/pic.png"
  │     └── Gửi chuỗi đường dẫn qua socket ──► [Server] ──► Lưu "C:/Users/MayA/pic.png" vào MySQL
  └── Hiển thị avatar / ảnh bài viết
        └── new File("C:/Users/MayA/pic.png") ──► Máy A xem được, [Client Máy B] trong LAN KHÔNG thấy ảnh
```

### 1.2. Sau khi chuyển đổi (`feature/server-media`)

```text
[Client Máy A]
  ├── 1) Đăng ký có avatar:
  │     └── Controller (luồng nền) ──► AuthClient.registerWithAvatar() [AUTH_PREFIX / AUTH_REGISTER_WITH_AVATAR]
  │           └── Server AuthController kiểm tra hợp lệ -> MediaStorageService.saveImage() -> <UUID>.<ext>
  │           └── Lưu <UUID>.<ext> vào MySQL users.avatar_url (nếu insert lỗi -> rollback xóa file)
  │
  ├── 2) Đăng bài / Sửa ảnh bài viết:
  │     └── PostComposerFactory / Chat_App_Controller ──► MediaClient.uploadImage() [MEDIA_PREFIX / MEDIA_UPLOAD]
  │           └── Server MediaController (check size <= 5MB, check userId tồn tại, magic bytes, UUID) -> trả mediaId
  │           └── Gửi PHAT_POST / EDIT_POST với mediaId (<UUID>.<ext>) vào MySQL posts.image_url
  │
  └── 3) Hiển thị trên mọi máy ([Client Máy A / Máy B]):
        └── AvatarFactory / PostCardFactory / ProfilePageFactory / FriendListRenderer
              └── ImageCache (RAM SoftReference -> Disk ~/.wavetalk/cache -> MediaClient [MEDIA_DOWNLOAD] chạy nền)
              └── Platform.runLater(...) cập nhật đúng kích thước & khung UI
```

### 1.3. Luồng ảnh / file / voice trong CHAT
- **Hiện trạng đã kiểm tra:** `Chat_App_Controller`, `MessageController`, `ChatMessageRepository` và `ChatMessageRenderer` đang truyền ảnh (`IMAGE`/`TONG_IMAGE`), file (`FILE`/`TONG_FILE`) và ghi âm (`VOICE`/`TONG_VOICE`) trực tiếp dưới dạng mảng `byte[]` qua TCP socket (giới hạn 10 MB) và lưu BLOB trong bảng `messages.content`, **không phụ thuộc đường dẫn ổ đĩa**.
- **Kết luận:** Đã chạy được đa máy qua LAN → **giữ nguyên 100%**.

---

## 2. Danh sách gói tin mới và định dạng

Sử dụng kết nối TCP ngắn trên cùng cổng `1234` (từ `ServerConfig.getHost():ServerConfig.getPort()`), có timeout (`connect 5s`, `read 15s`, server `socket timeout 15s`), giới hạn đồng thời tối đa `16` kết nối media (`Semaphore(16)`), và giới hạn theo IP (`30` upload/phút, `180` download/phút).

| Lệnh (`Protocol.*`) | Client → Server (thứ tự trường) | Server → Client (thứ tự trường) | Mã kết quả (`code`) |
| --- | --- | --- | --- |
| `AUTH_REGISTER_WITH_AVATAR` *(mở đầu bằng `AUTH_PREFIX`)* | `AUTH_PREFIX`, `AUTH_REGISTER_WITH_AVATAR`, `username`, `password`, `email`, `avatarFileName`, `long size`, `byte[size]` | `boolean ok`, `code`, `message` *(nếu `ok`: `userId`, `username`, `email`, `avatarUrl = <UUID>.<ext>`)* | `OK`, `USER_EXISTS`, `INVALID_INPUT`, `RATE_LIMITED`, `MEDIA_TOO_LARGE`, `MEDIA_INVALID_TYPE`, `SERVER_ERROR` |
| `MEDIA_UPLOAD` *(mở đầu bằng `MEDIA_PREFIX`)* | `MEDIA_PREFIX`, `MEDIA_UPLOAD`, `userId`, `originalFileName`, `long size`, `byte[size]` | `boolean ok`, `code`, `message` *(nếu `ok`: `mediaId = <UUID>.<ext>`)* | `OK`, `TOO_LARGE`, `INVALID_TYPE`, `UNAUTHORIZED`, `RATE_LIMITED`, `MEDIA_ERROR` |
| `MEDIA_DOWNLOAD` *(mở đầu bằng `MEDIA_PREFIX`)* | `MEDIA_PREFIX`, `MEDIA_DOWNLOAD`, `mediaId` | `boolean ok`, `code`, `message` *(nếu `ok`: `long size`, `byte[size]`)* | `OK`, `INVALID_NAME`, `NOT_FOUND`, `TOO_LARGE`, `RATE_LIMITED`, `MEDIA_ERROR` |

**Cơ chế an toàn phía Server:**
- Tên file do Server tự sinh theo mẫu `UUID.randomUUID().<ext>` (bỏ qua hoàn toàn tên gốc từ Client).
- Whitelist đuôi: `png`, `jpg`, `jpeg`, `gif` **kết hợp** kiểm tra magic bytes đầu file (`89 50 4E 47 0D 0A 1A 0A`, `FF D8 FF`, `GIF87a`/`GIF89a`).
- Kích thước tối đa ảnh avatar & bài viết: `5 MB` (`Constants.MAX_MEDIA_IMAGE_SIZE`), kiểm tra `size` **trước** khi cấp phát `byte[]` và đọc chính xác `size` bytes qua `DataInputStream.readFully`.
- Kiểm tra regex UUID chặt + chuẩn hóa `Path.normalize().startsWith(uploadDir)` để chặn `../`, `\`, `/` khi tải.

---

## 3. Bảng file thay đổi / thêm mới

| File | Trạng thái | Vai trò chính |
| --- | --- | --- |
| `.gitignore` | Cập nhật | Thêm `uploads/` và `server.properties` |
| `client.properties.example` | Cập nhật | Bổ sung ví dụ khóa tùy chọn `cache.dir` |
| `Util/Protocol.java` | Cập nhật | Thêm `AUTH_REGISTER_WITH_AVATAR`, `MEDIA_PREFIX`, `MEDIA_UPLOAD`, `MEDIA_DOWNLOAD`, mã `MEDIA_*` |
| `Util/Constants.java` | Cập nhật | Thêm `MAX_MEDIA_IMAGE_SIZE = 5MB`, timeout media, `Semaphore(16)`, rate limit 30/180 |
| `Client/Config/ServerConfig.java` | Cập nhật | Thêm `getCacheDir()` (`-Dwavetalk.cache.dir` → `client.properties` → `~/.wavetalk/cache`) |
| `Server/Service/MediaStorageService.java` | Thêm mới | Validate đuôi + magic bytes + 5MB + regex/traversal, lưu/đọc/xóa rollback trong `uploads/` |
| `Server/Repository/AuthRepository.java` | Cập nhật | Thêm `existsById(String userId)` |
| `Server/Controller/MediaController.java` | Thêm mới | Xử lý `MEDIA_UPLOAD` & `MEDIA_DOWNLOAD` với giới hạn đồng thời & rate limit IP |
| `Server/Controller/AuthController.java` | Cập nhật | Xử lý `AUTH_REGISTER_WITH_AVATAR` kèm rollback xóa file nếu insert DB thất bại |
| `Server/Handler/ClientSessionHandler.java` | Cập nhật | Phân nhánh `Protocol.MEDIA_PREFIX` sang `MediaController` |
| `Server/Server.java` | Cập nhật | Khởi tạo `MediaStorageService` + `MediaController` và overload constructor cho test |
| `Client/Network/MediaClient.java` | Thêm mới | Upload & download ảnh với Server qua TCP ngắn |
| `Client/Service/ImageCache.java` | Thêm mới | Cache RAM (`SoftReference`) + ổ đĩa `~/.wavetalk/cache`, deduplicate tải song song, tương thích đường dẫn cũ |
| `Login/Network/AuthClient.java` & `Login/Controller/Controller.java` | Cập nhật | Kiểm tra avatar `<= 5 MB` và gửi bytes qua `AUTH_REGISTER_WITH_AVATAR` |
| `Client/UI/AvatarFactory.java`, `FriendListRenderer.java`, `ProfilePageFactory.java`, `PostCardFactory.java`, `PostComposerFactory.java`, `Chat_App_Controller.java` | Cập nhật | Hiển thị ảnh/avatar ngầm qua `ImageCache`; upload ảnh mới qua `MediaClient` khi đăng/sửa bài |
| `src/test/.../MediaStorageServiceTest.java` | Thêm mới | 3 unit test validate đuôi, magic bytes, 5MB, path traversal |
| `src/test/.../MediaIntegrationTest.java` | Thêm mới | 6 integration test upload/download, rollback đăng ký, sai size/ngắt đột ngột/dư bytes, rate limit, chạy song song chat |
| `MEDIA_MIGRATION_REPORT.md` | Thêm mới | Báo cáo này |

*(Không sửa `pom.xml`, `module-info.java`, `.fxml`, `.css`, schema DB, `MessagingIntegrationTest`, `OtpServiceTest`, `AuthIntegrationTest`, và không xóa file cũ nào.)*

---

## 4. Kết quả build và test trước vs sau

Lệnh kiểm tra sau mỗi bước: `.\mvnw.cmd clean test -B`.

| Giai đoạn | Commit | File nguồn chính biên dịch | Kết quả JUnit | Ghi chú |
| --- | --- | ---: | --- | --- |
| Baseline (`master`) | `5f0ba7a` | 61 | `15/15` (`Auth` 5, `Messaging` 5, `OtpService` 5) | `BUILD SUCCESS` |
| Bước 1 | `5ba5466` | 61 | `15/15` | `BUILD SUCCESS` |
| Bước 2 | `5d1cdff` | 62 | `18/18` (+ `MediaStorageServiceTest` 3/3) | `BUILD SUCCESS` |
| Bước 3 | `0a370e1` | 63 | `18/18` | `BUILD SUCCESS` |
| Bước 4 | `69a683f` | 65 | `18/18` | `BUILD SUCCESS` + User test tay 2 máy LAN OK |
| Bước 5 | `bbe97b7` | 65 | `24/24` (+ `MediaIntegrationTest` 6/6) | `BUILD SUCCESS`, 0 lỗi |

---

## 5. Cách xử lý dữ liệu cũ trong DB

- Dữ liệu cũ trong DB có `users.avatar_url` hoặc `posts.image_url` dạng đường dẫn cục bộ (`C:\...` hoặc `/...`).
- `ImageCache.isServerMediaId(ref)` chỉ nhận chuỗi khớp đúng định dạng UUID (`^[0-9a-fA-F]{8}-...-.\(png|jpg|jpeg|gif\)$`) là media trên Server:
  - **Nếu là UUID mới:** Client tìm trong RAM → `~/.wavetalk/cache` → nếu chưa có thì tải ngầm từ Server (`MEDIA_DOWNLOAD`).
  - **Nếu là đường dẫn cũ (`C:\...`):** Client kiểm tra cục bộ `new File(ref).isFile()`. Trên máy có tệp gốc thì vẫn hiển thị bình thường; trên máy khác trong LAN không có tệp thì rơi về trạng thái fallback mặc định (avatar chữ cái đầu / ẩn khung ảnh bài viết), **tuyệt đối không gọi nhầm lên Server và không crash ứng dụng**.

---

## 6. Vấn đề phát hiện nhưng chưa sửa

1. **`MEDIA_DOWNLOAD` chưa yêu cầu xác thực:** Hiện bất kỳ máy nào gọi đúng UUID đều tải được (dựa vào tính khó đoán của UUID v4 128-bit kết hợp `Semaphore(16)` và rate limit 180 req/phút). Cần siết bằng `sessionToken` ở đợt bảo mật sau.
2. **`MEDIA_UPLOAD` dùng `userId` do Client tự gửi:** Server chỉ kiểm tra `userId` tồn tại trong bảng `users` + rate limit 30 req/phút theo IP, nên trong LAN vẫn có thể giả danh `userId` của người khác để upload ảnh. Sẽ thay bằng `sessionToken` do `AUTH_LOGIN` / `AUTH_REGISTER` cấp ở đợt sau.
3. **File ảnh cũ trong `uploads/` không tự động bị xóa khi sửa hoặc xóa bài viết:** Theo quyết định giữ nguyên để đảm bảo an toàn, khi người dùng đổi ảnh khác hoặc xóa bài viết, file cũ vẫn nằm lại trong `uploads/`.
4. **Phía Client ở `ChatSocketClient.readBinaryPayload()` chưa kiểm tra cận trên `size`:** Khi nhận ảnh/file/voice trong chat, `ChatSocketClient.readBinaryPayload()` đang dùng `new byte[(int) size]` trực tiếp (Server đã chặn 10 MB khi nhận vào, nhưng phía Client vẫn nên kiểm tra lại cận trên trước khi cấp phát).
5. **Các vấn đề bảo mật/cấu trúc tồn đọng từ trước:** Kết nối TCP thuần không TLS, thông tin DB/Mail hardcode ở Server, SHA-256 không salt, nút `"Chỉnh sửa thông tin"` ở trang cá nhân chưa có chức năng đổi avatar, file legacy chưa dọn và cảnh báo automodules của Maven.

---

## 7. Việc cần con người quyết định tiếp theo

1. **Triển khai `sessionToken` thống nhất:** Khi đăng nhập/đăng ký thành công, Server trả `sessionToken` để xác thực cả phiên chat (`ClientSessionHandler`), `MEDIA_UPLOAD` và `MEDIA_DOWNLOAD`, chấm dứt khả năng giả mạo `userId` trong LAN.
2. **Kiểm tra cận trên kích thước gói ở `ChatSocketClient.readBinaryPayload()`:** Bổ sung kiểm tra `size > 0 && size <= Constants.MAX_FILE_SIZE` trước khi cấp phát `byte[]` ở phía Client để phòng gói hỏng hoặc bị can thiệp.
3. **Dọn dẹp tệp rác trong `uploads/`:** Quyết định xóa ngay khi bài viết bị xóa/đổi ảnh (kiểm tra không còn tham chiếu ở bảng `posts`/`users`), hoặc viết tác vụ dọn định kỳ các file trong `uploads/` không nằm trong DB.
4. **Tách module Maven (`common`, `server`, `client`) & cấu hình bảo mật Server:** Tách riêng artifact Client (không chứa driver MySQL/SMTP) và Server (đọc credentials DB/Mail từ biến môi trường hoặc `server.properties`), đồng thời nâng cấp TLS + BCrypt/Argon2.
