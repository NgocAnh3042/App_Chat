module com.example.wavetalk.client {
    requires com.example.wavetalk.common;
    requires java.rmi;
    requires javafx.controls;
    requires javafx.fxml;
    requires java.desktop;
    requires fontawesomefx;

    exports com.example.social_network_application.Login.Application;
    exports com.example.social_network_application.Client.Main;

    opens com.example.social_network_application.Login.Controller to javafx.fxml;
    opens com.example.social_network_application.Client.Controller to javafx.fxml;
    opens com.example.social_network_application.Client.Main to javafx.fxml, javafx.graphics;
    opens com.example.social_network_application.Login.Application to javafx.fxml, javafx.graphics;
}
