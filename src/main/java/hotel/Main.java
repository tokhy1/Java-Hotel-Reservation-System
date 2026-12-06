package hotel;

import hotel.gui.AlertHelper;
import hotel.gui.LoginView;
import hotel.gui.MainView;
import hotel.repository.jdbc.DBConnection;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.net.URL;
import java.sql.SQLException;

/**
 * JavaFX application entry point for the Hotel Reservation System.
 */
public class Main extends Application {

    private AppServices appServices;
    private Scene scene;

    @Override
    public void start(Stage stage) {
        try {
            DBConnection.initialize();
        } catch (SQLException exception) {
            AlertHelper.showError(
                    "Startup Error",
                    "Could not initialize the hotel database: " + exception.getMessage());
            Platform.exit();
            return;
        }

        appServices = new AppServices();

        scene = new Scene(new StackPane(), 1120, 720);
        URL stylesheet = Main.class.getResource("/css/style.css");
        if (stylesheet != null) {
            scene.getStylesheets().add(stylesheet.toExternalForm());
        }

        stage.setTitle("Hotel Reservation System");
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.setScene(scene);

        showLoginView();
        stage.show();
    }

    private void showLoginView() {
        LoginView loginView = new LoginView(
                appServices.getAuthService(),
                user -> showMainView());
        scene.setRoot(loginView);
        Platform.runLater(loginView::focusUsername);
    }

    private void showMainView() {
        MainView mainView = new MainView(appServices, this::showLoginView);
        scene.setRoot(mainView);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
