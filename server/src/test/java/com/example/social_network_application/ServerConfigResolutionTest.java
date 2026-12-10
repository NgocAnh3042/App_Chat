package com.example.social_network_application;

import com.example.social_network_application.Client.Config.ServerConfig;
import com.example.social_network_application.Server.Rmi.RmiServerConfig;
import com.example.social_network_application.Server.Service.MediaStorageService;
import com.example.social_network_application.Server.Service.MediaStorageService.StrayUploadWarning;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ServerConfigResolutionTest {

    @TempDir
    Path tempDir;

    @Test
    void findsServerPropertiesInCwdBeforeParent() throws Exception {
        Path parentDir = Files.createDirectories(tempDir.resolve("outer"));
        Path cwdDir = Files.createDirectories(parentDir.resolve("inner"));
        Path parentCfg = Files.writeString(parentDir.resolve("server.properties"), "rmi.registry.port=1099\n");
        Path cwdCfg = Files.writeString(cwdDir.resolve("server.properties"), "rmi.registry.port=2099\n");

        Path resolved = RmiServerConfig.resolveServerConfigFile(null, cwdDir, null);
        assertEquals(cwdCfg.toAbsolutePath().normalize(), resolved);
        assertNotEquals(parentCfg.toAbsolutePath().normalize(), resolved);
    }

    @Test
    void findsServerPropertiesInParentUpToThreeLevels() throws Exception {
        Path root = Files.createDirectories(tempDir.resolve("root"));
        Path level1 = Files.createDirectories(root.resolve("l1"));
        Path level2 = Files.createDirectories(level1.resolve("l2"));
        Path level3 = Files.createDirectories(level2.resolve("l3"));
        Path level4 = Files.createDirectories(level3.resolve("l4"));
        Path rootCfg = Files.writeString(root.resolve("server.properties"), "rmi.registry.port=1099\n");

        assertEquals(rootCfg.toAbsolutePath().normalize(),
                RmiServerConfig.resolveServerConfigFile(null, level3, null));
        assertNull(RmiServerConfig.resolveServerConfigFile(null, level4, null));
    }

    @Test
    void findsServerPropertiesFromCodeLocationWhenRunFromOuterCwd() throws Exception {
        Path outer = Files.createDirectories(tempDir.resolve("outer"));
        Path repo = Files.createDirectories(outer.resolve("repo"));
        Path serverClasses = Files.createDirectories(repo.resolve("server/target/classes"));
        Path repoCfg = Files.writeString(repo.resolve("server.properties"), "uploads.dir=uploads\n");

        Path resolved = RmiServerConfig.resolveServerConfigFile(null, outer, serverClasses);
        assertEquals(repoCfg.toAbsolutePath().normalize(), resolved);
    }

    @Test
    void explicitSystemConfigAndUploadsOverrideFile() throws Exception {
        Path outer = Files.createDirectories(tempDir.resolve("outer"));
        Path customCfg = Files.writeString(tempDir.resolve("custom.properties"), "uploads.dir=from_custom\n");
        Files.writeString(outer.resolve("server.properties"), "uploads.dir=from_cwd\n");

        Path resolvedCfg = RmiServerConfig.resolveServerConfigFile(customCfg.toString(), outer, null);
        assertEquals(customCfg.toAbsolutePath().normalize(), resolvedCfg);

        Path overrideUploads = tempDir.resolve("override_uploads");
        Path resolvedUploadsFromSysProp = MediaStorageService.resolveConfiguredUploadDir(
                overrideUploads.toString(), customCfg.toString(), outer, null);
        assertEquals(overrideUploads.toAbsolutePath().normalize(), resolvedUploadsFromSysProp);
    }

    @Test
    void relativeUploadsDirInServerPropertiesResolvesAgainstConfigDirNotCwd() throws Exception {
        Path outer = Files.createDirectories(tempDir.resolve("outer"));
        Path repo = Files.createDirectories(outer.resolve("repo"));
        Path serverJar = repo.resolve("server/target/server-1.0-SNAPSHOT.jar");
        Files.createDirectories(serverJar.getParent());
        Files.write(serverJar, new byte[0]);
        Files.writeString(repo.resolve("server.properties"), "uploads.dir=data/uploads\n");

        Path resolvedUploads = MediaStorageService.resolveConfiguredUploadDir(null, null, outer, serverJar);
        assertEquals(repo.resolve("data/uploads").toAbsolutePath().normalize(), resolvedUploads);
    }

    @Test
    void defaultsUploadsNextToConfigFileOrProjectRootOrCwd() throws Exception {
        // Case 1: Có server.properties nhưng không khai báo uploads.dir -> mặc định cạnh server.properties
        Path cfgParent = Files.createDirectories(tempDir.resolve("with_cfg"));
        Path fakeCwd = Files.createDirectories(tempDir.resolve("other_cwd"));
        Files.writeString(cfgParent.resolve("server.properties"), "rmi.registry.port=1099\n");
        assertEquals(cfgParent.resolve("uploads").toAbsolutePath().normalize(),
                MediaStorageService.resolveConfiguredUploadDir(null, null, fakeCwd, cfgParent));

        // Case 2: Không có server.properties, nhưng tìm được project root (pom.xml + thư mục server/)
        Path projectRoot = Files.createDirectories(tempDir.resolve("proj"));
        Path serverClasses = Files.createDirectories(projectRoot.resolve("server/target/classes"));
        Files.writeString(projectRoot.resolve("pom.xml"), "<project/>\n");
        assertEquals(projectRoot.resolve("uploads").toAbsolutePath().normalize(),
                MediaStorageService.resolveConfiguredUploadDir(null, null, fakeCwd, serverClasses));

        // Case 3: Không có cả server.properties lẫn project root -> rơi về CWD/uploads
        Path isolatedCwd = Files.createDirectories(tempDir.resolve("isolated_cwd"));
        assertEquals(isolatedCwd.resolve("uploads").toAbsolutePath().normalize(),
                MediaStorageService.resolveConfiguredUploadDir(null, null, isolatedCwd, null));
    }

    @Test
    void detectsStrayUuidImagesInCwdOrParentWithoutModifyingFiles() throws Exception {
        Path outer = Files.createDirectories(tempDir.resolve("outer"));
        Path repo = Files.createDirectories(outer.resolve("repo"));
        Path selectedUploads = Files.createDirectories(repo.resolve("uploads"));
        Path strayUploads = Files.createDirectories(outer.resolve("uploads"));

        String uuidFile = UUID.randomUUID() + ".jpg";
        Path strayImg = Files.write(strayUploads.resolve(uuidFile), "abc".getBytes(StandardCharsets.UTF_8));
        Files.write(strayUploads.resolve("readme.txt"), "ignore".getBytes(StandardCharsets.UTF_8));

        List<StrayUploadWarning> warnings = MediaStorageService.findStrayUploadDirs(selectedUploads, outer);
        assertEquals(1, warnings.size());
        assertEquals(strayUploads.toAbsolutePath().normalize(), warnings.get(0).directory());
        assertEquals(1L, warnings.get(0).mediaFileCount());
        assertTrue(Files.exists(strayImg), "Không được tự di chuyển hay xóa ảnh ở thư mục lệch chỗ");
    }

    @Test
    void clientServerConfigFindsExplicitCwdAndJpackageParentDir() throws Exception {
        Path appImageRoot = Files.createDirectories(tempDir.resolve("WaveTalk-Client"));
        Path appDir = Files.createDirectories(appImageRoot.resolve("app"));
        Path commonJar = Files.write(appDir.resolve("common-1.0-SNAPSHOT.jar"), new byte[0]);
        Path clientCfg = Files.writeString(appImageRoot.resolve("client.properties"), "host=192.168.1.14\n");
        Path randomCwd = Files.createDirectories(tempDir.resolve("desktop"));

        // Mở qua shortcut với CWD khác -> tìm thấy client.properties cạnh WaveTalk.exe (cha của app/)
        assertEquals(clientCfg.toAbsolutePath().normalize(),
                ServerConfig.resolveClientConfigFile(null, randomCwd, commonJar));

        // CWD có client.properties -> ưu tiên CWD trước app/
        Path cwdCfg = Files.writeString(randomCwd.resolve("client.properties"), "host=10.0.0.5\n");
        assertEquals(cwdCfg.toAbsolutePath().normalize(),
                ServerConfig.resolveClientConfigFile(null, randomCwd, commonJar));

        // -Dwavetalk.client.config ưu tiên cao nhất
        Path explicitCfg = Files.writeString(tempDir.resolve("override-client.properties"), "host=127.0.0.1\n");
        assertEquals(explicitCfg.toAbsolutePath().normalize(),
                ServerConfig.resolveClientConfigFile(explicitCfg.toString(), randomCwd, commonJar));
    }
}
