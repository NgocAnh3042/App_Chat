# Báo Cáo Tách Module Maven (`feature/multi-module`)

Báo cáo tổng kết quá trình chuyển dự án **WaveTalk** (`com.example:Social_Network_Application:1.0-SNAPSHOT`) từ cấu trúc đơn module sang **Maven multi-module** (`common`, `server`, `client`) trên nhánh `feature/multi-module` (tách từ `master` tại tag `v-after-server-media`, commit `602ad78`).

---

## 1. Cây thư mục trước và sau

### Trước (`master` @ tag `v-after-server-media`, commit `602ad78`)
```text
App_Chat-master/
├── pom.xml                                  (packaging: jar, chứa cả JavaFX + MySQL + Jakarta Mail)
├── client.properties.example
├── .gitignore
├── mvnw / mvnw.cmd / .mvn/
├── debug_voice_2025-05-06T19-17-15.167947100.wav
└── src/
    ├── main/
    │   ├── java/
    │   │   ├── module-info.java             (module com.example.social_network_application)
    │   │   └── com/example/social_network_application/
    │   │       ├── PhotoPostApp.java        (legacy)
    │   │       ├── Client/                  (Config, Controller, Main, Model, Network, Service, Sql, UI, Util, View, Xu_Ly, HoverEffectUtil)
    │   │       ├── Database/                (DataBaseConnection)
    │   │       ├── Login/                   (Application, Controller, Ma_Hoa, Mail, Network, Service, Sql, Xuly)
    │   │       ├── Server/                  (Server, Controller, Handler, Model, Repository, Service, View)
    │   │       └── Util/                    (Constants, Protocol)
    │   └── resources/
    │       └── com/example/social_network_application/
    │           ├── Login.fxml / hello-view.fxml / Client.fxml (legacy)
    │           ├── login.css / style.css
    │           └── Image/                   (a.jpg, aa.png, b.jpg, c.jpg, d.jpg)
    └── test/
        └── java/com/example/social_network_application/
            ├── AuthIntegrationTest.java
            ├── MediaIntegrationTest.java
            ├── MediaStorageServiceTest.java
            ├── MessagingIntegrationTest.java
            └── OtpServiceTest.java
```

### Sau (`feature/multi-module`)
```text
App_Chat-master/
├── pom.xml                                  (parent POM, packaging: pom, 3 modules)
├── client.properties.example
├── .gitignore                               (đã bổ sung .wavetalk-cache/)
├── mvnw / mvnw.cmd / .mvn/
├── common/
│   ├── pom.xml                              (artifactId: common, thuần JDK 21)
│   └── src/main/java/
│       ├── module-info.java                 (module com.example.wavetalk.common)
│       └── com/example/social_network_application/
│           ├── Client/Config/               (ServerConfig)
│           ├── Client/Network/              (ChatSocketClient, MediaClient)
│           ├── Login/Network/               (AuthClient)
│           ├── Login/Service/               (PasswordValidator)
│           └── Util/                        (Constants, Protocol)
├── server/
│   ├── pom.xml                              (artifactId: server; phụ thuộc common, mysql-connector-j, jakarta.mail, junit)
│   └── src/
│       ├── main/java/
│       │   ├── module-info.java             (module com.example.wavetalk.server)
│       │   └── com/example/social_network_application/
│       │       ├── Database/                (DataBaseConnection)
│       │       ├── Login/Ma_Hoa/            (SHA256Example)
│       │       └── Server/                  (Server, Controller, Handler, Model, Repository, Service, View)
│       └── test/java/com/example/social_network_application/
│           ├── AuthIntegrationTest.java
│           ├── MediaIntegrationTest.java
│           ├── MediaStorageServiceTest.java
│           ├── MessagingIntegrationTest.java
│           └── OtpServiceTest.java
└── client/
    ├── pom.xml                              (artifactId: client; phụ thuộc common, javafx-controls, javafx-fxml, fontawesomefx)
    └── src/main/
        ├── java/
        │   ├── module-info.java             (module com.example.wavetalk.client)
        │   └── com/example/social_network_application/
        │       ├── Client/                  (Controller, Main, Model, Service, UI, Xu_Ly)
        │       └── Login/                   (Application, Controller)
        └── resources/com/example/social_network_application/
            ├── Login.fxml / hello-view.fxml
            ├── login.css / style.css
            └── Image/                       (a.jpg, aa.png, b.jpg, c.jpg, d.jpg)
```

---

## 2. Bảng ánh xạ file cũ → module mới

| Đường dẫn cũ (`src/...` hoặc gốc) | Module mới | Đường dẫn mới |
|---|---|---|
| `src/main/java/.../Util/Constants.java` | `common` | `common/src/main/java/.../Util/Constants.java` |
| `src/main/java/.../Util/Protocol.java` | `common` | `common/src/main/java/.../Util/Protocol.java` |
| `src/main/java/.../Login/Service/PasswordValidator.java` | `common` | `common/src/main/java/.../Login/Service/PasswordValidator.java` |
| `src/main/java/.../Client/Config/ServerConfig.java` | `common` | `common/src/main/java/.../Client/Config/ServerConfig.java` |
| `src/main/java/.../Login/Network/AuthClient.java` | `common` | `common/src/main/java/.../Login/Network/AuthClient.java` |
| `src/main/java/.../Client/Network/ChatSocketClient.java` | `common` | `common/src/main/java/.../Client/Network/ChatSocketClient.java` |
| `src/main/java/.../Client/Network/MediaClient.java` | `common` | `common/src/main/java/.../Client/Network/MediaClient.java` |
| `src/main/java/.../Database/DataBaseConnection.java` | `server` | `server/src/main/java/.../Database/DataBaseConnection.java` |
| `src/main/java/.../Login/Ma_Hoa/SHA256Example.java` | `server` | `server/src/main/java/.../Login/Ma_Hoa/SHA256Example.java` |
| `src/main/java/.../Server/Server.java` | `server` | `server/src/main/java/.../Server/Server.java` |
| `src/main/java/.../Server/Controller/*.java` (5 file) | `server` | `server/src/main/java/.../Server/Controller/*.java` |
| `src/main/java/.../Server/Handler/ClientSessionHandler.java` | `server` | `server/src/main/java/.../Server/Handler/ClientSessionHandler.java` |
| `src/main/java/.../Server/Model/*.java` (5 file) | `server` | `server/src/main/java/.../Server/Model/*.java` |
| `src/main/java/.../Server/Repository/*.java` (4 file) | `server` | `server/src/main/java/.../Server/Repository/*.java` |
| `src/main/java/.../Server/Service/*.java` (4 file) | `server` | `server/src/main/java/.../Server/Service/*.java` |
| `src/main/java/.../Server/View/NetworkView.java` | `server` | `server/src/main/java/.../Server/View/NetworkView.java` |
| `src/test/java/.../*.java` (5 file test) | `server` | `server/src/test/java/.../*.java` |
| `src/main/java/.../Client/Controller/Chat_App_Controller.java` | `client` | `client/src/main/java/.../Client/Controller/Chat_App_Controller.java` |
| `src/main/java/.../Client/Main/{Chat_App,ClientApp}.java` | `client` | `client/src/main/java/.../Client/Main/{Chat_App,ClientApp}.java` |
| `src/main/java/.../Client/Model/{Client,UserSession}.java` | `client` | `client/src/main/java/.../Client/Model/{Client,UserSession}.java` |
| `src/main/java/.../Client/Service/{ImageCache,VoiceRecorderService}.java` | `client` | `client/src/main/java/.../Client/Service/{ImageCache,VoiceRecorderService}.java` |
| `src/main/java/.../Client/UI/*.java` (7 file) | `client` | `client/src/main/java/.../Client/UI/*.java` |
| `src/main/java/.../Client/Xu_Ly/Xu_Ly_SK.java` | `client` | `client/src/main/java/.../Client/Xu_Ly/Xu_Ly_SK.java` |
| `src/main/java/.../Login/Application/{Main_Application,Main_Application2,Main_Application3}.java` | `client` | `client/src/main/java/.../Login/Application/{Main_Application,Main_Application2,Main_Application3}.java` |
| `src/main/java/.../Login/Controller/Controller.java` | `client` | `client/src/main/java/.../Login/Controller/Controller.java` |
| `src/main/resources/.../{Login.fxml,hello-view.fxml,login.css,style.css,Image/*}` | `client` | `client/src/main/resources/.../{Login.fxml,hello-view.fxml,login.css,style.css,Image/*}` |
| `src/main/java/module-info.java` | Đã tách 3 file | `common/src/main/java/module-info.java`, `server/src/main/java/module-info.java`, `client/src/main/java/module-info.java` |
| 17 file legacy (L1) | Đã xóa (`git rm`) | Xem chi tiết mục 6 |

*(Trong bảng trên, `...` viết tắt cho `com/example/social_network_application`.)*

---

## 3. Nội dung 3 file `module-info.java` và các `pom.xml`

### `common/src/main/java/module-info.java`
```java
module com.example.wavetalk.common {
    exports com.example.social_network_application.Util;
    exports com.example.social_network_application.Login.Service;
    exports com.example.social_network_application.Client.Config;
    exports com.example.social_network_application.Login.Network;
    exports com.example.social_network_application.Client.Network;
}
```

### `server/src/main/java/module-info.java`
```java
module com.example.wavetalk.server {
    requires com.example.wavetalk.common;
    requires java.sql;
    requires jakarta.mail;
    requires mysql.connector.j;

    exports com.example.social_network_application.Server;
    exports com.example.social_network_application.Server.Controller;
    exports com.example.social_network_application.Server.Handler;
    exports com.example.social_network_application.Server.Model;
    exports com.example.social_network_application.Server.Repository;
    exports com.example.social_network_application.Server.Service;
    exports com.example.social_network_application.Server.View;
    exports com.example.social_network_application.Database;
    exports com.example.social_network_application.Login.Ma_Hoa;
}
```

### `client/src/main/java/module-info.java`
```java
module com.example.wavetalk.client {
    requires com.example.wavetalk.common;
    requires javafx.controls;
    requires javafx.fxml;
    requires java.desktop;
    requires fontawesomefx;

    exports com.example.social_network_application.Login.Application;
    exports com.example.social_network_application.Client.Main;

    opens com.example.social_network_application.Login.Controller to javafx.fxml;
    opens com.example.social_network_application.Client.Controller to javafx.fxml;
    opens com.example.social_network_application.Client.Main to javafx.fxml, javafx.graphics;
    opens com.example.social_network_application.Login.Application to javafx.fxml, javafx.graphics;
}
```

### `pom.xml` (root parent POM)
```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <groupId>com.example</groupId>
    <artifactId>Social_Network_Application</artifactId>
    <version>1.0-SNAPSHOT</version>
    <packaging>pom</packaging>
    <name>Social_Network_Application</name>

    <modules>
        <module>common</module>
        <module>server</module>
        <module>client</module>
    </modules>

    <properties>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
        <junit.version>5.10.2</junit.version>
    </properties>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>org.openjfx</groupId>
                <artifactId>javafx-controls</artifactId>
                <version>21.0.5</version>
            </dependency>
            <dependency>
                <groupId>org.openjfx</groupId>
                <artifactId>javafx-fxml</artifactId>
                <version>21.0.5</version>
            </dependency>
            <dependency>
                <groupId>com.mysql</groupId>
                <artifactId>mysql-connector-j</artifactId>
                <version>9.1.0</version>
            </dependency>
            <dependency>
                <groupId>com.sun.mail</groupId>
                <artifactId>jakarta.mail</artifactId>
                <version>2.0.1</version>
            </dependency>
            <dependency>
                <groupId>de.jensd</groupId>
                <artifactId>fontawesomefx</artifactId>
                <version>8.2</version>
            </dependency>
            <dependency>
                <groupId>org.junit.jupiter</groupId>
                <artifactId>junit-jupiter-api</artifactId>
                <version>${junit.version}</version>
                <scope>test</scope>
            </dependency>
            <dependency>
                <groupId>org.junit.jupiter</groupId>
                <artifactId>junit-jupiter-engine</artifactId>
                <version>${junit.version}</version>
                <scope>test</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>

    <build>
        <pluginManagement>
            <plugins>
                <plugin>
                    <groupId>org.apache.maven.plugins</groupId>
                    <artifactId>maven-compiler-plugin</artifactId>
                    <version>3.13.0</version>
                    <configuration>
                        <source>21</source>
                        <target>21</target>
                    </configuration>
                </plugin>
                <plugin>
                    <groupId>org.apache.maven.plugins</groupId>
                    <artifactId>maven-surefire-plugin</artifactId>
                    <version>3.2.5</version>
                    <configuration>
                        <useModulePath>false</useModulePath>
                    </configuration>
                </plugin>
                <plugin>
                    <groupId>org.apache.maven.plugins</groupId>
                    <artifactId>maven-dependency-plugin</artifactId>
                    <version>3.6.1</version>
                </plugin>
                <plugin>
                    <groupId>org.openjfx</groupId>
                    <artifactId>javafx-maven-plugin</artifactId>
                    <version>0.0.8</version>
                </plugin>
            </plugins>
        </pluginManagement>
    </build>
</project>
```

### `common/pom.xml`
```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.example</groupId>
        <artifactId>Social_Network_Application</artifactId>
        <version>1.0-SNAPSHOT</version>
    </parent>

    <artifactId>common</artifactId>
    <packaging>jar</packaging>
    <name>wavetalk-common</name>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

### `server/pom.xml`
```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.example</groupId>
        <artifactId>Social_Network_Application</artifactId>
        <version>1.0-SNAPSHOT</version>
    </parent>

    <artifactId>server</artifactId>
    <packaging>jar</packaging>
    <name>wavetalk-server</name>

    <dependencies>
        <dependency>
            <groupId>com.example</groupId>
            <artifactId>common</artifactId>
            <version>${project.version}</version>
        </dependency>
        <dependency>
            <groupId>com.mysql</groupId>
            <artifactId>mysql-connector-j</artifactId>
        </dependency>
        <dependency>
            <groupId>com.sun.mail</groupId>
            <artifactId>jakarta.mail</artifactId>
        </dependency>

        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter-api</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter-engine</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
            </plugin>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-surefire-plugin</artifactId>
            </plugin>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-dependency-plugin</artifactId>
                <executions>
                    <execution>
                        <id>copy-dependencies</id>
                        <phase>package</phase>
                        <goals>
                            <goal>copy-dependencies</goal>
                        </goals>
                        <configuration>
                            <outputDirectory>${project.build.directory}/libs</outputDirectory>
                            <includeScope>runtime</includeScope>
                        </configuration>
                    </execution>
                </executions>
            </plugin>
        </plugins>
    </build>
</project>
```

### `client/pom.xml`
```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.example</groupId>
        <artifactId>Social_Network_Application</artifactId>
        <version>1.0-SNAPSHOT</version>
    </parent>

    <artifactId>client</artifactId>
    <packaging>jar</packaging>
    <name>wavetalk-client</name>

    <dependencies>
        <dependency>
            <groupId>com.example</groupId>
            <artifactId>common</artifactId>
            <version>${project.version}</version>
        </dependency>
        <dependency>
            <groupId>org.openjfx</groupId>
            <artifactId>javafx-controls</artifactId>
        </dependency>
        <dependency>
            <groupId>org.openjfx</groupId>
            <artifactId>javafx-fxml</artifactId>
        </dependency>
        <dependency>
            <groupId>de.jensd</groupId>
            <artifactId>fontawesomefx</artifactId>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
            </plugin>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-dependency-plugin</artifactId>
                <executions>
                    <execution>
                        <id>copy-dependencies</id>
                        <phase>package</phase>
                        <goals>
                            <goal>copy-dependencies</goal>
                        </goals>
                        <configuration>
                            <outputDirectory>${project.build.directory}/libs</outputDirectory>
                            <includeScope>runtime</includeScope>
                        </configuration>
                    </execution>
                </executions>
            </plugin>
            <plugin>
                <groupId>org.openjfx</groupId>
                <artifactId>javafx-maven-plugin</artifactId>
                <executions>
                    <execution>
                        <!-- Default configuration for running with: mvn -pl client javafx:run -->
                        <id>default-cli</id>
                        <configuration>
                            <mainClass>
                                com.example.wavetalk.client/com.example.social_network_application.Login.Application.Main_Application
                            </mainClass>
                            <launcher>app</launcher>
                            <jlinkZipName>app</jlinkZipName>
                            <jlinkImageName>app</jlinkImageName>
                            <noManPages>true</noManPages>
                            <stripDebug>true</stripDebug>
                            <noHeaderFiles>true</noHeaderFiles>
                        </configuration>
                    </execution>
                </executions>
            </plugin>
        </plugins>
    </build>
</project>
```

---

## 4. Cách build / chạy Server và Client (kèm Working Directory)

### Build, test và đóng gói thư viện
Chạy tại thư mục gốc dự án (`C:\Inteliji Java\App_Chat-master\App_Chat-master`):
- Chạy toàn bộ test:
  ```powershell
  .\mvnw.cmd clean test -B
  ```
- Đóng gói JAR và copy thư viện runtime ra `server/target/libs` & `client/target/libs`:
  ```powershell
  .\mvnw.cmd package -DskipTests -B
  ```
- Cài `common` vào `.m2` local (bắt buộc trước khi dùng `.\mvnw.cmd -pl client javafx:run`):
  ```powershell
  .\mvnw.cmd install -DskipTests -B
  ```

### Lưu ý về Working Directory (CWD)
- `ServerConfig` đọc `client.properties` theo **thư mục làm việc hiện tại (CWD)** của tiến trình JVM (trừ khi truyền `-Dwavetalk.host` và `-Dwavetalk.port`).
- `MediaStorageService` đọc `server.properties` và mặc định tạo/đọc thư mục `uploads/` theo **CWD** của tiến trình Server.
- Vì vậy khuyến nghị đặt CWD tại **thư mục gốc dự án** `C:\Inteliji Java\App_Chat-master\App_Chat-master` (hoặc thư mục triển khai chứa sẵn `server.properties` / `client.properties`).

### Chạy Server (đã kiểm chứng)
- **Working directory:** `C:\Inteliji Java\App_Chat-master\App_Chat-master`
- **Lệnh khuyên dùng (classpath, stderr sạch):**
  ```powershell
  java -cp "server\target\server-1.0-SNAPSHOT.jar;server\target\libs\*" com.example.social_network_application.Server.Server
  ```
  *(Khi chạy thử theo module-path `java --module-path "server\target\server-1.0-SNAPSHOT.jar;server\target\libs" -m com.example.wavetalk.server/com.example.social_network_application.Server.Server`, server cũng khởi động bình thường nhưng `jakarta.mail` ghi cảnh báo nhẹ về `/META-INF/javamail.default.address.map` do encapsulation của module).*

### Chạy Client (đã kiểm chứng)
- **Working directory:** `C:\Inteliji Java\App_Chat-master\App_Chat-master`
- **Cách 1 — chạy trực tiếp bằng `java` (nhanh, đảm bảo đúng CWD):**
  ```powershell
  java --module-path "client\target\client-1.0-SNAPSHOT.jar;client\target\libs" -m com.example.wavetalk.client/com.example.social_network_application.Login.Application.Main_Application
  ```
- **Cách 2 — chạy qua plugin Maven JavaFX** (sau khi đã `.\mvnw.cmd install -DskipTests -B`):
  ```powershell
  .\mvnw.cmd -pl client javafx:run
  ```
*(Có thể truyền thêm `-Dwavetalk.host=<IP> -Dwavetalk.port=<PORT>` khi kết nối sang máy Server khác trong LAN).*

### Kiểm chứng tách biệt dependency (`dependency:tree`)
- `.\mvnw.cmd -pl client dependency:tree -B`: chỉ có `com.example:common`, `javafx-controls` (+ `javafx-graphics`, `javafx-base`), `javafx-fxml`, `fontawesomefx:8.2`. **Không có** `server`, `mysql-connector-j`, `jakarta.mail`.
- `.\mvnw.cmd -pl server dependency:tree -B`: chỉ có `com.example:common`, `mysql-connector-j:9.1.0` (+ `protobuf-java`), `jakarta.mail:2.0.1` (+ `jakarta.activation`), và `junit-jupiter` (`scope=test`). **Không có** `javafx-*`, `fontawesomefx`, `client`.

---

## 5. Kết quả build / test trước vs sau

| Mốc kiểm tra | Commit | Phạm vi biên dịch | Kết quả Test |
|---|---|---|---|
| Baseline (`master` / `v-after-server-media`) | `602ad78` | 1 module (cả app + 17 file legacy) | **24/24 pass** (0 fail, 0 error) |
| Bước 1(a) — xóa legacy DB & Mail | `60538e6` | 1 module (62 main + 5 test) | **24/24 pass** (0 fail, 0 error) |
| Bước 1(b) — xóa 13 file legacy UI/Swing | `71d5ec8` | 1 module (50 main + 5 test) | **24/24 pass** (0 fail, 0 error) |
| Bước 1(c) — xóa file `.wav` & cập nhật `.gitignore` | `a87bca4` | 1 module (50 main + 5 test) | **24/24 pass** (0 fail, 0 error) |
| Bước 2 — tách `common` & `server` | `b82dc16` | `common` (8 file) + `server` (24 main + 5 test) | **24/24 pass** (0 fail, 0 error) |
| Bước 3 — tách `client` | `72cc3ef` | `common` (8) + `server` (24+5) + `client` (20+9 res) | **24/24 pass** (0 fail, 0 error) |
| Kiểm tra tay sau Bước 3 | `72cc3ef` | Login, chat, ảnh, voice, bài viết | **Chạy đúng như trước** |

Chi tiết 24 test trong `server/src/test/java`:
- `AuthIntegrationTest`: 5/5 pass
- `MediaIntegrationTest`: 6/6 pass
- `MediaStorageServiceTest`: 3/3 pass
- `MessagingIntegrationTest`: 5/5 pass
- `OtpServiceTest`: 5/5 pass

---

## 6. File legacy đã xóa và tag lưu bản cũ

Toàn bộ các file legacy dưới đây đã được grep kiểm tra 0 tham chiếu trước khi xóa bằng `git rm` trên nhánh `feature/multi-module`. Lịch sử đầy đủ vẫn được lưu giữ trên nhánh `master` tại các tag **`v-after-server-media`** (`602ad78`, ngay trước khi xóa), **`v-after-server-auth`** và **`v-after-refactor`**:

1. **Commit `60538e6` (nhóm DB & Mail phía Client — 3 file):**
   - `src/main/java/com/example/social_network_application/Client/Sql/sqlClient.java`
   - `src/main/java/com/example/social_network_application/Login/Sql/Database.java`
   - `src/main/java/com/example/social_network_application/Login/Mail/MailSender.java`
2. **Commit `71d5ec8` (nhóm UI/Swing/Audio/Demo cũ — 13 file, kèm bỏ export `com.example.social_network_application`):**
   - `src/main/java/com/example/social_network_application/Client/HoverEffectUtil.java`
   - `src/main/java/com/example/social_network_application/Server/View/Save_View.java`
   - `src/main/java/com/example/social_network_application/Login/Xuly/Xu_Ly.java`
   - `src/main/java/com/example/social_network_application/Client/View/NetworkView.java`
   - `src/main/java/com/example/social_network_application/Client/Controller/MessageHandler.java`
   - `src/main/java/com/example/social_network_application/Client/View/NetworkManager.java`
   - `src/main/java/com/example/social_network_application/Client/Util/AudioRecorder.java`
   - `src/main/java/com/example/social_network_application/Client/Util/FileUtils.java`
   - `src/main/java/com/example/social_network_application/Client/Controller/ChatController.java`
   - `src/main/resources/com/example/social_network_application/Client.fxml`
   - `src/main/java/com/example/social_network_application/Client/Main/Client.java`
   - `src/main/java/com/example/social_network_application/Client/Util/AvatarManager.java`
   - `src/main/java/com/example/social_network_application/PhotoPostApp.java`
3. **Commit `a87bca4` (file test âm thanh tồn đọng — 1 file):**
   - `debug_voice_2025-05-06T19-17-15.167947100.wav`

---

## 7. Vấn đề phát hiện nhưng chưa sửa

1. **Module `common` đang chứa code mạng và cấu hình phía Client (phương án T1):**
   - Các lớp `ServerConfig`, `AuthClient`, `MediaClient`, `ChatSocketClient` hiện đặt trong `common` để giữ nguyên 100% tên package/class và giữ `server` test tích hợp chạy được mà không sửa test. Đợt refactor sau có thể tách riêng package hoặc tạo module `client-core` nếu muốn `common` chỉ chứa hằng số, `Protocol` và DTO thuần.
2. **Các launcher phụ trong `client` chưa dọn:**
   - `Main_Application2`, `Main_Application3`, `Chat_App`, `ClientApp` vẫn được giữ lại theo quyết định hiện tại; nên rà soát xóa bớt nếu chỉ dùng `Main_Application` làm entry point duy nhất.
3. **Chưa có `sessionToken` xác thực phiên:**
   - Server vẫn tin `userId` do client gửi lên trong phiên chat và `MEDIA_UPLOAD` (chỉ có kiểm tra user tồn tại + rate limit IP).
   - `MEDIA_DOWNLOAD` chưa yêu cầu xác thực (hiện dựa vào tên UUID khó đoán).
4. **Các vấn đề tồn đọng từ các đợt trước (không nằm trong phạm vi đợt này):**
   - Thông tin kết nối DB / mật khẩu ứng dụng Gmail vẫn còn giá trị mặc định hardcode trong code (`DataBaseConnection`, `MailService`).
   - Mật khẩu vẫn băm SHA-256 không salt để tương thích dữ liệu cũ.
   - `readBinaryPayload` trong luồng chat chưa có giới hạn chặt như luồng media (chat đang giữ giới hạn 10 MB khi gửi ở Client).
   - File ảnh cũ trong thư mục `uploads/` không tự xóa khi người dùng sửa hoặc xóa bài viết.
   - Cảnh báo `filename-based automodules` từ `javac` đối với `mysql-connector-j-9.1.0.jar` (`server`) và `fontawesomefx-8.2.jar` (`client`).

---

## 8. Việc cần quyết định tiếp theo (`jpackage` & hoàn tất nhánh)

1. **Đóng gói bộ cài / app độc lập cho Client bằng `jpackage` (JDK 21):**
   - Đóng gói từ `client/target/client-1.0-SNAPSHOT.jar` và `client/target/libs/` thành `app-image` hoặc installer `.exe` cho các máy bạn bè trong LAN không cần cài Java/Maven.
   - **Lưu ý kỹ thuật cần chốt trước khi làm `jpackage`:**
     - `fontawesomefx-8.2.jar` là automatic module (không có `module-info.class`), nên `jlink` không thể đưa thẳng vào custom runtime image module-path mà cần chiến lược đóng gói phù hợp (ví dụ non-modular `--input` với `jpackage` kèm toàn bộ `javafx` + `libs` trên classpath/module-path phù hợp, hoặc kiểm thử `jpackage` trực tiếp).
     - Cần chốt vị trí đọc `client.properties` khi chạy từ file `.exe` đã cài (ví dụ ưu tiên cạnh file thực thi / `user.home/.wavetalk/client.properties` hoặc thêm ô nhập IP Server trên UI Login ở đợt riêng).
2. **Đóng gói Server triển khai:**
   - Đóng gói thư mục phân phối cho máy Server gồm `server-1.0-SNAPSHOT.jar`, `server/target/libs/`, `server.properties.example` và script `.bat`/`.ps1` khởi chạy.
3. **Merge nhánh `feature/multi-module` vào `master`:**
   - Quyết định thời điểm merge `--no-ff` vào `master` và gắn tag mới (ví dụ `v-after-multi-module`).
