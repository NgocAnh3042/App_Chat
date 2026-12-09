package com.example.social_network_application.Client.Util;

import com.example.social_network_application.Client.View.NetworkManager;

import javax.sound.sampled.*;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.function.Consumer;

public class AudioRecorder {
    private boolean isRecording = false;
    private TargetDataLine microphone;
    private ByteArrayOutputStream audioOutputStream;

    public void toggleRecording(boolean isPublic, String recipientId, NetworkManager networkManager,
                                Consumer<String> displayCallback, Consumer<String> errorCallback) {
        if (!isRecording) {
            startRecording();
            displayCallback.accept("Đang ghi âm...");
        } else {
            stopRecording();
            byte[] audioData = audioOutputStream.toByteArray();
            if (audioData.length > 0 && audioData.length <= 10 * 1024 * 1024) {
                String fileName = "voice_" + LocalDateTime.now().toString().replace(":", "-") + ".wav";
                try {
                    networkManager.sendFile("VOICE", fileName, audioData, recipientId, isPublic);
                    displayCallback.accept(fileName);
                } catch (IOException e) {
                    errorCallback.accept("Lỗi gửi ghi âm!");
                }
            } else {
                errorCallback.accept(audioData.length == 0 ? "Ghi âm không thành công!" :
                        "Ghi âm quá lớn! Vui lòng ghi âm ngắn hơn.");
            }
        }
    }

    private void startRecording() {
        try {
            AudioFormat format = new AudioFormat(44100, 16, 1, true, false);
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
            microphone = (TargetDataLine) AudioSystem.getLine(info);
            microphone.open(format);
            microphone.start();

            audioOutputStream = new ByteArrayOutputStream();
            isRecording = true;

            new Thread(() -> {
                byte[] buffer = new byte[4096];
                while (isRecording) {
                    int bytesRead = microphone.read(buffer, 0, buffer.length);
                    if (bytesRead > 0) {
                        audioOutputStream.write(buffer, 0, bytesRead);
                    }
                }
            }).start();
        } catch (LineUnavailableException e) {
            throw new RuntimeException("Cannot access microphone", e);
        }
    }

    public void stopRecording() {
        if (isRecording) {
            isRecording = false;
            microphone.stop();
            microphone.close();
            try {
                audioOutputStream.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public void playAudio(byte[] audioData, boolean isPublic, Consumer<String> errorCallback) {
        // Logic phát âm thanh tương tự code gốc
    }
}