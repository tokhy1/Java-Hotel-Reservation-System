package hotel.gui;

import hotel.auth.AuthorizationService;
import hotel.auth.Session;
import hotel.exception.DuplicateRecordException;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.exception.UnauthorizedException;
import hotel.model.Admin;
import hotel.model.Receptionist;
import hotel.model.User;
import hotel.model.enums.Permission;
import hotel.model.enums.Role;
import hotel.service.UserService;
import hotel.util.Validator;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * JavaFX management view for staff accounts (Feature 03).
 */
public class UserView extends VBox {

    private final UserService userService;
    private final ObservableList<User> masterUsers = FXCollections.observableArrayList();
    private final FilteredList<User> filteredUsers = new FilteredList<>(masterUsers, user -> true);

    private final Label countBadge = new Label("0 Staff");
    private final TextField searchField = new TextField();
    private final TableView<User> userTable = new TableView<>();

    private final Button editButton = new Button("Edit User");
    private final Button resetPasswordButton = new Button("Reset Password");
    private final Button deleteButton = new Button("Delete User");

    /**
     * Creates the user management view.
     *
     * @param userService shared staff account service
     */
    public UserView(UserService userService) {
        this.userService = Objects.requireNonNull(userService, "UserService is required.");

        getStyleClass().add("nb-user-view");
        setSpacing(16);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        if (!AuthorizationService.hasPermission(Permission.MANAGE_STAFF)) {
            getChildren().add(buildUnauthorizedCard());
            return;
        }

        getChildren().addAll(buildHeader(), buildToolbar(), buildTableCard());
        VBox.setVgrow(userTable.getParent(), Priority.ALWAYS);

        configureSearch();
        configureSelectionBindings();
        loadUsers();
    }

    private VBox buildUnauthorizedCard() {
        Label tag = new Label("ACCESS RESTRICTED");
        tag.getStyleClass().add("placeholder-tag");

        Label title = new Label("Unauthorized Access");
        title.getStyleClass().add("placeholder-title");

        Label message = new Label(
                "You do not have permission to manage staff accounts (MANAGE_STAFF required).");
        message.getStyleClass().add("placeholder-subtitle");

        VBox card = new VBox(12, tag, title, message);
        card.getStyleClass().addAll("content-card", "nb-card");
        card.setMaxWidth(640);
        return card;
    }

    private HBox buildHeader() {
        Label title = new Label("User Management");
        title.getStyleClass().addAll("section-title", "nb-view-title");

        Label subtitle = new Label(
                "Create, update, and manage administrator and receptionist accounts.");
        subtitle.getStyleClass().addAll("app-subtitle", "nb-view-subtitle");

        VBox titleBox = new VBox(4, title, subtitle);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        countBadge.getStyleClass().addAll("count-badge", "nb-count-badge");

        HBox header = new HBox(12, titleBox, spacer, countBadge);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private HBox buildToolbar() {
        searchField.setPromptText("Search by name, username, phone, or email...");
        searchField.setPrefWidth(280);
        searchField.getStyleClass().add("nb-field");
        HBox.setHgrow(searchField, Priority.SOMETIMES);

        Button refreshButton = new Button("Refresh");
        refreshButton.getStyleClass().addAll("secondary-button", "nb-btn");
        refreshButton.setOnAction(event -> loadUsers());

        Button addButton = new Button("Add User");
        addButton.getStyleClass().addAll("primary-button", "nb-btn", "nb-btn-primary");
        addButton.setOnAction(event -> openUserDialog(null));

        editButton.getStyleClass().addAll("secondary-button", "nb-btn");
        editButton.setOnAction(event -> {
            User selected = requireSelectedUser();
            if (selected != null) {
                openUserDialog(selected);
            }
        });

        resetPasswordButton.getStyleClass().addAll("secondary-button", "nb-btn");
        resetPasswordButton.setOnAction(event -> handleResetPassword());

        deleteButton.getStyleClass().addAll("danger-button", "nb-btn", "nb-btn-danger");
        deleteButton.setOnAction(event -> handleDelete());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox toolbar = new HBox(10,
                searchField, refreshButton, spacer,
                addButton, editButton, resetPasswordButton, deleteButton);
        toolbar.getStyleClass().addAll("toolbar-bar", "nb-toolbar");
        toolbar.setAlignment(Pos.CENTER_LEFT);
        return toolbar;
    }

    private VBox buildTableCard() {
        configureTableColumns();

        SortedList<User> sortedUsers = new SortedList<>(filteredUsers);
        sortedUsers.comparatorProperty().bind(userTable.comparatorProperty());
        userTable.setItems(sortedUsers);
        userTable.getStyleClass().add("nb-table");
        userTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        userTable.setPlaceholder(new Label("No staff accounts found."));
        userTable.setRowFactory(table -> {
            TableRow<User> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    openUserDialog(row.getItem());
                }
            });
            return row;
        });

        VBox card = new VBox(userTable);
        card.getStyleClass().addAll("table-card", "nb-table-card");
        VBox.setVgrow(userTable, Priority.ALWAYS);
        return card;
    }

    private void configureTableColumns() {
        TableColumn<User, Integer> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<User, String> nameCol = new TableColumn<>("Full Name");
        nameCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getName()));

        TableColumn<User, String> usernameCol = new TableColumn<>("Username");
        usernameCol.setCellValueFactory(
                cell -> new ReadOnlyStringWrapper(cell.getValue().getUsername()));

        TableColumn<User, String> phoneCol = new TableColumn<>("Phone");
        phoneCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getPhone()));

        TableColumn<User, String> emailCol = new TableColumn<>("Email");
        emailCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getEmail()));

        TableColumn<User, Role> roleCol = new TableColumn<>("Role");
        roleCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getRole()));
        roleCol.setMinWidth(120);
        roleCol.setMaxWidth(150);
        roleCol.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Role role, boolean empty) {
                super.updateItem(role, empty);
                if (empty || role == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label pill = new Label(role.name());
                pill.getStyleClass().addAll(
                        role == Role.ADMIN ? "role-badge-admin" : "role-badge-receptionist",
                        role == Role.ADMIN ? "nb-badge-admin" : "nb-badge-receptionist");
                setGraphic(pill);
                setText(null);
            }
        });

        userTable.getColumns().setAll(
                List.of(idCol, nameCol, usernameCol, phoneCol, emailCol, roleCol));
    }

    private void configureSearch() {
        searchField.textProperty().addListener((obs, oldText, newText) -> {
            String query = newText == null ? "" : newText.trim().toLowerCase(Locale.ROOT);
            filteredUsers.setPredicate(user -> {
                if (query.isEmpty()) {
                    return true;
                }
                return containsIgnoreCase(user.getName(), query)
                        || containsIgnoreCase(user.getUsername(), query)
                        || containsIgnoreCase(user.getPhone(), query)
                        || containsIgnoreCase(user.getEmail(), query);
            });
            updateCountBadge();
        });
    }

    private void configureSelectionBindings() {
        var noSelection = userTable.getSelectionModel().selectedItemProperty().isNull();
        editButton.disableProperty().bind(noSelection);
        resetPasswordButton.disableProperty().bind(noSelection);
        deleteButton.disableProperty().bind(noSelection);
    }

    private void loadUsers() {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_STAFF)) {
            AlertHelper.showErrorNeo("Unauthorized", "You are not allowed to view staff accounts.");
            return;
        }
        try {
            List<User> users = userService.getAllUsers();
            masterUsers.setAll(users);
            updateCountBadge();
        } catch (UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Load Failed", exception.getMessage());
        }
    }

    private void updateCountBadge() {
        int visible = filteredUsers.size();
        int total = masterUsers.size();
        if (visible == total) {
            countBadge.setText(total + (total == 1 ? " Staff Member" : " Staff Members"));
        } else {
            countBadge.setText(visible + " of " + total + " Staff");
        }
    }

    private void openUserDialog(User existingUser) {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_STAFF)) {
            AlertHelper.showErrorNeo("Unauthorized", "You are not allowed to manage staff accounts.");
            return;
        }

        boolean isEdit = existingUser != null;
        boolean editingSelf = isEdit
                && Session.getCurrentUser() != null
                && Session.getCurrentUser().getId() == existingUser.getId();
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle(isEdit ? "Edit Staff Account" : "Add Staff Account");
        dialog.setHeaderText(isEdit
                ? "Update details for '" + existingUser.getUsername() + "'"
                : "Create a new hotel staff account");

        ButtonType saveButtonType = new ButtonType(
                isEdit ? "Save Changes" : "Create User", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(16));

        TextField nameField = new TextField(isEdit ? existingUser.getName() : "");
        nameField.setPromptText("Full name");
        nameField.setPrefWidth(260);

        TextField usernameField = new TextField(isEdit ? existingUser.getUsername() : "");
        usernameField.setPromptText("3-30 letters, digits, underscores");

        TextField phoneField = new TextField(isEdit ? existingUser.getPhone() : "");
        phoneField.setPromptText("7-15 digits (optional +)");

        TextField emailField = new TextField(isEdit ? existingUser.getEmail() : "");
        emailField.setPromptText("name@hotel.local");

        ComboBox<Role> roleCombo = new ComboBox<>(
                FXCollections.observableArrayList(Role.ADMIN, Role.RECEPTIONIST));
        roleCombo.setValue(isEdit ? existingUser.getRole() : Role.RECEPTIONIST);
        roleCombo.setMaxWidth(Double.MAX_VALUE);
        roleCombo.setDisable(editingSelf);

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Minimum 6 characters");

        int row = 0;
        grid.add(new Label("Full Name:"), 0, row);
        grid.add(nameField, 1, row++);

        grid.add(new Label("Username:"), 0, row);
        grid.add(usernameField, 1, row++);

        grid.add(new Label("Phone:"), 0, row);
        grid.add(phoneField, 1, row++);

        grid.add(new Label("Email:"), 0, row);
        grid.add(emailField, 1, row++);

        grid.add(new Label("Role:"), 0, row);
        grid.add(roleCombo, 1, row++);

        if (editingSelf) {
            Label roleNote = new Label("You cannot change your own role.");
            roleNote.getStyleClass().add("app-note");
            grid.add(roleNote, 1, row++);
        }

        if (!isEdit) {
            grid.add(new Label("Password:"), 0, row);
            grid.add(passwordField, 1, row);
        }

        dialog.getDialogPane().setContent(grid);
        AlertHelper.applyNeoBrutalist(dialog.getDialogPane());

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveButtonType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                String name = nameField.getText();
                String username = usernameField.getText();
                String phone = phoneField.getText();
                String email = emailField.getText();
                Role role = roleCombo.getValue();
                if (role == null) {
                    throw new InvalidInputException("Role is required.");
                }

                if (isEdit) {
                    User updated = createUserModel(
                            existingUser.getId(), name, phone, email, username, role);
                    userService.updateUser(updated);
                    loadUsers();
                    AlertHelper.showInfoNeo("User Updated",
                            "Staff account '" + updated.getUsername() + "' was updated.");
                } else {
                    String plainPassword = passwordField.getText();
                    Validator.requireValidPassword(plainPassword);
                    User created = createUserModel(0, name, phone, email, username, role);
                    userService.addUser(created, plainPassword);
                    passwordField.clear();
                    loadUsers();
                    AlertHelper.showInfoNeo("User Created",
                            "Staff account '" + created.getUsername() + "' was created.");
                }
            } catch (InvalidInputException | DuplicateRecordException
                     | RecordNotFoundException | UnauthorizedException
                     | StorageException exception) {
                passwordField.clear();
                AlertHelper.showErrorNeo(
                        isEdit ? "Update Failed" : "Creation Failed", exception.getMessage());
                event.consume();
            }
        });

        dialog.showAndWait();
    }

    private void handleResetPassword() {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_STAFF)) {
            AlertHelper.showErrorNeo("Unauthorized", "You are not allowed to reset passwords.");
            return;
        }
        User selected = requireSelectedUser();
        if (selected == null) {
            return;
        }

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Reset Password");
        dialog.setHeaderText("Set a new password for '" + selected.getUsername()
                + "' (" + selected.getName() + ")");

        ButtonType resetButtonType = new ButtonType("Reset Password", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(resetButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(16));

        PasswordField newPasswordField = new PasswordField();
        newPasswordField.setPromptText("Minimum 6 characters");
        newPasswordField.setPrefWidth(240);

        PasswordField confirmPasswordField = new PasswordField();
        confirmPasswordField.setPromptText("Re-enter new password");

        grid.add(new Label("New Password:"), 0, 0);
        grid.add(newPasswordField, 1, 0);
        grid.add(new Label("Confirm Password:"), 0, 1);
        grid.add(confirmPasswordField, 1, 1);

        dialog.getDialogPane().setContent(grid);
        AlertHelper.applyNeoBrutalist(dialog.getDialogPane());

        Button resetButton = (Button) dialog.getDialogPane().lookupButton(resetButtonType);
        resetButton.addEventFilter(ActionEvent.ACTION, event -> {
            String newPassword = newPasswordField.getText();
            String confirmPassword = confirmPasswordField.getText();
            try {
                Validator.requireValidPassword(newPassword);
                if (!newPassword.equals(confirmPassword)) {
                    throw new InvalidInputException("Passwords do not match.");
                }
                userService.resetPassword(selected.getId(), newPassword);
                AlertHelper.showInfoNeo("Password Reset",
                        "Password for '" + selected.getUsername() + "' was updated.");
            } catch (InvalidInputException | RecordNotFoundException
                     | UnauthorizedException | StorageException exception) {
                AlertHelper.showErrorNeo("Reset Password Failed", exception.getMessage());
                event.consume();
            } finally {
                newPasswordField.clear();
                confirmPasswordField.clear();
            }
        });

        dialog.showAndWait();
    }

    private void handleDelete() {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_STAFF)) {
            AlertHelper.showErrorNeo("Unauthorized", "You are not allowed to delete staff accounts.");
            return;
        }
        User selected = requireSelectedUser();
        if (selected == null) {
            return;
        }

        boolean confirmed = AlertHelper.confirmNeo(
                "Delete Staff Account",
                "Delete user '" + selected.getUsername() + "' (" + selected.getName() + ")?");
        if (!confirmed) {
            return;
        }

        try {
            userService.deleteUser(selected.getId());
            loadUsers();
            AlertHelper.showInfoNeo("User Deleted",
                    "Staff account '" + selected.getUsername() + "' was deleted.");
        } catch (InvalidOperationException | RecordNotFoundException
                 | UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Delete Failed", exception.getMessage());
        }
    }

    private User requireSelectedUser() {
        User selected = userTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarningNeo("No User Selected", "Please select a user from the table.");
        }
        return selected;
    }

    private static User createUserModel(int id, String name, String phone,
                                        String email, String username, Role role) {
        return switch (role) {
            case ADMIN -> new Admin(id, name, phone, email, username);
            case RECEPTIONIST -> new Receptionist(id, name, phone, email, username);
        };
    }

    private static boolean containsIgnoreCase(String value, String lowerQuery) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }
}
