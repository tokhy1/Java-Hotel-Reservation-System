package hotel.gui;

import hotel.auth.AuthService;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidLoginException;
import hotel.exception.StorageException;
import hotel.model.User;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * JavaFX sign-in screen for staff authentication.
 *
 * <p>The visual design is part of the Neo-Brutalist pilot. Authentication,
 * validation, and callback behaviour are unchanged.</p>
 */
public class LoginView extends StackPane {

    private final AuthService authService;
    private final Consumer<User> onLoginSuccess;

    private final TextField usernameField;
    private final PasswordField passwordField;
    private final Button loginButton;

    /**
     * Creates the login view.
     *
     * @param authService    authentication service
     * @param onLoginSuccess callback invoked with the authenticated user
     */
    public LoginView(AuthService authService, Consumer<User> onLoginSuccess) {
        this.authService = Objects.requireNonNull(authService, "AuthService is required.");
        this.onLoginSuccess = Objects.requireNonNull(
                onLoginSuccess, "Login success callback is required.");

        getStyleClass().addAll("app-root", "nb-login-root");
        setPadding(new Insets(32));

        Label badge = new Label("HOTEL MANAGEMENT");
        badge.getStyleClass().addAll("login-badge", "nb-login-badge");

        Label title = new Label("Hotel Reservation System");
        title.getStyleClass().addAll("app-title", "nb-login-title");
        title.setWrapText(true);

        Label subtitle = new Label("Sign in with your staff account to continue.");
        subtitle.getStyleClass().addAll("app-subtitle", "nb-login-sub");
        subtitle.setWrapText(true);

        Region brandSpacer = new Region();
        VBox.setVgrow(brandSpacer, Priority.ALWAYS);

        Label brandNote = new Label("FRONT DESK  /  ROOMS  /  RESERVATIONS  /  PAYMENTS");
        brandNote.getStyleClass().add("nb-login-note");
        brandNote.setWrapText(true);

        VBox brandBox = new VBox(16, badge, title, subtitle, brandSpacer, brandNote);
        brandBox.getStyleClass().add("nb-login-brand");
        brandBox.setAlignment(Pos.TOP_LEFT);
        HBox.setHgrow(brandBox, Priority.ALWAYS);

        Label formHeading = new Label("STAFF SIGN IN");
        formHeading.getStyleClass().add("nb-login-heading");

        Label usernameLabel = new Label("USERNAME");
        usernameLabel.getStyleClass().addAll("form-label", "nb-label");

        usernameField = new TextField();
        usernameField.setPromptText("Enter your username");
        usernameField.getStyleClass().add("nb-field");

        Label passwordLabel = new Label("PASSWORD");
        passwordLabel.getStyleClass().addAll("form-label", "nb-label");

        passwordField = new PasswordField();
        passwordField.setPromptText("Enter your password");
        passwordField.getStyleClass().add("nb-field");
        usernameField.setOnAction(event -> passwordField.requestFocus());
        passwordField.setOnAction(event -> handleLogin());

        VBox formBox = new VBox(8,
                usernameLabel, usernameField,
                passwordLabel, passwordField);
        formBox.setPadding(new Insets(8, 0, 8, 0));

        loginButton = new Button("Sign In");
        loginButton.getStyleClass().addAll("primary-button", "nb-primary");
        loginButton.setMaxWidth(Double.MAX_VALUE);
        loginButton.setDefaultButton(true);
        loginButton.setOnAction(event -> handleLogin());

        Label formNote = new Label("Authorized hotel staff only.");
        formNote.getStyleClass().add("app-note");

        VBox formPanel = new VBox(18, formHeading, formBox, loginButton, formNote);
        formPanel.getStyleClass().add("nb-login-form");
        formPanel.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(formPanel, Priority.ALWAYS);

        HBox card = new HBox(brandBox, formPanel);
        card.getStyleClass().add("nb-login-card");
        card.setMaxWidth(840);
        card.setMinWidth(340);

        getChildren().add(card);
        StackPane.setAlignment(card, Pos.CENTER);
    }

    /**
     * Focuses the username field when the view is shown.
     */
    public void focusUsername() {
        usernameField.requestFocus();
    }

    private void handleLogin() {
        String username = usernameField.getText();
        String password = passwordField.getText();

        if (username == null || username.isBlank()) {
            passwordField.clear();
            AlertHelper.showWarning("Missing Username", "Please enter your username.");
            usernameField.requestFocus();
            return;
        }
        if (password == null || password.isBlank()) {
            passwordField.clear();
            AlertHelper.showWarning("Missing Password", "Please enter your password.");
            passwordField.requestFocus();
            return;
        }

        setAuthenticating(true);
        try {
            User user = authService.login(username, password);
            passwordField.clear();
            onLoginSuccess.accept(user);
        } catch (InvalidInputException | InvalidLoginException exception) {
            passwordField.clear();
            AlertHelper.showError("Sign In Failed", exception.getMessage());
            passwordField.requestFocus();
        } catch (StorageException exception) {
            passwordField.clear();
            AlertHelper.showError("Database Error", exception.getMessage());
        } finally {
            setAuthenticating(false);
        }
    }

    private void setAuthenticating(boolean authenticating) {
        usernameField.setDisable(authenticating);
        passwordField.setDisable(authenticating);
        loginButton.setDisable(authenticating);
        loginButton.setText(authenticating ? "Signing In..." : "Sign In");
    }
}
