package com.example.social_network_application.Client.Util;

import com.example.social_network_application.Client.View.NetworkManager;
import javafx.stage.FileChooser;
import javax.swing.JOptionPane;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.function.BiConsumer;

public class FileUtils {
    public void chooseAndSendFile(FileChooser fileChooser, boolean isPublic, String recipientId,
                                  NetworkManager networkManager, String privateType, String publicType,
                                  BiConsumer<String, byte[]> displayCallback) {
        File file = fileChooser.showOpenDialog(null);
        if (file != null) {
            try {
                if (file.length() > 10 * 1024 * 1024) {
                    JOptionPane.showMessageDialog(null, "File quá lớn! Vui lòng chọn file nhỏ hơn 10MB.");
                    return;
                }
                FileInputStream fis = new FileInputStream(file);
                byte[] data = fis.readAllBytes();
                fis.close();

                networkManager.sendFile(privateType, file.getName(), data, recipientId, isPublic);
                displayCallback.accept(file.getName(), data);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null, "Lỗi gửi file!");
                e.printStackTrace();
            }
        }
    }

    public void saveFile(String fileName, byte[] fileData) {
        try {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setInitialFileName(fileName);
            fileChooser.setTitle("Lưu file");
            File file = fileChooser.showSaveDialog(null);
            if (file != null) {
                FileOutputStream fos = new FileOutputStream(file);
                fos.write(fileData);
                fos.close();
                JOptionPane.showMessageDialog(null, "Đã lưu file về máy thành công");
            }
        } catch (IOException e) {
            JOptionPane.showMessageDialog(null, "Lỗi lưu file thất bại");
            e.printStackTrace();
        }
    }
}