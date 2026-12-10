package com.example.social_network_application;

import com.example.social_network_application.Server.Service.MediaStorageService;
import com.example.social_network_application.Server.Service.MediaStorageService.MediaValidationException;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class MediaStorageServiceTest {

    @TempDir
    Path tempDir;

    private static byte[] samplePng() {
        return new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};
    }

    private static byte[] sampleJpeg() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 0x4A, 0x46};
    }

    private static byte[] sampleGif() {
        return "GIF89a\u0001\u0000\u0001\u0000".getBytes(StandardCharsets.US_ASCII);
    }

    @Test
    void saveAndLoadValidImagesGeneratesUuidAndIgnoresClientPath() throws Exception {
        MediaStorageService storage = new MediaStorageService(tempDir);

        String pngId = storage.saveImage("../../evil/photo.PNG", samplePng());
        String jpgId = storage.saveImage("avatar.jpeg", sampleJpeg());
        String gifId = storage.saveImage("anim.gif", sampleGif());

        assertTrue(MediaStorageService.isValidMediaId(pngId));
        assertTrue(pngId.endsWith(".png"));
        assertFalse(pngId.contains("evil"));
        assertArrayEquals(samplePng(), storage.loadImage(pngId));

        assertTrue(jpgId.endsWith(".jpeg"));
        assertArrayEquals(sampleJpeg(), storage.loadImage(jpgId));

        assertTrue(gifId.endsWith(".gif"));
        assertArrayEquals(sampleGif(), storage.loadImage(gifId));
    }

    @Test
    void saveRejectsInvalidExtensionSpoofedMagicBytesEmptyAndOversized() {
        MediaStorageService storage = new MediaStorageService(tempDir);

        MediaValidationException badExt = assertThrows(MediaValidationException.class,
                () -> storage.saveImage("malware.exe", samplePng()));
        assertEquals(Protocol.MEDIA_INVALID_TYPE, badExt.getCode());

        MediaValidationException webpExt = assertThrows(MediaValidationException.class,
                () -> storage.saveImage("pic.webp", samplePng()));
        assertEquals(Protocol.MEDIA_INVALID_TYPE, webpExt.getCode());

        MediaValidationException spoofedMagic = assertThrows(MediaValidationException.class,
                () -> storage.saveImage("fake.png", "not-a-png".getBytes(StandardCharsets.UTF_8)));
        assertEquals(Protocol.MEDIA_INVALID_TYPE, spoofedMagic.getCode());

        MediaValidationException emptyData = assertThrows(MediaValidationException.class,
                () -> storage.saveImage("empty.png", new byte[0]));
        assertEquals(Protocol.MEDIA_INVALID_TYPE, emptyData.getCode());

        byte[] tooBig = new byte[(int) Constants.MAX_MEDIA_IMAGE_SIZE + 1];
        System.arraycopy(samplePng(), 0, tooBig, 0, samplePng().length);
        MediaValidationException oversized = assertThrows(MediaValidationException.class,
                () -> storage.saveImage("huge.png", tooBig));
        assertEquals(Protocol.MEDIA_TOO_LARGE, oversized.getCode());
    }

    @Test
    void loadRejectsPathTraversalAndMalformedIds() throws Exception {
        MediaStorageService storage = new MediaStorageService(tempDir);

        for (String malicious : new String[]{
                "../secret.png",
                "..\\secret.png",
                "sub/12345678-1234-1234-1234-123456789012.png",
                "not-a-uuid.png",
                ""
        }) {
            MediaValidationException ex = assertThrows(MediaValidationException.class,
                    () -> storage.loadImage(malicious));
            assertEquals(Protocol.MEDIA_INVALID_NAME, ex.getCode());
        }

        assertNull(storage.loadImage("12345678-1234-1234-1234-123456789012.png"));
    }
}
