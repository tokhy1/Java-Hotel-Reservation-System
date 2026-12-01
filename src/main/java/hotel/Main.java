package hotel;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Temporary application entry point for the shared project foundation.
 *
 * <p>Feature 1 and Feature 2 owners replace this placeholder with the real
 * {@code LoginView}/{@code MainView} flow. Keeping this screen free of feature
 * dependencies lets the foundation compile and run before those features are
 * implemented.</p>
 */
public class Main extends Application {

    @Override
    public void start(Stage stage) {
        Label title = new Label("Hotel Reservation System");
        title.getStyleClass().add("app-title");

        Label subtitle = new Label("Project foundation is ready.");
        subtitle.getStyleClass().add("app-subtitle");

        Label note = new Label(
                "Sign in, navigation, and feature screens will be connected by the team.");
        note.getStyleClass().add("app-note");

        VBox root = new VBox(12, title, subtitle, note);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(40));
        root.getStyleClass().add("app-root");

        Scene scene = new Scene(root, 720, 420);
        java.net.URL stylesheet = Main.class.getResource("/css/style.css");
        if (stylesheet != null) {
            scene.getStylesheets().add(stylesheet.toExternalForm());
        }

        stage.setTitle("Hotel Reservation System");
        stage.setMinWidth(640);
        stage.setMinHeight(360);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
