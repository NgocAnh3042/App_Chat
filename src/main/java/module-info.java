module com.example.social_network_application {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires java.desktop;
    requires jakarta.mail;
    requires fontawesomefx;
    requires mysql.connector.j;

    // Export các gói cần thiết cho JavaFX
    exports com.example.social_network_application.Client.Main;
    exports com.example.social_network_application.Server;
    exports com.example.social_network_application.Login.Application; // THÊM DÒNG NÀY
    exports com.example.social_network_application;

    // Mở gói Controller cho FXML
    opens com.example.social_network_application.Login.Controller to javafx.fxml;
    opens com.example.social_network_application.Client.Controller to javafx.fxml;
    opens com.example.social_network_application.Client.Main to javafx.fxml;
    opens com.example.social_network_application.Login.Application to javafx.fxml, javafx.graphics; // THÊM DÒNG NÀY
}
