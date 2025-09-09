module org.example.toeicmarksheet {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.desktop;
    requires javafx.swing;


    opens org.example.toeicmarksheet to javafx.fxml;
    exports org.example.toeicmarksheet;
}