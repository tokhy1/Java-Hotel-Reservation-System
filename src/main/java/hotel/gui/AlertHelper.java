package hotel.gui;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;

/**
 * Shared JavaFX alert helpers. Feature views should use these methods instead
 * of creating their own alert windows.
 */
public final class AlertHelper {

    private AlertHelper() {
        // Utility class.
    }

    /**
     * Shows an information alert.
     *
     * @param title   window title
     * @param message message body
     */
    public static void showInfo(String title, String message) {
        show(Alert.AlertType.INFORMATION, title, message);
    }

    /**
     * Shows a warning alert.
     *
     * @param title   window title
     * @param message message body
     */
    public static void showWarning(String title, String message) {
        show(Alert.AlertType.WARNING, title, message);
    }

    /**
     * Shows an error alert.
     *
     * @param title   window title
     * @param message message body
     */
    public static void showError(String title, String message) {
        show(Alert.AlertType.ERROR, title, message);
    }

    /**
     * Shows a confirmation alert.
     *
     * @param title   window title
     * @param message message body
     * @return {@code true} when the user confirms
     */
    public static boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.setResizable(true);
        return alert.showAndWait()
                .filter(button -> button == ButtonType.OK)
                .isPresent();
    }

    private static void show(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.setResizable(true);
        alert.showAndWait();
    }
}
