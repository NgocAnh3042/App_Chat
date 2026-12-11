package com.example.social_network_application.Client.Service;

import com.example.social_network_application.Client.Config.ServerConfig;
import com.example.social_network_application.Rmi.Client.RmiMediaClient;
import com.example.social_network_application.Rmi.Client.RmiMediaClient.DownloadResult;
import javafx.application.Platform;
import javafx.scene.image.Image;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.lang.ref.SoftReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Cache ảnh 2 tầng (RAM + thư mục ~/.wavetalk/cache) và tải ảnh hoàn toàn bất đồng bộ khỏi JavaFX thread.
 */
public final class ImageCache {

    private static final Pattern SERVER_MEDIA_ID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.(png|jpg|jpeg|gif)$"
    );

    private record LoadCallbacks(Consumer<Image> onLoaded, Runnable onError) {}

    private static final Map<String, SoftReference<Image>> MEMORY_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, List<LoadCallbacks>> IN_FLIGHT = new ConcurrentHashMap<>();
    private static final ExecutorService DOWNLOAD_EXECUTOR = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "wavetalk-image-loader");
        t.setDaemon(true);
        return t;
    });

    private ImageCache() {
    }

    public static boolean isServerMediaId(String ref) {
        return ref != null && SERVER_MEDIA_ID_PATTERN.matcher(ref.trim()).matches();
    }

    /**
     * Chỉ kiểm tra RAM cache để không chặn JavaFX Application Thread bằng I/O đĩa.
     */
    public static Image getIfReady(String ref) {
        if (ref == null || ref.trim().isEmpty()) {
            return null;
        }
        String key = ref.trim();
        SoftReference<Image> cachedRef = MEMORY_CACHE.get(key);
        if (cachedRef != null) {
            Image cached = cachedRef.get();
            if (cached != null && !cached.isError()) {
                return cached;
            }
            MEMORY_CACHE.remove(key);
        }
        return null;
    }

    public static void loadImageAsync(String ref, Consumer<Image> onLoaded, Runnable onError) {
        Image ready = getIfReady(ref);
        if (ready != null) {
            runOnFx(() -> {
                if (onLoaded != null) onLoaded.accept(ready);
            });
            return;
        }

        if (ref == null || ref.trim().isEmpty()) {
            runOnFx(() -> {
                if (onError != null) onError.run();
            });
            return;
        }

        String key = ref.trim();
        LoadCallbacks callback = new LoadCallbacks(onLoaded, onError);
        boolean[] isFirstRequest = {false};
        IN_FLIGHT.compute(key, (k, existing) -> {
            if (existing == null) {
                isFirstRequest[0] = true;
                List<LoadCallbacks> list = new ArrayList<>();
                list.add(callback);
                return list;
            }
            existing.add(callback);
            return existing;
        });

        if (isFirstRequest[0]) {
            DOWNLOAD_EXECUTOR.submit(() -> fetchAndNotify(key));
        }
    }

    private static void fetchAndNotify(String key) {
        Image loadedImage = null;
        try {
            if (isServerMediaId(key)) {
                Path diskFile = ServerConfig.getCacheDir().resolve(key).normalize();
                if (Files.isRegularFile(diskFile)) {
                    byte[] diskBytes = Files.readAllBytes(diskFile);
                    if (diskBytes.length > 0) {
                        Image diskImg = new Image(new ByteArrayInputStream(diskBytes));
                        if (!diskImg.isError()) {
                            MEMORY_CACHE.put(key, new SoftReference<>(diskImg));
                            loadedImage = diskImg;
                        }
                    }
                }
                if (loadedImage == null) {
                    DownloadResult res = new RmiMediaClient().downloadImage(key);
                    if (res.ok() && res.data() != null && res.data().length > 0) {
                        writeToDiskCache(key, res.data());
                        Image candidate = new Image(new ByteArrayInputStream(res.data()));
                        if (!candidate.isError()) {
                            MEMORY_CACHE.put(key, new SoftReference<>(candidate));
                            loadedImage = candidate;
                        }
                    } else if (!res.ok()) {
                        System.err.println("[IMAGE CACHE] Không thể tải ảnh '" + key + "': " + res.message());
                    }
                }
            } else {
                File localFile = new File(key);
                if (localFile.exists() && localFile.isFile()) {
                    Image localImg = new Image(localFile.toURI().toString());
                    if (!localImg.isError()) {
                        MEMORY_CACHE.put(key, new SoftReference<>(localImg));
                        loadedImage = localImg;
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[IMAGE CACHE] Lỗi đọc/tải ảnh '" + key + "': " + e.getMessage());
        }

        List<LoadCallbacks> waiters = IN_FLIGHT.remove(key);
        if (waiters == null || waiters.isEmpty()) {
            return;
        }
        Image finalImage = loadedImage;
        Platform.runLater(() -> {
            for (LoadCallbacks cb : waiters) {
                if (finalImage != null) {
                    if (cb.onLoaded() != null) cb.onLoaded().accept(finalImage);
                } else {
                    if (cb.onError() != null) cb.onError().run();
                }
            }
        });
    }

    private static void writeToDiskCache(String mediaId, byte[] data) {
        try {
            Path cacheDir = ServerConfig.getCacheDir().toAbsolutePath().normalize();
            Files.createDirectories(cacheDir);
            Path target = cacheDir.resolve(mediaId).normalize();
            if (target.startsWith(cacheDir)) {
                Files.write(target, data);
            }
        } catch (IOException ignored) {
        }
    }

    private static void runOnFx(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }
}
