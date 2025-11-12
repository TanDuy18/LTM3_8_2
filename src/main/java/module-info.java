module org.example.ltm3_8_2 {
    requires java.rmi;
    requires java.sql;  // For JDBC
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics;
    requires mysql.connector.j;  // For MySQL

    // Exports cho RMI và JavaFX
    exports org.example.ltm3_8_2.common;      // Cho ServeService/UserDTO
    exports org.example.ltm3_8_2.client;      // Cho FXML controllers
    exports org.example.ltm3_8_2.server;      // Cho ServerImpl
    exports org.example.ltm3_8_2;             // <-- Thêm: Export package gốc cho HelloApplication (JavaFX Launcher)

    // Opens cho reflection (FXML và RMI)
    opens org.example.ltm3_8_2.client to javafx.fxml;  // Cho FXML load controllers
    opens org.example.ltm3_8_2 to javafx.graphics;     // <-- Thêm: Cho JavaFX access Application class
    opens org.example.ltm3_8_2.server to java.rmi;     // Cho RMI export
}