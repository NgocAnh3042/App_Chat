package com.example.social_network_application.Client.Controller;

import com.example.social_network_application.Client.Model.UserSession;
import com.example.social_network_application.Client.Util.AvatarManager;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.FileChooser;
import javax.sound.sampled.*;
import javax.swing.*;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChatController {

    @FXML
    private ImageView image;
    @FXML
    private ImageView image2;
    @FXML
    private VBox vbox_chat;
    @FXML
    private VBox chat_tong;
    @FXML
    private TextField txtcontent;
    @FXML
    private Label lb_name;
    @FXML
    private VBox vbox_list;
    @FXML
    private Button emojiIconn;
    @FXML
    private Button ChatTong;
    @FXML
    private ScrollPane PanePrivate;
    @FXML
    private ScrollPane PaneTong;
    @FXML
    private Label nameclient;
    private boolean isRecording = false;
    private TargetDataLine microphone;
    private ByteArrayOutputStream audioOutputStream;

    private boolean privatePublic;
    private String id;
    private String username;
    private Socket socket;
    private DataOutputStream out;
    private DataInputStream in;
    private volatile boolean running = true;
    private String selectedClientId;
    private Map<String, String> clientMap = new HashMap<>();
    private Map<HBox, byte[]> fileDataMap = new HashMap<>();

    // Hàm mã hóa
    public static String encode(String input) {
        return Base64.getEncoder().encodeToString(input.getBytes(StandardCharsets.UTF_8));
    }

    // Hàm giải mã
    public static String decode(String encoded) {
        try {
            byte[] decodedBytes = Base64.getDecoder().decode(encoded);
            return new String(decodedBytes, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return "[Lỗi: Không thể giải mã - Chuỗi không hợp lệ]";
        }
    }

    public void initialize() {
        id = String.valueOf(UserSession.getInstance().getUserId());
        username = UserSession.getInstance().getName();

        AvatarManager manager = new AvatarManager();
        String url = manager.getAvatarById(id);
        Image imagee = new Image(new File(url).toURI().toString());
        image.setImage(imagee);
        double radius = image.getFitWidth() / 2;
        Circle clip = new Circle(radius, radius, radius);
        image.setClip(clip);

        nameclient.setText(username);

        try {
            socket = new Socket("localhost", 1234);
            out = new DataOutputStream(socket.getOutputStream());
            in = new DataInputStream(socket.getInputStream());
        } catch (IOException e) {
            e.printStackTrace();
            displayMessage_user_other("Không thể kết nối tới server!", false, false);
            return;
        }

        try {
            out.writeUTF(id);
            out.writeUTF(username);
            out.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }

        try {
            out.writeUTF("GET_CLIENTS");
            out.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }

        new Thread(() -> {
            while (running) {
                try {
                    if (socket.isClosed() || !socket.isConnected()) {
                        break;
                    }
                    String type = in.readUTF();
                    if (type.equals("TEXT")) {
                        String senderId = in.readUTF();
                        String msg = in.readUTF();
                        System.out.println("[CLIENT] Nhận TEXT từ " + senderId + ": " + msg);
                        if (selectedClientId != null && senderId.equals(selectedClientId)) {
                            Platform.runLater(() -> displayMessage_user_other(msg, false, false));
                        }
                    } else if (type.equals("TONG")) {
                        String senderId = in.readUTF();
                        String content = in.readUTF();
                        Platform.runLater(() -> displayMessage_user_other(content, senderId.equals(id), true));
                    } else if (type.equals("CLIENT_LIST")) {
                        String clientList = in.readUTF();
                        System.out.println("[CLIENT] Nhận CLIENT_LIST: " + clientList);
                        Platform.runLater(() -> displayClientList(clientList));
                    } else if (type.equals("MESSAGES")) {
                        int count = in.readInt();
                        System.out.println("[CLIENT] Nhận MESSAGES, count: " + count);
                        List<String> senderIds = new ArrayList<>();
                        List<String> types = new ArrayList<>();
                        List<byte[]> contents = new ArrayList<>();
                        List<String> fileNames = new ArrayList<>();
                        boolean error = false;
                        for (int i = 0; i < count; i++) {
                            try {
                                String senderId = in.readUTF();
                                String msgType = in.readUTF();
                                byte[] content;
                                if (msgType.equals("MESSAGE")) {
                                    content = in.readUTF().getBytes();
                                } else {
                                    long size = in.readLong();
                                    content = new byte[(int) size];
                                    in.readFully(content);
                                }
                                String fileName = in.readUTF();
                                senderIds.add(senderId);
                                types.add(msgType);
                                contents.add(content);
                                fileNames.add(fileName);
                            } catch (IOException e) {
                                System.out.println("[CLIENT] Lỗi đọc tin nhắn thứ " + i + ": " + e.getMessage());
                                error = true;
                                break;
                            }
                        }
                        if (!error) {
                            Platform.runLater(() -> {
                                vbox_chat.getChildren().clear();
                                for (int i = 0; i < senderIds.size(); i++) {
                                    boolean isSender = senderIds.get(i).equals(id);
                                    String msgType = types.get(i);
                                    byte[] content = contents.get(i);
                                    String fileName = fileNames.get(i);
                                    if (msgType.equals("MESSAGE")) {
                                        displayMessage_user_other(new String(content), isSender, false);
                                    } else if (msgType.equals("IMAGE")) {
                                        displayImage(fileName, content, isSender, false);
                                    } else if (msgType.equals("FILE")) {
                                        displayFileMessage(fileName, content, isSender, false);
                                    } else if (msgType.equals("VOICE")) {
                                        displayVoice(fileName, content, isSender, false);
                                    }
                                }
                                if (senderIds.isEmpty()) {
                                    displayMessage_user_other("Không có tin nhắn.", false, false);
                                }
                            });
                        } else {
                            Platform.runLater(() -> displayMessage_user_other("Lỗi tải lịch sử tin nhắn!", false, false));
                        }
                    } else if (type.equals("IMAGE")) {
                        String senderName = in.readUTF();
                        String imageName = in.readUTF();
                        long size = in.readLong();
                        byte[] imageData = new byte[(int) size];
                        in.readFully(imageData);
                        System.out.println("[CLIENT] Nhận IMAGE từ " + senderName + ": " + imageName);
                        Platform.runLater(() -> {
                            boolean isSender = senderName.equals(username);
                            if (selectedClientId != null && (isSender || clientMap.get(selectedClientId).equals(senderName))) {
                                displayImage(imageName, imageData, isSender, false);
                            }
                        });
                    } else if (type.equals("TONG_IMAGE")) {
                        String senderName = in.readUTF();
                        String imageName = in.readUTF();
                        long size = in.readLong();
                        byte[] imageData = new byte[(int) size];
                        in.readFully(imageData);
                        System.out.println("[CLIENT] Nhận TONG_IMAGE từ " + senderName + ": " + imageName);
                        Platform.runLater(() -> displayImage(imageName, imageData, senderName.equals(username), true));
                    } else if (type.equals("FILE")) {
                        String senderName = in.readUTF();
                        String fileName = in.readUTF();
                        long size = in.readLong();
                        byte[] fileData = new byte[(int) size];
                        in.readFully(fileData);
                        System.out.println("[CLIENT] Nhận FILE từ " + senderName + ": " + fileName);
                        Platform.runLater(() -> {
                            boolean isSender = senderName.equals(username);
                            if (selectedClientId != null && (isSender || clientMap.get(selectedClientId).equals(senderName))) {
                                displayFileMessage(fileName, fileData, isSender, false);
                            }
                        });
                    } else if (type.equals("TONG_FILE")) {
                        String senderName = in.readUTF();
                        String fileName = in.readUTF();
                        long size = in.readLong();
                        byte[] fileData = new byte[(int) size];
                        in.readFully(fileData);
                        System.out.println("[CLIENT] Nhận TONG_FILE từ " + senderName + ": " + fileName);
                        Platform.runLater(() -> displayFileMessage(fileName, fileData, senderName.equals(username), true));
                    } else if (type.equals("VOICE")) {
                        String senderName = in.readUTF();
                        String voiceName = in.readUTF();
                        long size = in.readLong();
                        byte[] voiceData = new byte[(int) size];
                        in.readFully(voiceData);
                        System.out.println("[CLIENT] Nhận VOICE từ " + senderName + ": " + voiceName);
                        Platform.runLater(() -> {
                            boolean isSender = senderName.equals(username);
                            if (selectedClientId != null && (isSender || clientMap.get(selectedClientId).equals(senderName))) {
                                displayVoice(voiceName, voiceData, isSender, false);
                            }
                        });
                    } else if (type.equals("TONG_VOICE")) {
                        String senderName = in.readUTF();
                        String voiceName = in.readUTF();
                        long size = in.readLong();
                        byte[] voiceData = new byte[(int) size];
                        in.readFully(voiceData);
                        System.out.println("[CLIENT] Nhận TONG_VOICE từ " + senderName + ": " + voiceName);
                        Platform.runLater(() -> displayVoice(voiceName, voiceData, senderName.equals(username), true));
                    } else if (type.equals("TONG_EMOJI")) {
                        String senderName = in.readUTF();
                        String emoji = in.readUTF();
                        System.out.println("[CLIENT] Nhận TONG_EMOJI từ " + senderName + ": " + emoji);
                        Platform.runLater(() -> displayMessage_user_other(senderName + ": " + emoji, senderName.equals(username), true));
                    }
                } catch (IOException e) {
                    if (running) {
                        System.out.println("[CLIENT] Lỗi nhận dữ liệu: " + e.getMessage());
                        Platform.runLater(() -> displayMessage_user_other("Mất kết nối với server!", false, false));
                    }
                    break;
                }
            }
        }).start();
    }

    @FXML
    private void OnClickTong() {
        PanePrivate.setVisible(false);
        PaneTong.setVisible(true);
        privatePublic = true;
    }

    @FXML
    private void onLock() {
        String message = txtcontent.getText().trim();
        if (message.isEmpty()) {
            displayMessage_user_other("Vui lòng nhập tin nhắn để mã hóa!", false, privatePublic);
            return;
        }
        String encodedMessage = encode(message);
        txtcontent.setText(encodedMessage);
        displayMessage_user_other("Tin nhắn đã được mã hóa!", false, privatePublic);
    }

    @FXML
    private void unLock() {
        String message = txtcontent.getText().trim();
        if (message.isEmpty()) {
            displayMessage_user_other("Vui lòng nhập tin nhắn để giải mã!", false, privatePublic);
            return;
        }
        String decodedMessage = decode(message);
        txtcontent.setText(decodedMessage);
        displayMessage_user_other("Tin nhắn đã được giải mã!", false, privatePublic);
    }

    private void displayClientList(String clientList) {
        System.out.println("[CLIENT] Nhận danh sách client: " + clientList);
        vbox_list.getChildren().clear();
        clientMap.clear();

        if (clientList.isEmpty()) {
            return;
        }

        String[] clients = clientList.split(",");
        for (String client : clients) {
            String[] parts = client.split(":");
            if (parts.length != 2) continue;
// Tách Id và Tên client ra
            String clientId = parts[0];
            String clientName = parts[1];
            if (clientId.equals(id)){
                continue;
            }
            clientMap.put(clientId, clientName);
// Tạo hộp danh bạ cho client
            HBox friendBox = new HBox(10);
            friendBox.setPadding(new Insets(5));
            friendBox.setStyle("-fx-border-color: lightgray; -fx-border-width: 0 0 1 0;");

            Label nameLabel = new Label(clientName);
            friendBox.getChildren().add(nameLabel);
//            Set data = id cho Hbox Client
            friendBox.setUserData(clientId);

//            Khi nhấn vào Hbox
            friendBox.setOnMouseClicked(event -> {
                PaneTong.setVisible(false);
                PanePrivate.setVisible(true);
                privatePublic = false;
                selectedClientId = (String) friendBox.getUserData();
                lb_name.setText(clientName);
                try {
                    out.writeUTF("GET_MESSAGES");
                    out.writeUTF(selectedClientId);
                    out.flush();
                    System.out.println("[CLIENT] Gửi GET_MESSAGES cho " + selectedClientId);
                } catch (IOException e) {
                    displayMessage_user_other("Lỗi gửi yêu cầu tin nhắn!", false, false);
                }
            });

            vbox_list.getChildren().add(friendBox);
        }
    }

    private void displayMessage_user_other(String messageText, boolean isSender, boolean isPublic) {
        Text text = new Text(messageText);
        text.setFill(isSender ? Color.WHITE : Color.BLACK);

        TextFlow textFlow = new TextFlow(text);
        textFlow.setPadding(new Insets(10));
        textFlow.setMaxWidth(300);
        textFlow.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                "; -fx-background-radius: 15;");

        HBox messageBox = new HBox(textFlow);
        messageBox.setPadding(new Insets(5));
        messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

        if (isPublic) {
            chat_tong.getChildren().add(messageBox);
        } else {
            vbox_chat.getChildren().add(messageBox);
        }
    }

    @FXML
    public void onSendButton() {
        String messageText = txtcontent.getText();
        if (!messageText.isEmpty()) {
            try {
                if (socket.isClosed() || !socket.isConnected()) {
                    displayMessage_user_other("Mất kết nối với server!", false, privatePublic);
                    return;
                }
                if (!privatePublic) {
                    if (selectedClientId != null) {
                        out.writeUTF("MESSAGE");
                        out.writeUTF(selectedClientId);
                        out.writeUTF(messageText);
                        out.flush();
                        displayMessage(messageText, true, false);
                    }
                } else {
                    out.writeUTF("TONG");
                    out.writeUTF(messageText);
                    out.flush();
                    displayMessage(messageText, true, true);
                }
                txtcontent.clear();
            } catch (IOException e) {
                displayMessage_user_other("Lỗi khi gửi tin nhắn!", false, privatePublic);
            }
        }
    }

    private void displayMessage(String messageText, boolean isSender, boolean isPublic) {
        Text text = new Text(messageText);
        text.setFill(isSender ? Color.WHITE : Color.BLACK);

        TextFlow textFlow = new TextFlow(text);
        textFlow.setPadding(new Insets(10));
        textFlow.setMaxWidth(300);
        textFlow.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                "; -fx-background-radius: 15;");

        HBox messageBox = new HBox(textFlow);
        messageBox.setPadding(new Insets(5));
        messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

        if (isPublic) {
            chat_tong.getChildren().add(messageBox);
        } else {
            vbox_chat.getChildren().add(messageBox);
        }
    }

    public void stop() {
        running = false;
        try {
            if (socket != null) socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void onPictureClick() {
        if (!privatePublic && selectedClientId == null) {
            displayMessage_user_other("Vui lòng chọn người nhận!", false, false);
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg")
        );
        File file = fileChooser.showOpenDialog(null);

        if (file != null) {
            try {
                if (file.length() > 10 * 1024 * 1024) { // Giới hạn 10MB
                    displayMessage_user_other("Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 10MB.", false, privatePublic);
                    return;
                }
                FileInputStream fis = new FileInputStream(file);
                byte[] imageData = fis.readAllBytes();
                fis.close();

                if (privatePublic) {
                    out.writeUTF("TONG_IMAGE");
                    out.writeUTF(file.getName());
                } else {
                    out.writeUTF("IMAGE");
                    out.writeUTF(selectedClientId);
                    out.writeUTF(file.getName());
                }
                out.writeLong(imageData.length);
                out.write(imageData);
                out.flush();

                Platform.runLater(() -> displayImage(file.getName(), imageData, true, privatePublic));
            } catch (IOException e) {
                Platform.runLater(() -> displayMessage_user_other("Lỗi gửi ảnh!", false, privatePublic));
                e.printStackTrace();
            }
        }
    }

    private void displayImage(String imageName, byte[] imageData, boolean isSender, boolean isPublic) {
        try {
            Image image = new Image(new ByteArrayInputStream(imageData));
            ImageView imageView = new ImageView(image);
            imageView.setFitWidth(200);
            imageView.setPreserveRatio(true);

            imageView.setOnMouseClicked(event -> saveanh(imageName, imageData));

            VBox imageContainer = new VBox(imageView);
            imageContainer.setPadding(new Insets(10));
            imageContainer.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                    "; -fx-background-radius: 15;");

            HBox messageBox = new HBox(imageContainer);
            messageBox.setPadding(new Insets(5));
            messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

            if (isPublic) {
                chat_tong.getChildren().add(messageBox);
            } else {
                vbox_chat.getChildren().add(messageBox);
            }
        } catch (Exception e) {
            displayMessage_user_other("Lỗi hiển thị ảnh!", false, isPublic);
            e.printStackTrace();
        }
    }

    private void saveanh(String fileName, byte[] fileData) {
        try {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setInitialFileName(fileName);
            fileChooser.setTitle("Lưu ảnh");
            fileChooser.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg")
            );
            File file = fileChooser.showSaveDialog(null);
            if (file != null) {
                FileOutputStream fos = new FileOutputStream(file);
                fos.write(fileData);
                fos.close();
                JOptionPane.showMessageDialog(null, "Đã lưu ảnh thành công!");
            }
        } catch (IOException e) {
            JOptionPane.showMessageDialog(null, "Lỗi lưu ảnh thất bại!");
            e.printStackTrace();
        }
    }

    @FXML
    public void onFileClick() {
        if (!privatePublic && selectedClientId == null) {
            displayMessage_user_other("Vui lòng chọn người nhận!", false, false);
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Chọn file để gửi");
        File file = fileChooser.showOpenDialog(null);

        if (file != null) {
            try {
                if (file.length() > 10 * 1024 * 1024) { // Giới hạn 10MB
                    displayMessage_user_other("File quá lớn! Vui lòng chọn file nhỏ hơn 10MB.", false, privatePublic);
                    return;
                }
                FileInputStream fis = new FileInputStream(file);
                byte[] fileData = fis.readAllBytes();
                fis.close();

                if (privatePublic) {
                    out.writeUTF("TONG_FILE");
                    out.writeUTF(file.getName());
                } else {
                    out.writeUTF("FILE");
                    out.writeUTF(selectedClientId);
                    out.writeUTF(file.getName());
                }
                out.writeLong(fileData.length);
                out.write(fileData);
                out.flush();

                Platform.runLater(() -> displayFileMessage(file.getName(), fileData, true, privatePublic));
            } catch (IOException e) {
                Platform.runLater(() -> displayMessage_user_other("Lỗi gửi file!", false, privatePublic));
                e.printStackTrace();
            }
        }
    }

    private void displayFileMessage(String fileName, byte[] fileData, boolean isSender, boolean isPublic) {
        Label fileLabel = new Label("File: " + fileName);
        fileLabel.setTextFill(isSender ? Color.WHITE : Color.BLACK);
        fileLabel.setPadding(new Insets(10));
        fileLabel.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                "; -fx-background-radius: 15; -fx-cursor: hand;");
        fileLabel.setMaxWidth(300);

        HBox messageBox = new HBox(fileLabel);
        messageBox.setPadding(new Insets(5));
        messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

        fileDataMap.put(messageBox, fileData);

        fileLabel.setOnMouseClicked(event -> saveFile(fileName, fileData));

        if (isPublic) {
            chat_tong.getChildren().add(messageBox);
        } else {
            vbox_chat.getChildren().add(messageBox);
        }
    }

    private void saveFile(String fileName, byte[] fileData) {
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

    @FXML
    private void onClickIcon() {
        ContextMenu emojiMenu = new ContextMenu();
        String[] emojis = {"😊", "😂", "👍", "😢", "🔥", "🎉", "😏", "😈", "💀", "👿", "😒", "🖕", "🤡", "👻", "💩", "👺", "👹",
                "🙃", "🍑"};

        for (String emoji : emojis) {
            MenuItem item = new MenuItem(emoji);
            item.setOnAction(event -> {
                if (privatePublic) {
                    try {
                        out.writeUTF("TONG_EMOJI");
                        out.writeUTF(emoji);
                        out.flush();
                        displayMessage_user_other(username + ": " + emoji, true, true);
                    } catch (IOException e) {
                        displayMessage_user_other("Lỗi gửi emoji!", false, true);
                    }
                } else {
                    txtcontent.appendText(emoji);
                }
            });
            emojiMenu.getItems().add(item);
        }

        emojiMenu.show(emojiIconn, Side.BOTTOM, 0, 0);
    }

    @FXML
    public void onVoice() {
        if (!privatePublic && selectedClientId == null) {
            displayMessage_user_other("Vui lòng chọn người nhận!", false, false);
            return;
        }

        if (!isRecording) {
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

                Platform.runLater(() -> displayMessage_user_other("Đang ghi âm...", false, privatePublic));
            } catch (LineUnavailableException e) {
                Platform.runLater(() -> displayMessage_user_other("Không thể truy cập microphone!", false, privatePublic));
                e.printStackTrace();
            }
        } else {
            isRecording = false;
            microphone.stop();
            microphone.close();

            byte[] audioData = audioOutputStream.toByteArray();
            try {
                audioOutputStream.close();
            } catch (IOException e) {
                e.printStackTrace();
            }

            if (audioData.length > 0) {
                try {
                    if (audioData.length > 10 * 1024 * 1024) { // Giới hạn 10MB
                        Platform.runLater(() -> displayMessage_user_other("Ghi âm quá lớn! Vui lòng ghi âm ngắn hơn.", false, privatePublic));
                        return;
                    }
                    String fileName = "voice_" + LocalDateTime.now().toString().replace(":", "-") + ".wav";
                    if (privatePublic) {
                        out.writeUTF("TONG_VOICE");
                        out.writeUTF(fileName);
                    } else {
                        out.writeUTF("VOICE");
                        out.writeUTF(selectedClientId);
                        out.writeUTF(fileName);
                    }
                    out.writeLong(audioData.length);
                    out.write(audioData);
                    out.flush();

                    saveAudioForDebug(audioData, fileName);

                    Platform.runLater(() -> displayVoice(fileName, audioData, true, privatePublic));
                } catch (IOException e) {
                    Platform.runLater(() -> displayMessage_user_other("Lỗi gửi ghi âm!", false, privatePublic));
                    e.printStackTrace();
                }
            } else {
                Platform.runLater(() -> displayMessage_user_other("Ghi âm không thành công!", false, privatePublic));
            }
        }
    }

    private void saveAudioForDebug(byte[] audioData, String fileName) {
        try {
            AudioFormat format = new AudioFormat(44100, 16, 1, true, false);
            ByteArrayOutputStream wavOutput = new ByteArrayOutputStream();
            writeWavHeader(wavOutput, audioData.length, format);
            wavOutput.write(audioData);
            File outputFile = new File("debug_" + fileName);
            try (FileOutputStream fos = new FileOutputStream(outputFile)) {
                fos.write(wavOutput.toByteArray());
            }
            System.out.println("Đã lưu tệp kiểm tra tại: " + outputFile.getAbsolutePath());
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void displayVoice(String voiceName, byte[] voiceData, boolean isSender, boolean isPublic) {
        try {
            Button playButton = new Button("Phát ghi âm");
            playButton.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white; -fx-background-radius: 10;");

            playButton.setOnAction(event -> {
                new Thread(() -> {
                    try {
                        AudioFormat format = new AudioFormat(44100, 16, 1, true, false);
                        ByteArrayOutputStream wavOutput = new ByteArrayOutputStream();
                        writeWavHeader(wavOutput, voiceData.length, format);
                        wavOutput.write(voiceData);
                        byte[] wavData = wavOutput.toByteArray();

                        saveAudioForDebug(voiceData, voiceName);

                        AudioInputStream audioStream = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wavData));
                        DataLine.Info info = new DataLine.Info(Clip.class, audioStream.getFormat());
                        Clip clip = (Clip) AudioSystem.getLine(info);
                        clip.open(audioStream);
                        clip.start();
                        clip.addLineListener(lineEvent -> {
                            if (lineEvent.getType() == LineEvent.Type.STOP) {
                                clip.close();
                            }
                        });
                        audioStream.close();
                    } catch (Exception e) {
                        Platform.runLater(() -> displayMessage_user_other("Lỗi phát ghi âm: " + e.getMessage(), false, isPublic));
                        e.printStackTrace();
                    }
                }).start();
            });

            VBox voiceContainer = new VBox(playButton);
            voiceContainer.setPadding(new Insets(10));
            voiceContainer.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                    "; -fx-background-radius: 15;");

            HBox messageBox = new HBox(voiceContainer);
            messageBox.setPadding(new Insets(5));
            messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

            if (isPublic) {
                chat_tong.getChildren().add(messageBox);
            } else {
                vbox_chat.getChildren().add(messageBox);
            }
        } catch (Exception e) {
            displayMessage_user_other("Lỗi hiển thị ghi âm: " + e.getMessage(), false, isPublic);
            e.printStackTrace();
        }
    }

    private void writeWavHeader(ByteArrayOutputStream out, int dataLength, AudioFormat format) throws IOException {
        int sampleRate = (int) format.getSampleRate();
        int channels = format.getChannels();
        int bitsPerSample = format.getSampleSizeInBits();
        int byteRate = sampleRate * channels * bitsPerSample / 8;
        int blockAlign = channels * bitsPerSample / 8;

        out.write(new byte[]{'R', 'I', 'F', 'F'});
        out.write(intToByteArray(36 + dataLength), 0, 4);
        out.write(new byte[]{'W', 'A', 'V', 'E'});
        out.write(new byte[]{'f', 'm', 't', ' '});
        out.write(intToByteArray(16), 0, 4);
        out.write(shortToByteArray((short) 1), 0, 2);
        out.write(shortToByteArray((short) channels), 0, 2);
        out.write(intToByteArray(sampleRate), 0, 4);
        out.write(intToByteArray(byteRate), 0, 4);
        out.write(shortToByteArray((short) blockAlign), 0, 2);
        out.write(shortToByteArray((short) bitsPerSample), 0, 2);
        out.write(new byte[]{'d', 'a', 't', 'a'});
        out.write(intToByteArray(dataLength), 0, 4);
    }

    private byte[] intToByteArray(int value) {
        return new byte[]{
                (byte) (value & 0xFF),
                (byte) ((value >> 8) & 0xFF),
                (byte) ((value >> 16) & 0xFF),
                (byte) ((value >> 24) & 0xFF)
        };
    }

    private byte[] shortToByteArray(short value) {
        return new byte[]{
                (byte) (value & 0xFF),
                (byte) ((value >> 8) & 0xFF)
        };
    }
}