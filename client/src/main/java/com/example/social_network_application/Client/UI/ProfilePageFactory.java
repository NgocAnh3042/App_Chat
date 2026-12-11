package com.example.social_network_application.Client.UI;

import com.example.social_network_application.Rmi.Dto.UserProfileDto;
import com.example.social_network_application.Util.Constants;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcons;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Tạo giao diện Trang cá nhân theo chủ đề sáng WaveTalk, hỗ trợ hiển thị thông tin có chọn lọc và chỉnh sửa hồ sơ/avatar.
 */
public class ProfilePageFactory {

    public record ProfileUpdateRequest(
            File newAvatarFile,
            boolean removeAvatar,
            String displayName,
            String bio,
            String phone,
            String location,
            boolean showEmail,
            boolean showBio,
            boolean showPhone,
            boolean showLocation) {}

    @FunctionalInterface
    public interface ProfileSaveHandler {
        void save(ProfileUpdateRequest request, Runnable onSuccess, Consumer<String> onError);
    }

    public static VBox createProfilePage(String username, String avatarPath, String email, List<VBox> posts) {
        return createProfilePage(null, username, avatarPath, email, posts, null, null, null, null);
    }

    public static VBox createProfilePage(String username, String avatarPath, String email, List<VBox> posts, Runnable onLogout) {
        return createProfilePage(null, username, avatarPath, email, posts, onLogout, null, null, null);
    }

    public static VBox createProfilePage(
            String username,
            String avatarPath,
            String email,
            List<VBox> posts,
            Runnable onLogout,
            Runnable onToggleComposer,
            Node composerNode) {
        return createProfilePage(null, username, avatarPath, email, posts, onLogout, onToggleComposer, composerNode, null);
    }

    public static VBox createProfilePage(
            UserProfileDto profile,
            String fallbackUsername,
            String fallbackAvatarPath,
            String fallbackEmail,
            List<VBox> posts,
            Runnable onLogout,
            Runnable onToggleComposer,
            Node composerNode,
            ProfileSaveHandler onSaveProfile) {

        String username = firstNonBlank(profile != null ? profile.username() : null, fallbackUsername, "Người dùng");
        String displayName = firstNonBlank(profile != null ? profile.displayName() : null, username, "Người dùng");
        String avatarPath = profile != null && profile.avatarUrl() != null ? profile.avatarUrl() : safeStr(fallbackAvatarPath);
        String email = firstNonBlank(profile != null ? profile.email() : null, fallbackEmail, "");
        String bio = profile != null ? safeStr(profile.bio()) : "";
        String phone = profile != null ? safeStr(profile.phone()) : "";
        String location = profile != null ? safeStr(profile.location()) : "";

        boolean showEmail = profile == null || profile.showEmail();
        boolean showBio = profile == null || profile.showBio();
        boolean showPhone = profile != null && profile.showPhone();
        boolean showLocation = profile != null && profile.showLocation();

        VBox root = new VBox(16);
        root.setPadding(new Insets(0, 0, 24, 0));
        root.setFillWidth(true);

        // 1. Profile Header Card
        VBox headerCard = new VBox(16);
        headerCard.getStyleClass().add("surface-card");
        headerCard.setPadding(new Insets(22));

        HBox topRow = new HBox(18);
        topRow.setAlignment(Pos.CENTER_LEFT);

        Node avatarNode = AvatarFactory.createCircleAvatar(displayName, avatarPath, 84);
        StackPane avatarWrapper = new StackPane(avatarNode);
        avatarWrapper.getStyleClass().add("avatar-preview-frame");
        avatarWrapper.setMinSize(90, 90);
        avatarWrapper.setPrefSize(90, 90);
        avatarWrapper.setMaxSize(90, 90);

        VBox identityCol = new VBox(6);
        HBox.setHgrow(identityCol, Priority.ALWAYS);

        Label displayNameLabel = new Label(displayName);
        displayNameLabel.getStyleClass().add("text-title-lg");
        displayNameLabel.setWrapText(true);

        Label handleLabel = new Label("@" + username);
        handleLabel.getStyleClass().add("text-secondary");

        identityCol.getChildren().addAll(displayNameLabel, handleLabel);

        FlowPane infoChips = new FlowPane(8, 8);
        if (showBio && !bio.isBlank()) {
            infoChips.getChildren().add(createInfoChip(FontAwesomeIcons.COMMENT_ALT, bio, 440));
        }
        if (showEmail && !email.isBlank()) {
            infoChips.getChildren().add(createInfoChip(FontAwesomeIcons.ENVELOPE, email, 280));
        }
        if (showPhone && !phone.isBlank()) {
            infoChips.getChildren().add(createInfoChip(FontAwesomeIcons.PHONE, phone, 220));
        }
        if (showLocation && !location.isBlank()) {
            infoChips.getChildren().add(createInfoChip(FontAwesomeIcons.MAP_MARKER, location, 260));
        }

        if (infoChips.getChildren().isEmpty()) {
            Label emptyProfileHint = new Label("Chưa hiển thị thông tin cá nhân công khai.");
            emptyProfileHint.getStyleClass().add("text-caption");
            identityCol.getChildren().add(emptyProfileHint);
        } else {
            identityCol.getChildren().add(infoChips);
        }

        topRow.getChildren().addAll(avatarWrapper, identityCol);

        FlowPane actionsRow = new FlowPane(10, 8);
        actionsRow.setAlignment(Pos.CENTER_RIGHT);

        if (onSaveProfile != null) {
            FontAwesomeIcon editIcon = new FontAwesomeIcon();
            editIcon.setGlyphName(FontAwesomeIcons.PENCIL.name());
            editIcon.setSize("0.95em");
            editIcon.setFill(Color.web("#0F172A"));

            Button editProfileBtn = new Button("Chỉnh sửa trang cá nhân", editIcon);
            editProfileBtn.setGraphicTextGap(7);
            editProfileBtn.getStyleClass().add("btn-secondary");
            editProfileBtn.setOnAction(e -> {
                Window owner = headerCard.getScene() != null ? headerCard.getScene().getWindow() : null;
                UserProfileDto currentDto = new UserProfileDto(
                        profile != null ? safeStr(profile.userId()) : "",
                        username,
                        email,
                        avatarPath,
                        displayName,
                        bio,
                        phone,
                        location,
                        showEmail,
                        showBio,
                        showPhone,
                        showLocation
                );
                openEditProfileDialog(owner, currentDto, onSaveProfile);
            });
            actionsRow.getChildren().add(editProfileBtn);
        }

        if (onToggleComposer != null) {
            Button createPostBtn = new Button("+ Đăng bài mới");
            createPostBtn.getStyleClass().add("btn-primary");
            createPostBtn.setOnAction(e -> onToggleComposer.run());
            actionsRow.getChildren().add(createPostBtn);
        }

        if (onLogout != null) {
            FontAwesomeIcon signOutIcon = new FontAwesomeIcon();
            signOutIcon.setGlyphName(FontAwesomeIcons.SIGN_OUT.name());
            signOutIcon.setSize("0.95em");
            signOutIcon.setFill(Color.web("#DC2626"));

            Button logoutBtn = new Button("Đăng xuất", signOutIcon);
            logoutBtn.setGraphicTextGap(6);
            logoutBtn.getStyleClass().add("btn-danger-ghost");
            logoutBtn.setOnAction(e -> onLogout.run());
            actionsRow.getChildren().add(logoutBtn);
        }

        headerCard.getChildren().addAll(topRow, actionsRow);
        root.getChildren().add(headerCard);

        // 2. Inline Post Composer
        if (composerNode != null) {
            root.getChildren().add(composerNode);
        }

        // 3. Posts List Header
        int postCount = posts != null ? posts.size() : 0;
        HBox postsHeaderRow = new HBox(8);
        postsHeaderRow.setAlignment(Pos.CENTER_LEFT);
        postsHeaderRow.setPadding(new Insets(4, 2, 0, 2));

        Label postsTitle = new Label("Bài viết của bạn");
        postsTitle.getStyleClass().add("text-title-md");

        Label countBadge = new Label(String.valueOf(postCount));
        countBadge.getStyleClass().add("badge-count-muted");

        postsHeaderRow.getChildren().addAll(postsTitle, countBadge);
        root.getChildren().add(postsHeaderRow);

        if (posts == null || posts.isEmpty()) {
            VBox emptyBox = new VBox(8);
            emptyBox.getStyleClass().add("empty-state-box");

            Label emptyTitle = new Label("Bạn chưa đăng bài viết nào");
            emptyTitle.getStyleClass().add("empty-state-title");

            Label emptySub = new Label("Hãy nhấn \"+ Đăng bài mới\" để chia sẻ khoảnh khắc đầu tiên của bạn.");
            emptySub.getStyleClass().add("empty-state-subtitle");
            emptySub.setWrapText(true);

            emptyBox.getChildren().addAll(emptyTitle, emptySub);
            root.getChildren().add(emptyBox);
        } else {
            root.getChildren().addAll(posts);
        }

        return root;
    }

    private static HBox createInfoChip(FontAwesomeIcons glyph, String text, double maxTextWidth) {
        FontAwesomeIcon icon = new FontAwesomeIcon();
        icon.setGlyphName(glyph.name());
        icon.setSize("0.95em");
        icon.setFill(Color.web("#2563EB"));

        Label lbl = new Label(text);
        lbl.setWrapText(true);
        lbl.setMaxWidth(maxTextWidth);
        lbl.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #0F172A;");

        HBox chip = new HBox(7, icon, lbl);
        chip.setAlignment(Pos.CENTER_LEFT);
        chip.getStyleClass().add("profile-info-chip");
        return chip;
    }

    private static void openEditProfileDialog(Window owner, UserProfileDto current, ProfileSaveHandler onSaveProfile) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Chỉnh sửa trang cá nhân");
        dialog.setHeaderText(null);
        DialogHelper.applyTheme(dialog, owner);

        final File[] chosenAvatarFile = {null};
        final boolean[] removeAvatarFlag = {false};

        // Avatar section
        StackPane previewHost = new StackPane();
        previewHost.getStyleClass().add("avatar-preview-frame");
        previewHost.setMinSize(76, 76);
        previewHost.setPrefSize(76, 76);
        previewHost.setMaxSize(76, 76);
        String previewName = firstNonBlank(current.displayName(), current.username(), "Người dùng");
        previewHost.getChildren().setAll(AvatarFactory.createCircleAvatar(previewName, current.avatarUrl(), 70));

        Label avatarStatusLabel = new Label(
                current.avatarUrl() != null && !current.avatarUrl().isBlank()
                        ? "Đang sử dụng ảnh đại diện hiện tại"
                        : "Chưa có ảnh đại diện"
        );
        avatarStatusLabel.getStyleClass().add("text-secondary");
        avatarStatusLabel.setWrapText(true);

        FontAwesomeIcon imgIcon = new FontAwesomeIcon();
        imgIcon.setGlyphName(FontAwesomeIcons.IMAGE.name());
        imgIcon.setSize("0.95em");
        imgIcon.setFill(Color.web("#0F172A"));

        Button chooseAvatarBtn = new Button("Đổi ảnh đại diện", imgIcon);
        chooseAvatarBtn.setGraphicTextGap(6);
        chooseAvatarBtn.getStyleClass().add("btn-secondary");

        Button removeAvatarBtn = new Button("Xóa ảnh");
        removeAvatarBtn.getStyleClass().add("btn-danger-ghost");
        boolean hasExistingAvatar = current.avatarUrl() != null && !current.avatarUrl().isBlank();
        removeAvatarBtn.setVisible(hasExistingAvatar);
        removeAvatarBtn.setManaged(hasExistingAvatar);

        HBox avatarBtns = new HBox(8, chooseAvatarBtn, removeAvatarBtn);
        avatarBtns.setAlignment(Pos.CENTER_LEFT);

        VBox avatarInfoCol = new VBox(6, avatarStatusLabel, avatarBtns);
        HBox.setHgrow(avatarInfoCol, Priority.ALWAYS);

        HBox avatarSection = new HBox(14, previewHost, avatarInfoCol);
        avatarSection.setAlignment(Pos.CENTER_LEFT);
        avatarSection.getStyleClass().add("profile-info-chip");
        avatarSection.setPadding(new Insets(12));

        // Form fields
        Label displayNameLbl = new Label("Tên hiển thị");
        displayNameLbl.getStyleClass().add("field-label");
        TextField displayNameField = new TextField(safeStr(current.displayName()));
        displayNameField.setPromptText("Nhập tên hiển thị...");
        displayNameField.getStyleClass().add("input-field");

        Label bioLbl = new Label("Giới thiệu bản thân");
        bioLbl.getStyleClass().add("field-label");
        TextArea bioArea = new TextArea(safeStr(current.bio()));
        bioArea.setPromptText("Chia sẻ đôi nét về bạn (tối đa 300 ký tự)...");
        bioArea.setWrapText(true);
        bioArea.setPrefRowCount(2);
        bioArea.getStyleClass().add("text-area-modern");
        CheckBox showBioCheck = new CheckBox("Hiển thị giới thiệu trên trang cá nhân");
        showBioCheck.setSelected(current.showBio());

        Label emailLbl = new Label("Email tài khoản");
        emailLbl.getStyleClass().add("field-label");
        Label emailValueLabel = new Label(current.email() != null && !current.email().isBlank() ? current.email() : "Chưa liên kết email");
        emailValueLabel.getStyleClass().add("text-secondary");
        CheckBox showEmailCheck = new CheckBox("Hiển thị email trên trang cá nhân");
        showEmailCheck.setSelected(current.showEmail());

        Label phoneLbl = new Label("Số điện thoại");
        phoneLbl.getStyleClass().add("field-label");
        TextField phoneField = new TextField(safeStr(current.phone()));
        phoneField.setPromptText("Ví dụ: 0912345678");
        phoneField.getStyleClass().add("input-field");
        CheckBox showPhoneCheck = new CheckBox("Hiển thị số điện thoại trên trang cá nhân");
        showPhoneCheck.setSelected(current.showPhone());

        Label locationLbl = new Label("Nơi sống / Địa điểm");
        locationLbl.getStyleClass().add("field-label");
        TextField locationField = new TextField(safeStr(current.location()));
        locationField.setPromptText("Ví dụ: Hà Nội, Việt Nam");
        locationField.getStyleClass().add("input-field");
        CheckBox showLocationCheck = new CheckBox("Hiển thị địa điểm trên trang cá nhân");
        showLocationCheck.setSelected(current.showLocation());

        // Error banner + saving indicator
        Label errorLabel = new Label();
        errorLabel.getStyleClass().add("field-error-text");
        errorLabel.setWrapText(true);
        HBox errorBox = new HBox(errorLabel);
        errorBox.getStyleClass().add("form-banner-error");
        errorBox.setVisible(false);
        errorBox.setManaged(false);

        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setPrefSize(18, 18);
        Label savingLbl = new Label("Đang lưu thay đổi...");
        savingLbl.getStyleClass().add("text-secondary");
        HBox savingRow = new HBox(8, spinner, savingLbl);
        savingRow.setAlignment(Pos.CENTER_LEFT);
        savingRow.setVisible(false);
        savingRow.setManaged(false);

        VBox formBox = new VBox(10,
                avatarSection,
                displayNameLbl, displayNameField,
                bioLbl, bioArea, showBioCheck,
                emailLbl, emailValueLabel, showEmailCheck,
                phoneLbl, phoneField, showPhoneCheck,
                locationLbl, locationField, showLocationCheck,
                savingRow,
                errorBox
        );
        formBox.setPadding(new Insets(8, 6, 4, 2));

        ScrollPane formScroll = new ScrollPane(formBox);
        formScroll.setFitToWidth(true);
        formScroll.setPrefViewportWidth(470);
        formScroll.setPrefViewportHeight(470);
        dialog.getDialogPane().setContent(formScroll);

        chooseAvatarBtn.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Chọn ảnh đại diện mới");
            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Tệp ảnh", "*.png", "*.jpg", "*.jpeg", "*.gif")
            );
            Window chooserOwner = dialog.getDialogPane().getScene() != null ? dialog.getDialogPane().getScene().getWindow() : owner;
            File selected = chooser.showOpenDialog(chooserOwner);
            if (selected == null) {
                return;
            }
            if (!selected.isFile() || selected.length() > Constants.MAX_MEDIA_IMAGE_SIZE) {
                errorLabel.setText("Ảnh đại diện không hợp lệ hoặc vượt quá 5MB.");
                errorBox.setVisible(true);
                errorBox.setManaged(true);
                return;
            }
            Image previewImg = new Image(selected.toURI().toString(), 160, 160, true, true);
            if (previewImg.isError() || previewImg.getWidth() <= 0) {
                errorLabel.setText("Không thể đọc định dạng ảnh đã chọn.");
                errorBox.setVisible(true);
                errorBox.setManaged(true);
                return;
            }
            errorBox.setVisible(false);
            errorBox.setManaged(false);
            chosenAvatarFile[0] = selected;
            removeAvatarFlag[0] = false;
            previewHost.getChildren().setAll(AvatarFactory.buildCircularImageView(previewImg, 70));
            avatarStatusLabel.setText("Đã chọn ảnh mới: " + selected.getName());
            removeAvatarBtn.setVisible(true);
            removeAvatarBtn.setManaged(true);
        });

        removeAvatarBtn.setOnAction(e -> {
            chosenAvatarFile[0] = null;
            removeAvatarFlag[0] = true;
            String titleName = firstNonBlank(displayNameField.getText(), current.username(), "Người dùng");
            previewHost.getChildren().setAll(AvatarFactory.createCircleAvatar(titleName, "", 70));
            avatarStatusLabel.setText("Ảnh đại diện sẽ được gỡ khi lưu.");
            removeAvatarBtn.setVisible(false);
            removeAvatarBtn.setManaged(false);
            errorBox.setVisible(false);
            errorBox.setManaged(false);
        });

        ButtonType saveType = new ButtonType("Lưu thay đổi", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("Hủy", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().setAll(cancelType, saveType);

        Button saveBtn = (Button) dialog.getDialogPane().lookupButton(saveType);
        saveBtn.getStyleClass().add("btn-primary");
        Button cancelBtn = (Button) dialog.getDialogPane().lookupButton(cancelType);
        cancelBtn.getStyleClass().add("btn-secondary");

        AtomicBoolean saving = new AtomicBoolean(false);
        saveBtn.addEventFilter(ActionEvent.ACTION, ev -> {
            ev.consume();
            if (!saving.compareAndSet(false, true)) {
                return;
            }

            String newDisplay = displayNameField.getText() != null ? displayNameField.getText().trim() : "";
            String newBio = bioArea.getText() != null ? bioArea.getText().trim() : "";
            String newPhone = phoneField.getText() != null ? phoneField.getText().trim() : "";
            String newLocation = locationField.getText() != null ? locationField.getText().trim() : "";

            if (newDisplay.isEmpty()) {
                errorLabel.setText("Tên hiển thị không được để trống.");
                errorBox.setVisible(true);
                errorBox.setManaged(true);
                saving.set(false);
                return;
            }
            if (newDisplay.length() > 80) {
                errorLabel.setText("Tên hiển thị tối đa 80 ký tự.");
                errorBox.setVisible(true);
                errorBox.setManaged(true);
                saving.set(false);
                return;
            }
            if (newBio.length() > 300) {
                errorLabel.setText("Giới thiệu tối đa 300 ký tự.");
                errorBox.setVisible(true);
                errorBox.setManaged(true);
                saving.set(false);
                return;
            }
            if (newPhone.length() > 25) {
                errorLabel.setText("Số điện thoại tối đa 25 ký tự.");
                errorBox.setVisible(true);
                errorBox.setManaged(true);
                saving.set(false);
                return;
            }
            if (newLocation.length() > 120) {
                errorLabel.setText("Địa điểm tối đa 120 ký tự.");
                errorBox.setVisible(true);
                errorBox.setManaged(true);
                saving.set(false);
                return;
            }

            errorBox.setVisible(false);
            errorBox.setManaged(false);
            savingRow.setVisible(true);
            savingRow.setManaged(true);
            saveBtn.setDisable(true);
            cancelBtn.setDisable(true);
            chooseAvatarBtn.setDisable(true);
            removeAvatarBtn.setDisable(true);

            ProfileUpdateRequest req = new ProfileUpdateRequest(
                    chosenAvatarFile[0],
                    removeAvatarFlag[0],
                    newDisplay,
                    newBio,
                    newPhone,
                    newLocation,
                    showEmailCheck.isSelected(),
                    showBioCheck.isSelected(),
                    showPhoneCheck.isSelected(),
                    showLocationCheck.isSelected()
            );

            onSaveProfile.save(
                    req,
                    () -> Platform.runLater(() -> {
                        saving.set(false);
                        dialog.close();
                    }),
                    errMsg -> Platform.runLater(() -> {
                        saving.set(false);
                        savingRow.setVisible(false);
                        savingRow.setManaged(false);
                        saveBtn.setDisable(false);
                        cancelBtn.setDisable(false);
                        chooseAvatarBtn.setDisable(false);
                        removeAvatarBtn.setDisable(false);
                        errorLabel.setText(errMsg != null && !errMsg.isBlank() ? errMsg : "Không thể lưu thay đổi hồ sơ.");
                        errorBox.setVisible(true);
                        errorBox.setManaged(true);
                    })
            );
        });

        dialog.showAndWait();
    }

    private static String safeStr(String s) {
        return s != null ? s : "";
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) {
                return v.trim();
            }
        }
        return "";
    }
}
