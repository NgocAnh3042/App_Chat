module com.example.wavetalk.common {
    requires transitive java.rmi;

    exports com.example.social_network_application.Util;
    exports com.example.social_network_application.Login.Service;
    exports com.example.social_network_application.Client.Config;
    exports com.example.social_network_application.Login.Network;
    exports com.example.social_network_application.Client.Network;
    exports com.example.social_network_application.Rmi.Api;
    exports com.example.social_network_application.Rmi.Client;
    exports com.example.social_network_application.Rmi.Dto;
    exports com.example.social_network_application.Rmi.Security;

    opens com.example.social_network_application.Rmi.Dto;
}
