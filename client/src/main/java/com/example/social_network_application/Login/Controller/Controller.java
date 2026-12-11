package com.example.social_network_application.Login.Controller;

import com.example.social_network_application.Client.Controller.Chat_App_Controller;
import com.example.social_network_application.Client.Model.UserSession;
import com.example.social_network_application.Client.UI.DialogHelper;
import com.example.social_network_application.Login.Service.PasswordValidator;
import com.example.social_network_application.Rmi.Client.RmiAuthClient;
import com.example.social_network_application.Rmi.Client.RmiAuthClient.AuthResult;
import com.example.social_network_application.Rmi.Client.RmiAuthClient.UserInfo;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcons;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;

public class Controller {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    @FXML private TextField text_Username_Login;
    @FXML private PasswordField text_Password_Login;
    @FXML private TextField text_Password_Login_Visible;
    @FXML private FontAwesomeIcon loginEyeIcon;

    @FXML private TextField text_Username_Register;
    @FXML private TextField text_Email_Register;
    @FXML private PasswordField text_Password_Register;
    @FXML private TextField text_Password_Register_Visible;
    @FXML private FontAwesomeIcon registerEyeIcon;
    @FXML private PasswordField text_Confirm_Password_Register;
    @FXML private TextField text_Confirm_Password_Register_Visible;
    @FXML private FontAwesomeIcon confirmEyeIcon;

    @FXML private TextField forgotEmailField;
    @FXML private TextField otp;
    @FXML private PasswordField pass;
    @FXML private TextField passVisible;
    @FXML private FontAwesomeIcon newPassEyeIcon;
    @FXML private PasswordField pass2;
    @FXML private TextField pass2Visible;
    @FXML private FontAwesomeIcon confirmNewPassEyeIcon;

    @FXML private Button button_Login;
    @FXML private Button button_Register;
    @FXML private Button button_Ok;
    @FXML private Button button_Add_Picture;
    @FXML private Button button_Remove_Picture;
    @FXML private Button backToRegisterBtn;
    @FXML private Button sendOtpBtn;
    @FXML private Button resendOtpBtn;
    @FXML private Button cf1;
    @FXML private Button cf2;
    @FXML private Button register;
    @FXML private Button login;
    @FXML private Button forgotPasswordBtn;

    @FXML private VBox pane_Login;
    @FXML private VBox pane_Register;
    @FXML private VBox pane_Avatar;
    @FXML private VBox pane_Otp;
    @FXML private VBox otpStep1Box;
    @FXML private VBox otpStep2Box;
    @FXML private VBox otpStep3Box;

    @FXML private HBox loginStatusBox;
    @FXML private Label loginStatusLabel;
    @FXML private HBox registerStatusBox;
    @FXML private Label registerStatusLabel;
    @FXML private HBox avatarStatusBox;
    @FXML private Label avatarStatusLabel;
    @FXML private HBox otpStatusBox;
    @FXML private Label otpStatusLabel;
    @FXML private Label otpSubtitleLabel;

    @FXML private ImageView image;
    @FXML private FontAwesomeIcon avatarPlaceholderIcon;
    @FXML private Label avatarFileLabel;

    private File selectedAvatarFile;
    private String resetEmail;
    private final RmiAuthClient authClient = new RmiAuthClient();
    private final AtomicBoolean authBusy = new AtomicBoolean(false);
    private final ExecutorService authExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "wavetalk-auth-worker");
        t.setDaemon(true);
        return t;
    });

    @FXML
    private void initialize() {
        text_Password_Login.textProperty().bindBidirectional(text_Password_Login_Visible.textProperty());
        text_Password_Register.textProperty().bindBidirectional(text_Password_Register_Visible.textProperty());
        text_Confirm_Password_Register.textProperty().bindBidirectional(text_Confirm_Password_Register_Visible.textProperty());
        pass.textProperty().bindBidirectional(passVisible.textProperty());
        pass2.textProperty().bindBidirectional(pass2Visible.textProperty());

        attachPasswordGroupFocus(text_Password_Login, text_Password_Login_Visible);
        attachPasswordGroupFocus(text_Password_Register, text_Password_Register_Visible);
        attachPasswordGroupFocus(text_Confirm_Password_Register, text_Confirm_Password_Register_Visible);
        attachPasswordGroupFocus(pass, passVisible);
        attachPasswordGroupFocus(pass2, pass2Visible);

        clearBannerOnEdit(loginStatusBox, text_Username_Login, text_Password_Login, text_Password_Login_Visible);
        clearBannerOnEdit(registerStatusBox, text_Username_Register, text_Email_Register,
                text_Password_Register, text_Password_Register_Visible,
                text_Confirm_Password_Register, text_Confirm_Password_Register_Visible);
        clearBannerOnEdit(otpStatusBox, forgotEmailField, otp, pass, passVisible, pass2, pass2Visible);

        showAuthPane(pane_Login);
        Platform.runLater(() -> text_Username_Login.requestFocus());
    }

    public void shutdown() {
        authExecutor.shutdownNow();
    }

    private void attachPasswordGroupFocus(PasswordField pf, TextField tf) {
        javafx.beans.value.ChangeListener<Boolean> listener = (obs, oldVal, focused) -> {
            Node cur = pf.getParent();
            while (cur != null && !cur.getStyleClass().contains("password-group")) {
                cur = cur.getParent();
            }
            if (cur != null) {
                boolean anyFocused = pf.isFocused() || tf.isFocused();
                if (anyFocused) {
                    if (!cur.getStyleClass().contains("password-group-focused")) {
                        cur.getStyleClass().add("password-group-focused");
                    }
                } else {
                    cur.getStyleClass().remove("password-group-focused");
                }
            }
        };
        pf.focusedProperty().addListener(listener);
        tf.focusedProperty().addListener(listener);
    }

    private void clearBannerOnEdit(HBox bannerBox, TextField... fields) {
        for (TextField field : fields) {
            if (field == null) continue;
            field.textProperty().addListener((obs, oldVal, newVal) -> {
                if (bannerBox != null && bannerBox.isVisible()) {
                    hideBanner(bannerBox);
                }
            });
        }
    }

    private void showBanner(HBox box, Label label, String message, String bannerStyleClass, String labelStyleClass) {
        if (box == null || label == null) return;
        box.getStyleClass().removeAll("form-banner-error", "form-banner-info", "form-banner-success");
        box.getStyleClass().add(bannerStyleClass);
        label.getStyleClass().removeAll("field-error-text", "text-body");
        label.getStyleClass().add(labelStyleClass);
        label.setText(message != null ? message : "");
        box.setVisible(true);
        box.setManaged(true);
    }

    private void hideBanner(HBox box) {
        if (box == null) return;
        box.setVisible(false);
        box.setManaged(false);
    }

    private void showAuthPane(VBox target) {
        for (VBox pane : new VBox[]{pane_Login, pane_Register, pane_Avatar, pane_Otp}) {
            if (pane != null) {
                boolean active = (pane == target);
                pane.setVisible(active);
                pane.setManaged(active);
            }
        }
        updateDefaultButtons();
    }

    private void updateDefaultButtons() {
        for (Button btn : new Button[]{button_Login, button_Register, button_Ok, sendOtpBtn, cf1, cf2}) {
            if (btn != null) {
                btn.setDefaultButton(false);
            }
        }
        if (pane_Login.isVisible()) {
            button_Login.setDefaultButton(true);
        } else if (pane_Register.isVisible()) {
            button_Register.setDefaultButton(true);
        } else if (pane_Avatar.isVisible()) {
            button_Ok.setDefaultButton(true);
        } else if (pane_Otp.isVisible()) {
            if (otpStep1Box.isVisible()) sendOtpBtn.setDefaultButton(true);
            else if (otpStep2Box.isVisible()) cf1.setDefaultButton(true);
            else if (otpStep3Box.isVisible()) cf2.setDefaultButton(true);
        }
    }

    private void togglePasswordPair(PasswordField pf, TextField tf, FontAwesomeIcon icon) {
        boolean showPlain = !tf.isVisible();
        tf.setVisible(showPlain);
        tf.setManaged(showPlain);
        tf.setFocusTraversable(showPlain);

        pf.setVisible(!showPlain);
        pf.setManaged(!showPlain);
        pf.setFocusTraversable(!showPlain);

        if (icon != null) {
            icon.setGlyphName(showPlain ? FontAwesomeIcons.EYE_SLASH.name() : FontAwesomeIcons.EYE.name());
        }
        TextField active = showPlain ? tf : pf;
        Platform.runLater(() -> {
            active.requestFocus();
            active.positionCaret(active.getText() != null ? active.getText().length() : 0);
        });
    }

    @FXML private void toggleLoginPassword() {
        togglePasswordPair(text_Password_Login, text_Password_Login_Visible, loginEyeIcon);
    }

    @FXML private void toggleRegisterPassword() {
        togglePasswordPair(text_Password_Register, text_Password_Register_Visible, registerEyeIcon);
    }

    @FXML private void toggleConfirmPassword() {
        togglePasswordPair(text_Confirm_Password_Register, text_Confirm_Password_Register_Visible, confirmEyeIcon);
    }

    @FXML private void toggleNewPass() {
        togglePasswordPair(pass, passVisible, newPassEyeIcon);
    }

    @FXML private void toggleConfirmNewPass() {
        togglePasswordPair(pass2, pass2Visible, confirmNewPassEyeIcon);
    }

    private Window getOwnerWindow() {
        return chinhWindowNode() != null && chinhWindowNode().getScene() != null
                ? chinhWindowNode().getScene().getWindow()
                : null;
    }

    private Node chinhWindowNode() {
        return button_Login != null ? button_Login : pane_Login;
    }

    private void runAsyncAuth(Button actionButton, String loadingText, Supplier<AuthResult> task, Consumer<AuthResult> uiHandler) {
        if (!authBusy.compareAndSet(false, true)) {
            return;
        }
        final String originalText = actionButton != null ? actionButton.getText() : "";
        if (actionButton != null) {
            actionButton.setDisable(true);
            ProgressIndicator spinner = new ProgressIndicator();
            spinner.setPrefSize(16, 16);
            spinner.setMaxSize(16, 16);
            actionButton.setGraphic(spinner);
            if (loadingText != null && !loadingText.isBlank()) {
                actionButton.setText(loadingText);
            }
        }
        setNavigationButtonsDisabled(true);

        authExecutor.submit(() -> {
            AuthResult result;
            try {
                result = task.get();
            } catch (Exception ex) {
                result = new AuthResult(false, true, Protocol.AUTH_SERVER_ERROR,
                        "Lỗi hệ thống khi xử lý xác thực: " + ex.getMessage(), null, "", "", false);
            }
            AuthResult finalResult = result;
            Platform.runLater(() -> {
                try {
                    uiHandler.accept(finalResult);
                } finally {
                    if (actionButton != null) {
                        actionButton.setDisable(false);
                        actionButton.setGraphic(null);
                        actionButton.setText(originalText);
                    }
                    setNavigationButtonsDisabled(false);
                    authBusy.set(false);
                }
            });
        });
    }

    private void setNavigationButtonsDisabled(boolean disabled) {
        for (Button b : new Button[]{register, login, forgotPasswordBtn, backToRegisterBtn, button_Add_Picture, button_Remove_Picture, resendOtpBtn}) {
            if (b != null) {
                b.setDisable(disabled);
            }
        }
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
        hideBanner(loginStatusBox);
        String userName = text_Username_Login.getText() != null ? text_Username_Login.getText().trim() : "";
        String password = text_Password_Login.getText() != null ? text_Password_Login.getText() : "";

        if (userName.isEmpty()) {
            showBanner(loginStatusBox, loginStatusLabel, "Vui lòng nhập tên đăng nhập hoặc email.", "form-banner-error", "field-error-text");
            text_Username_Login.requestFocus();
            return;
        }
        if (password.isEmpty()) {
            showBanner(loginStatusBox, loginStatusLabel, "Vui lòng nhập mật khẩu.", "form-banner-error", "field-error-text");
            (text_Password_Login.isVisible() ? text_Password_Login : text_Password_Login_Visible).requestFocus();
            return;
        }

        runAsyncAuth(button_Login, "Đang đăng nhập...", () -> authClient.login(userName, password), res -> {
            if (res.connectionError()) {
                showBanner(loginStatusBox, loginStatusLabel, res.message(), "form-banner-error", "field-error-text");
                return;
            }
            if (res.ok()) {
                populateSession(res.user());
                UserSession.getInstance().setSessionToken(res.sessionToken());
                openDashboardClient();
                return;
            }
            String errMsg = (res.message() != null && !res.message().isBlank())
                    ? res.message()
                    : "Tên đăng nhập hoặc mật khẩu không đúng.";
            showBanner(loginStatusBox, loginStatusLabel, errMsg, "form-banner-error", "field-error-text");
        });
    }

    @FXML
    private void openForgotPassword() {
        hideBanner(otpStatusBox);
        resetOtpPaneState();
        String typedLogin = text_Username_Login.getText() != null ? text_Username_Login.getText().trim() : "";
        if (!typedLogin.isEmpty()) {
            forgotEmailField.setText(typedLogin);
        }
        showAuthPane(pane_Otp);
        Platform.runLater(() -> forgotEmailField.requestFocus());
    }

    private void resetOtpPaneState() {
        resetEmail = "";
        forgotEmailField.clear();
        otp.clear();
        pass.clear();
        pass2.clear();
        setOtpStep(1);
    }

    private void setOtpStep(int step) {
        otpStep1Box.setVisible(step == 1);
        otpStep1Box.setManaged(step == 1);
        otpStep2Box.setVisible(step == 2);
        otpStep2Box.setManaged(step == 2);
        otpStep3Box.setVisible(step == 3);
        otpStep3Box.setManaged(step == 3);

        switch (step) {
            case 1 -> otpSubtitleLabel.setText("Bước 1/3: Nhập tên đăng nhập hoặc email để nhận mã OTP");
            case 2 -> otpSubtitleLabel.setText("Bước 2/3: Nhập mã OTP đã gửi tới " + (resetEmail != null ? resetEmail : "email của bạn"));
            case 3 -> otpSubtitleLabel.setText("Bước 3/3: Tạo mật khẩu mới cho tài khoản");
        }
        updateDefaultButtons();
    }

    @FXML
    private void sendOtpAction() {
        hideBanner(otpStatusBox);
        String accountInput = forgotEmailField.getText() != null ? forgotEmailField.getText().trim() : "";
        if (accountInput.isEmpty()) {
            showBanner(otpStatusBox, otpStatusLabel, "Vui lòng nhập tên đăng nhập hoặc email.", "form-banner-error", "field-error-text");
            forgotEmailField.requestFocus();
            return;
        }
        triggerSendOtp(sendOtpBtn, accountInput);
    }

    @FXML
    private void resendOtpAction() {
        hideBanner(otpStatusBox);
        String target = (resetEmail != null && !resetEmail.isBlank())
                ? resetEmail
                : (forgotEmailField.getText() != null ? forgotEmailField.getText().trim() : "");
        if (target.isEmpty()) {
            setOtpStep(1);
            return;
        }
        triggerSendOtp(resendOtpBtn, target);
    }

    private void triggerSendOtp(Button sourceBtn, String accountInput) {
        runAsyncAuth(sourceBtn, "Đang gửi...", () -> authClient.sendOtp(accountInput), res -> {
            if (!res.ok()) {
                showBanner(otpStatusBox, otpStatusLabel, res.message(), "form-banner-error", "field-error-text");
                return;
            }
            resetEmail = res.email();
            otp.clear();
            setOtpStep(2);
            showBanner(otpStatusBox, otpStatusLabel,
                    "Đã gửi mã OTP tới " + resetEmail + ". Vui lòng kiểm tra hộp thư (hiệu lực 5 phút).",
                    "form-banner-info", "text-body");
            Platform.runLater(() -> otp.requestFocus());
        });
    }

    @FXML
    private void cf1() {
        hideBanner(otpStatusBox);
        String enteredOtp = otp.getText() != null ? otp.getText().trim() : "";
        if (enteredOtp.isEmpty()) {
            showBanner(otpStatusBox, otpStatusLabel, "Vui lòng nhập mã OTP.", "form-banner-error", "field-error-text");
            otp.requestFocus();
            return;
        }
        runAsyncAuth(cf1, "Đang xác minh...", () -> authClient.verifyOtp(resetEmail, enteredOtp), res -> {
            if (!res.ok()) {
                showBanner(otpStatusBox, otpStatusLabel, res.message(), "form-banner-error", "field-error-text");
                if (Protocol.AUTH_OTP_EXPIRED.equals(res.code())) {
                    otp.clear();
                }
                return;
            }
            hideBanner(otpStatusBox);
            pass.clear();
            pass2.clear();
            setOtpStep(3);
            Platform.runLater(() -> (pass.isVisible() ? pass : passVisible).requestFocus());
        });
    }

    @FXML
    private void cf2() {
        hideBanner(otpStatusBox);
        String newPass = pass.getText() != null ? pass.getText() : "";
        String confirmPass = pass2.getText() != null ? pass2.getText() : "";

        if (newPass.isEmpty() || confirmPass.isEmpty()) {
            showBanner(otpStatusBox, otpStatusLabel, "Vui lòng nhập đầy đủ mật khẩu mới và xác nhận.", "form-banner-error", "field-error-text");
            return;
        }
        String validationErr = PasswordValidator.validate(newPass);
        if (validationErr != null) {
            showBanner(otpStatusBox, otpStatusLabel, validationErr, "form-banner-error", "field-error-text");
            return;
        }
        if (!newPass.equals(confirmPass)) {
            showBanner(otpStatusBox, otpStatusLabel, "Mật khẩu xác nhận không trùng khớp.", "form-banner-error", "field-error-text");
            return;
        }

        runAsyncAuth(cf2, "Đang cập nhật...", () -> authClient.resetPassword(resetEmail, newPass), res -> {
            if (!res.ok()) {
                showBanner(otpStatusBox, otpStatusLabel, res.message(), "form-banner-error", "field-error-text");
                return;
            }
            String recoveredEmail = resetEmail;
            resetOtpPaneState();
            showAuthPane(pane_Login);
            text_Username_Login.setText(recoveredEmail);
            text_Password_Login.clear();
            showBanner(loginStatusBox, loginStatusLabel,
                    "Đặt lại mật khẩu thành công. Bạn có thể đăng nhập bằng mật khẩu mới.",
                    "form-banner-success", "text-body");
            Platform.runLater(() -> text_Password_Login.requestFocus());
        });
    }

    @FXML
    private void button_Register() {
        hideBanner(registerStatusBox);
        String userName = text_Username_Register.getText() != null ? text_Username_Register.getText().trim() : "";
        String email = text_Email_Register.getText() != null ? text_Email_Register.getText().trim() : "";
        String password = text_Password_Register.getText() != null ? text_Password_Register.getText() : "";
        String confirmPassword = text_Confirm_Password_Register.getText() != null ? text_Confirm_Password_Register.getText() : "";

        if (userName.isEmpty() || email.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()) {
            showBanner(registerStatusBox, registerStatusLabel, "Vui lòng điền đầy đủ thông tin đăng ký.", "form-banner-error", "field-error-text");
            return;
        }
        if (userName.length() < 3 || userName.length() > 50) {
            showBanner(registerStatusBox, registerStatusLabel, "Tên đăng nhập phải từ 3 đến 50 ký tự.", "form-banner-error", "field-error-text");
            text_Username_Register.requestFocus();
            return;
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            showBanner(registerStatusBox, registerStatusLabel, "Định dạng email không hợp lệ.", "form-banner-error", "field-error-text");
            text_Email_Register.requestFocus();
            return;
        }
        String passwordError = PasswordValidator.validate(password);
        if (passwordError != null) {
            showBanner(registerStatusBox, registerStatusLabel, passwordError, "form-banner-error", "field-error-text");
            (text_Password_Register.isVisible() ? text_Password_Register : text_Password_Register_Visible).requestFocus();
            return;
        }
        if (!password.equals(confirmPassword)) {
            showBanner(registerStatusBox, registerStatusLabel, "Mật khẩu xác nhận không trùng khớp.", "form-banner-error", "field-error-text");
            (text_Confirm_Password_Register.isVisible() ? text_Confirm_Password_Register : text_Confirm_Password_Register_Visible).requestFocus();
            return;
        }

        runAsyncAuth(button_Register, "Đang kiểm tra...", () -> authClient.checkUserExists(userName, email), res -> {
            if (!res.ok()) {
                showBanner(registerStatusBox, registerStatusLabel, res.message(), "form-banner-error", "field-error-text");
                return;
            }
            if (res.exists()) {
                showBanner(registerStatusBox, registerStatusLabel, "Tên đăng nhập hoặc email đã được sử dụng!", "form-banner-error", "field-error-text");
                return;
            }
            hideBanner(avatarStatusBox);
            showAuthPane(pane_Avatar);
        });
    }

    @FXML
    private void button_Add_Picture() {
        hideBanner(avatarStatusBox);
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Chọn ảnh đại diện");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Tệp ảnh (*.png, *.jpg, *.jpeg)", "*.png", "*.jpg", "*.jpeg")
        );
        File file = fileChooser.showOpenDialog(getOwnerWindow());
        if (file == null) {
            return;
        }
        if (file.length() > Constants.MAX_MEDIA_IMAGE_SIZE) {
            showBanner(avatarStatusBox, avatarStatusLabel, "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.", "form-banner-error", "field-error-text");
            return;
        }

        try {
            Image loaded = new Image(file.toURI().toString());
            if (loaded.isError() || loaded.getWidth() <= 0 || loaded.getHeight() <= 0) {
                showBanner(avatarStatusBox, avatarStatusLabel, "Không thể đọc tệp ảnh đã chọn.", "form-banner-error", "field-error-text");
                return;
            }
            selectedAvatarFile = file;
            double side = Math.min(loaded.getWidth(), loaded.getHeight());
            double vx = (loaded.getWidth() - side) / 2.0;
            double vy = (loaded.getHeight() - side) / 2.0;
            image.setViewport(new Rectangle2D(vx, vy, side, side));
            image.setImage(loaded);
            image.setClip(new Circle(68, 68, 68));
            if (avatarPlaceholderIcon != null) {
                avatarPlaceholderIcon.setVisible(false);
            }
            avatarFileLabel.setText(file.getName());
            button_Remove_Picture.setVisible(true);
            button_Remove_Picture.setManaged(true);
        } catch (Exception e) {
            showBanner(avatarStatusBox, avatarStatusLabel, "Đã xảy ra lỗi khi tải ảnh.", "form-banner-error", "field-error-text");
        }
    }

    @FXML
    private void removeSelectedAvatar() {
        selectedAvatarFile = null;
        image.setImage(null);
        image.setViewport(null);
        image.setClip(null);
        if (avatarPlaceholderIcon != null) {
            avatarPlaceholderIcon.setVisible(true);
        }
        avatarFileLabel.setText("Chưa chọn ảnh đại diện");
        button_Remove_Picture.setVisible(false);
        button_Remove_Picture.setManaged(false);
        hideBanner(avatarStatusBox);
    }

    @FXML
    private void button_Ok() {
        hideBanner(avatarStatusBox);
        String userName = text_Username_Register.getText() != null ? text_Username_Register.getText().trim() : "";
        String email = text_Email_Register.getText() != null ? text_Email_Register.getText().trim() : "";
        String password = text_Password_Register.getText() != null ? text_Password_Register.getText() : "";
        File avatarFileToUpload = selectedAvatarFile;

        runAsyncAuth(button_Ok, "Đang tạo tài khoản...", () -> {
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
            if (!res.ok()) {
                String msg = (res.message() != null && !res.message().isBlank())
                        ? res.message()
                        : "Đăng ký thất bại! Vui lòng thử lại.";
                showBanner(avatarStatusBox, avatarStatusLabel, msg, "form-banner-error", "field-error-text");
                return;
            }
            UserSession session = UserSession.getInstance();
            session.setName(userName);
            session.setEmail(email);
            populateSession(res.user());
            session.setSessionToken(res.sessionToken());
            openDashboardClient();
        });
    }

    private void openDashboardClient() {
        try {
            shutdown();
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/social_network_application/hello-view.fxml"));
            Parent root = loader.load();
            Chat_App_Controller chatController = loader.getController();
            Scene scene = new Scene(root, 1240, 780);
            scene.getStylesheets().addAll(
                    getClass().getResource("/com/example/social_network_application/theme.css").toExternalForm(),
                    getClass().getResource("/com/example/social_network_application/style.css").toExternalForm()
            );
            Stage stage = (Stage) button_Login.getScene().getWindow();
            stage.setTitle("WaveTalk");
            stage.setResizable(true);
            stage.setMinWidth(860);
            stage.setMinHeight(600);
            stage.setScene(scene);
            stage.setOnCloseRequest(event -> chatController.stop());
            stage.centerOnScreen();
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
            DialogHelper.showAlert(Alert.AlertType.ERROR, getOwnerWindow(), "Lỗi mở ứng dụng",
                    "Không thể mở giao diện chính: " + e.getMessage());
        }
    }

    @FXML
    private void register() {
        hideBanner(registerStatusBox);
        showAuthPane(pane_Register);
        Platform.runLater(() -> text_Username_Register.requestFocus());
    }

    @FXML
    private void login() {
        hideBanner(loginStatusBox);
        showAuthPane(pane_Login);
        Platform.runLater(() -> text_Username_Login.requestFocus());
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
