package com.example.social_network_application.Login.Controller;

import com.example.social_network_application.Client.Controller.Chat_App_Controller;
import com.example.social_network_application.Client.Model.UserSession;
import com.example.social_network_application.Login.Ma_Hoa.SHA256Example;
import com.example.social_network_application.Login.Mail.MailSender;
import com.example.social_network_application.Login.Sql.Database;
import jakarta.mail.MessagingException;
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
import java.security.NoSuchAlgorithmException;
import java.util.Optional;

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

    private String urlAvatar;
    private String OTP;
    private String emaill;

    private void showAlert(Alert.AlertType type, String message) {
        Alert alert = new Alert(type, message);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private boolean isValidPassword(String password) {
        if (password.length() < 6) {
            showAlert(Alert.AlertType.WARNING, "Mật khẩu phải có ít nhất 6 ký tự.");
            return false;
        }
        if (!password.matches(".*[A-Z].*")) {
            showAlert(Alert.AlertType.WARNING, "Mật khẩu phải có ít nhất 1 ký tự hoa.");
            return false;
        }
        if (!password.matches(".*[!@#$%^&*()].*")) {
            showAlert(Alert.AlertType.WARNING, "Mật khẩu phải có ít nhất 1 ký tự đặc biệt.");
            return false;
        }
        if (!password.matches(".*[0-9].*")) {
            showAlert(Alert.AlertType.WARNING, "Mật khẩu phải có ít nhất 1 chữ số.");
            return false;
        }
        return true;
    }

    @FXML
    private void button_Login() throws NoSuchAlgorithmException {
        String userName = text_Username_Login.getText().trim();
        String password = text_Password_Login.getText();

        if (userName.isEmpty() || password.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Dữ liệu nhập vào không được để trống.");
            return;
        }

        String hashedPass = SHA256Example.toSHA256(password);
        if (Database.checkLogin(userName, hashedPass)) {
            Database.getIdAndAvatarUrl(userName);
            openDasboarhClient();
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
            String email = Database.getEmailByUsername(userName);
            if (email == null || email.trim().isEmpty()) {
                showAlert(Alert.AlertType.ERROR, "Không tìm thấy tài khoản!");
                return;
            }
            emaill = email;
            try {
                MailSender mailSender = new MailSender();
                OTP = mailSender.sendPasswordResetEmail(email);
                showAlert(Alert.AlertType.INFORMATION, "Mã đã gửi.\nVui lòng kiểm tra hộp thư: " + email);
                resetOtpPaneState();
                pane_Login.setVisible(false);
                pane_Otp.setVisible(true);
            } catch (MessagingException e) {
                e.printStackTrace();
                showAlert(Alert.AlertType.ERROR, "Không thể gửi email đặt lại mật khẩu: " + e.getMessage());
            }
        }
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
        if (OTP != null && enteredOtp.equals(OTP)) {
            otp.setVisible(false);
            cf1.setVisible(false);

            pass.setVisible(true);
            pass2.setVisible(true);
            cf2.setVisible(true);
        } else {
            showAlert(Alert.AlertType.ERROR, "Mã OTP không đúng.");
        }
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
        try {
            String hashedPass = SHA256Example.toSHA256(passw);
            if (Database.updatePasswordByEmail(emaill, hashedPass)) {
                showAlert(Alert.AlertType.INFORMATION, "Cập nhật mật khẩu thành công.");
                resetOtpPaneState();
                pane_Otp.setVisible(false);
                pane_Login.setVisible(true);
            } else {
                showAlert(Alert.AlertType.ERROR, "Không thể cập nhật mật khẩu.");
            }
        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi mã hóa mật khẩu: " + e.getMessage());
        }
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
        if (Database.existsByUsernameOrEmail(userName, email)) {
            showAlert(Alert.AlertType.WARNING, "Tên đăng nhập hoặc email đã được sử dụng!");
            return;
        }
        pane_Register.setVisible(false);
        pane_Avatar.setVisible(true);
    }

    @FXML
    private void button_Add_Picture() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg")
        );
        File file = fileChooser.showOpenDialog(null);

        if (file != null) {
            if (file.length() > 10 * 1024 * 1024) {
                showAlert(Alert.AlertType.WARNING, "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 10MB.");
                return;
            }

            try {
                String fixedImagePath = file.getAbsolutePath().replace("\\", "/");
                urlAvatar = fixedImagePath;

                Image imagee = new Image(file.toURI().toString());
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
    private void button_Ok() throws NoSuchAlgorithmException {
        UserSession session = UserSession.getInstance();
        String userName = text_Username_Register.getText().trim();
        String email = text_Email_Register.getText().trim();
        String password = text_Password_Register.getText();

        String hashedPass = SHA256Example.toSHA256(password);
        boolean ok = Database.add_Into(userName, hashedPass, email, urlAvatar != null ? urlAvatar : "");
        if (!ok) {
            showAlert(Alert.AlertType.ERROR, "Đăng ký thất bại! Tên đăng nhập hoặc email có thể đã tồn tại.");
            return;
        }

        session.setName(userName);
        session.setEmail(email);
        Database.getIdAndAvatarUrl(userName);
        openDasboarhClient();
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
