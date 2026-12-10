module com.example.wavetalk.server {
    requires com.example.wavetalk.common;
    requires java.sql;
    requires java.rmi;
    requires jakarta.mail;
    requires mysql.connector.j;

    exports com.example.social_network_application.Server;
    exports com.example.social_network_application.Server.Controller;
    exports com.example.social_network_application.Server.Handler;
    exports com.example.social_network_application.Server.Model;
    exports com.example.social_network_application.Server.Repository;
    exports com.example.social_network_application.Server.Rmi;
    exports com.example.social_network_application.Server.Service;
    exports com.example.social_network_application.Server.View;
    exports com.example.social_network_application.Database;
    exports com.example.social_network_application.Login.Ma_Hoa;
}
