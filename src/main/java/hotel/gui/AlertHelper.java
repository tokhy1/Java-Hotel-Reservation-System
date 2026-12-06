package hotel.gui;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;

import java.net.URL;
import java.util.Objects;

/**
 * Shared JavaFX alert helpers. Feature views should use these methods instead
 * of creating their own alert windows.
 *
 * <p>The {@code *Neo} variants opt in to the Neo-Brutalist dialog theme. The
 * original methods keep the default JavaFX appearance, so screens that have
 * not been redesigned are unaffected.</p>
 */
public final class AlertHelper {

    private static final String STYLESHEET = "/css/style.css";
    private static final String NEO_DIALOG_CLASS = "neo-dialog";

    private AlertHelper() {
        // Utility class.
    }

    /**
     * Applies the opt-in Neo-Brutalist theme to a dialog pane.
     *
     * @param dialogPane dialog pane to theme
     */
    public static void applyNeoBrutalist(DialogPane dialogPane) {
        Objects.requireNonNull(dialogPane, "DialogPane is required.");
        if (!dialogPane.getStyleClass().contains(NEO_DIALOG_CLASS)) {
            dialogPane.getStyleClass().add(NEO_DIALOG_CLASS);
        }
        URL stylesheet = AlertHelper.class.getResource(STYLESHEET);
        if (stylesheet != null) {
            String url = stylesheet.toExternalForm();
            if (!dialogPane.getStylesheets().contains(url)) {
                dialogPane.getStylesheets().add(url);
            }
        }
    }

    /**
     * Shows an information alert.
     *
     * @param title   window title
     * @param message message body
     */
    public static void showInfo(String title, String message) {
        show(Alert.AlertType.INFORMATION, title, message, false);
    }

    /**
     * Shows a Neo-Brutalist information alert.
     *
     * @param title   window title
     * @param message message body
     */
    public static void showInfoNeo(String title, String message) {
        show(Alert.AlertType.INFORMATION, title, message, true);
    }

    /**
     * Shows a warning alert.
     *
     * @param title   window title
     * @param message message body
     */
    public static void showWarning(String title, String message) {
        show(Alert.AlertType.WARNING, title, message, false);
    }

    /**
     * Shows a Neo-Brutalist warning alert.
     *
     * @param title   window title
     * @param message message body
     */
    public static void showWarningNeo(String title, String message) {
        show(Alert.AlertType.WARNING, title, message, true);
    }

    /**
     * Shows an error alert.
     *
     * @param title   window title
     * @param message message body
     */
    public static void showError(String title, String message) {
        show(Alert.AlertType.ERROR, title, message, false);
    }

    /**
     * Shows a Neo-Brutalist error alert.
     *
     * @param title   window title
     * @param message message body
     */
    public static void showErrorNeo(String title, String message) {
        show(Alert.AlertType.ERROR, title, message, true);
    }

    /**
     * Shows a confirmation alert.
     *
     * @param title   window title
     * @param message message body
     * @return {@code true} when the user confirms
     */
    public static boolean confirm(String title, String message) {
        return confirm(title, message, false);
    }

    /**
     * Shows a Neo-Brutalist confirmation alert.
     *
     * @param title   window title
     * @param message message body
     * @return {@code true} when the user confirms
     */
    public static boolean confirmNeo(String title, String message) {
        return confirm(title, message, true);
    }

    private static void show(Alert.AlertType type, String title, String message, boolean neo) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.setResizable(true);
        if (neo) {
            applyNeoBrutalist(alert.getDialogPane());
        }
        alert.showAndWait();
    }

    private static boolean confirm(String title, String message, boolean neo) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.setResizable(true);
        if (neo) {
            applyNeoBrutalist(alert.getDialogPane());
        }
        return alert.showAndWait()
                .filter(button -> button == ButtonType.OK)
                .isPresent();
    }
}
