package com.example.social_network_application.Login.Controller;

import com.example.social_network_application.Client.Controller.Chat_App_Controller;
import com.example.social_network_application.Client.Model.UserSession;
import com.example.social_network_application.Rmi.Client.RmiAuthClient;
import com.example.social_network_application.Rmi.Client.RmiAuthClient.AuthResult;
import com.example.social_network_application.Rmi.Client.RmiAuthClient.UserInfo;
import com.example.social_network_application.Login.Service.PasswordValidator;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class Controller {
    @FXML
    private TextField text_Username_Login;
    @FXML
    private PasswordField text_Password_Login;
    @FXML
    private TextField text_Username_Register;
    @FXML
    private TextField text_Email_Register;
    @FXML
    private TextField otp;
    @FXML
    private TextField pass;
    @FXML
    private TextField pass2;
    @FXML
    private PasswordField text_Password_Register;
    @FXML
    private PasswordField text_Confirm_Password_Register;

    @FXML
    private Button button_Login;
    @FXML
    private Button button_Register;
    @FXML
    private Button button_Ok;
    @FXML
    private Button cf1;
    @FXML
    private Button cf2;

    @FXML
    private Pane pane_Login;
    @FXML
    private Pane pane_Register;
    @FXML
    private Pane pane_Avatar;
    @FXML
    private Pane pane_Otp;

    @FXML
    private ImageView image;

    private File selectedAvatarFile;
    private String emaill;
    private final RmiAuthClient authClient = new RmiAuthClient();

    private void showAlert(Alert.AlertType type, String message) {
        Alert alert = new Alert(type, message);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private boolean isValidPassword(String password) {
        String error = PasswordValidator.validate(password);
        if (error != null) {
            showAlert(Alert.AlertType.WARNING, error);
            return false;
        }
        return true;
    }

    private void runAsyncAuth(Button actionButton, Supplier<AuthResult> task, Consumer<AuthResult> uiHandler) {
        if (actionButton != null) {
            actionButton.setDisable(true);
        }
        Thread t = new Thread(() -> {
            AuthResult result = task.get();
            Platform.runLater(() -> {
                if (actionButton != null) {
                    actionButton.setDisable(false);
                }
                uiHandler.accept(result);
            });
        });
        t.setDaemon(true);
        t.start();
    }

    private static void populateSession(UserInfo user) {
        if (user == null) return;
        UserSession session = UserSession.getInstance();
        session.setUserId(user.id());
        session.setName(user.username());
        session.setEmail(user.email());
        session.setUrlAvatar(user.avatarUrl());
    }

    @FXML
    private void button_Login() {
        String userName = text_Username_Login.getText().trim();
        String password = text_Password_Login.getText();

        if (userName.isEmpty() || password.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Dữ liệu nhập vào không được để trống.");
            return;
        }

        runAsyncAuth(button_Login, () -> authClient.login(userName, password), res -> {
            if (res.connectionError()) {
                showAlert(Alert.AlertType.ERROR, res.message());
                return;
            }
            if (res.ok()) {
                populateSession(res.user());
                UserSession.getInstance().setSessionToken(res.sessionToken());
                openDasboarhClient();
                return;
            }
            if (Protocol.AUTH_RATE_LIMITED.equals(res.code())) {
                showAlert(Alert.AlertType.WARNING, res.message());
                return;
            }

            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Đăng nhập thất bại");
            confirm.setHeaderText(null);
            confirm.setContentText("Tên đăng nhập hoặc mật khẩu không đúng.");
            ButtonType retryBtn = new ButtonType("Thử lại");
            ButtonType forgotBtn = new ButtonType("Quên mật khẩu");
            confirm.getButtonTypes().setAll(retryBtn, forgotBtn);

            Optional<ButtonType> choice = confirm.showAndWait();
            if (choice.isPresent() && choice.get() == forgotBtn) {
                runAsyncAuth(button_Login, () -> authClient.sendOtp(userName), otpRes -> {
                    if (otpRes.connectionError()) {
                        showAlert(Alert.AlertType.ERROR, otpRes.message());
                        return;
                    }
                    if (!otpRes.ok()) {
                        showAlert(Alert.AlertType.ERROR, otpRes.message());
                        return;
                    }
                    emaill = otpRes.email();
                    showAlert(Alert.AlertType.INFORMATION, "Mã đã gửi.\nVui lòng kiểm tra hộp thư: " + emaill);
                    resetOtpPaneState();
                    pane_Login.setVisible(false);
                    pane_Otp.setVisible(true);
                });
            }
        });
    }

    private void resetOtpPaneState() {
        otp.clear();
        pass.clear();
        pass2.clear();
        otp.setVisible(true);
        cf1.setVisible(true);
        pass.setVisible(false);
        pass2.setVisible(false);
        cf2.setVisible(false);
    }

    @FXML
    private void cf1() {
        String enteredOtp = otp.getText().trim();
        runAsyncAuth(cf1, () -> authClient.verifyOtp(emaill, enteredOtp), res -> {
            if (res.connectionError()) {
                showAlert(Alert.AlertType.ERROR, res.message());
                return;
            }
            if (res.ok()) {
                otp.setVisible(false);
                cf1.setVisible(false);

                pass.setVisible(true);
                pass2.setVisible(true);
                cf2.setVisible(true);
            } else {
                showAlert(Alert.AlertType.ERROR, res.message());
            }
        });
    }

    @FXML
    private void cf2() {
        String passw = pass.getText();
        String passww = pass2.getText();

        if (passw.isEmpty() || passww.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Mật khẩu mới không được để trống.");
            return;
        }
        if (!isValidPassword(passw)) {
            return;
        }
        if (!passw.equals(passww)) {
            showAlert(Alert.AlertType.WARNING, "Mật khẩu phải trùng nhau.");
            return;
        }

        runAsyncAuth(cf2, () -> authClient.resetPassword(emaill, passw), res -> {
            if (res.connectionError()) {
                showAlert(Alert.AlertType.ERROR, res.message());
                return;
            }
            if (res.ok()) {
                showAlert(Alert.AlertType.INFORMATION, "Cập nhật mật khẩu thành công.");
                resetOtpPaneState();
                pane_Otp.setVisible(false);
                pane_Login.setVisible(true);
            } else {
                showAlert(Alert.AlertType.ERROR, res.message());
            }
        });
    }

    @FXML
    private void button_Register() {
        String userName = text_Username_Register.getText().trim();
        String email = text_Email_Register.getText().trim();
        String password = text_Password_Register.getText();
        String confirmPassword = text_Confirm_Password_Register.getText();

        if (userName.isEmpty() || email.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Dữ liệu nhập vào không được để trống.");
            return;
        }
        if (!isValidPassword(password)) {
            return;
        }
        if (!password.equals(confirmPassword)) {
            showAlert(Alert.AlertType.WARNING, "Mật khẩu không trùng khớp.\nVui lòng nhập lại.");
            return;
        }

        runAsyncAuth(button_Register, () -> authClient.checkUserExists(userName, email), res -> {
            if (res.connectionError()) {
                showAlert(Alert.AlertType.ERROR, res.message());
                return;
            }
            if (!res.ok()) {
                showAlert(Alert.AlertType.ERROR, res.message());
                return;
            }
            if (res.exists()) {
                showAlert(Alert.AlertType.WARNING, "Tên đăng nhập hoặc email đã được sử dụng!");
                return;
            }
            pane_Register.setVisible(false);
            pane_Avatar.setVisible(true);
        });
    }

    @FXML
    private void button_Add_Picture() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg")
        );
        File file = fileChooser.showOpenDialog(null);

        if (file != null) {
            if (file.length() > Constants.MAX_MEDIA_IMAGE_SIZE) {
                showAlert(Alert.AlertType.WARNING, "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.");
                return;
            }

            try {
                Image imagee = new Image(file.toURI().toString());
                if (imagee.isError()) {
                    showAlert(Alert.AlertType.ERROR, "Đã xảy ra lỗi khi tải ảnh.");
                    return;
                }
                selectedAvatarFile = file;
                image.setImage(imagee);

                double radius = image.getFitWidth() / 2;
                Circle clip = new Circle(radius, radius, radius);
                image.setClip(clip);
            } catch (Exception e) {
                e.printStackTrace();
                showAlert(Alert.AlertType.ERROR, "Đã xảy ra lỗi khi tải ảnh.");
            }
        }
    }

    @FXML
    private void button_Ok() {
        String userName = text_Username_Register.getText().trim();
        String email = text_Email_Register.getText().trim();
        String password = text_Password_Register.getText();
        File avatarFileToUpload = selectedAvatarFile;

        runAsyncAuth(button_Ok, () -> {
            if (avatarFileToUpload != null && avatarFileToUpload.isFile()) {
                if (avatarFileToUpload.length() > Constants.MAX_MEDIA_IMAGE_SIZE) {
                    return new AuthResult(false, false, Protocol.MEDIA_TOO_LARGE,
                            "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.", null, "", email, false);
                }
                try {
                    byte[] avatarBytes = Files.readAllBytes(avatarFileToUpload.toPath());
                    return authClient.registerWithAvatar(userName, password, email, avatarFileToUpload.getName(), avatarBytes);
                } catch (IOException e) {
                    return new AuthResult(false, false, Protocol.MEDIA_ERROR, "Không thể đọc tệp ảnh đại diện.", null, "", email, false);
                }
            }
            return authClient.register(userName, password, email, "");
        }, res -> {
            if (res.connectionError()) {
                showAlert(Alert.AlertType.ERROR, res.message());
                return;
            }
            if (!res.ok()) {
                String msg = res.message() != null && !res.message().isEmpty()
                        ? res.message()
                        : "Đăng ký thất bại! Tên đăng nhập hoặc email có thể đã tồn tại.";
                showAlert(Alert.AlertType.ERROR, msg);
                return;
            }
            UserSession session = UserSession.getInstance();
            session.setName(userName);
            session.setEmail(email);
            populateSession(res.user());
            session.setSessionToken(res.sessionToken());
            openDasboarhClient();
        });
    }

    private void openDasboarhClient() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/social_network_application/hello-view.fxml"));
            Parent root = loader.load();
            Chat_App_Controller chatController = loader.getController();
            Scene scene = new Scene(root, 1200, 776);
            scene.getStylesheets().add(getClass().getResource("/com/example/social_network_application/style.css").toExternalForm());
            Stage stage = (Stage) button_Login.getScene().getWindow();
            stage.setScene(scene);
            stage.setOnCloseRequest(event -> chatController.stop());
            stage.centerOnScreen();
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi khi mở giao diện chính: " + e.getMessage());
        }
    }

    @FXML
    private void register() {
        pane_Avatar.setVisible(false);
        pane_Otp.setVisible(false);
        pane_Login.setVisible(false);
        pane_Register.setVisible(true);
    }

    @FXML
    private void login() {
        pane_Avatar.setVisible(false);
        pane_Register.setVisible(false);
        pane_Otp.setVisible(false);
        pane_Login.setVisible(true);
    }

    @FXML
    private void register1() {
        register();
    }

    @FXML
    private void login1() {
        login();
    }
}
