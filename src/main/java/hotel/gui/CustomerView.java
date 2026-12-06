package hotel.gui;

import hotel.auth.AuthorizationService;
import hotel.exception.DuplicateRecordException;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.exception.UnauthorizedException;
import hotel.model.Customer;
import hotel.model.enums.Permission;
import hotel.service.CustomerService;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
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
import java.util.Objects;

/**
 * JavaFX management view for hotel guests (Feature 04).
 */
public class CustomerView extends VBox {

    private final CustomerService customerService;
    private final ObservableList<Customer> customers = FXCollections.observableArrayList();

    private final Label countBadge = new Label("0 Customers");
    private final TextField searchField = new TextField();
    private final TableView<Customer> customerTable = new TableView<>();

    private final Button editButton = new Button("Edit Customer");
    private final Button deleteButton = new Button("Delete Customer");

    /**
     * Creates the customer management view.
     *
     * @param customerService shared customer service
     */
    public CustomerView(CustomerService customerService) {
        this.customerService = Objects.requireNonNull(
                customerService, "CustomerService is required.");

        setSpacing(16);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        if (!AuthorizationService.hasPermission(Permission.MANAGE_CUSTOMERS)) {
            getChildren().add(buildUnauthorizedCard());
            return;
        }

        getChildren().addAll(buildHeader(), buildToolbar(), buildTableCard());
        VBox.setVgrow(customerTable.getParent(), Priority.ALWAYS);

        configureSearch();
        configureSelectionBindings();
        loadCustomers();
    }

    private VBox buildUnauthorizedCard() {
        Label tag = new Label("ACCESS RESTRICTED");
        tag.getStyleClass().add("placeholder-tag");

        Label title = new Label("Unauthorized Access");
        title.getStyleClass().add("placeholder-title");

        Label message = new Label(
                "You do not have permission to manage customers (MANAGE_CUSTOMERS required).");
        message.getStyleClass().add("placeholder-subtitle");

        VBox card = new VBox(12, tag, title, message);
        card.getStyleClass().add("content-card");
        card.setMaxWidth(640);
        return card;
    }

    private HBox buildHeader() {
        Label title = new Label("Customer Management");
        title.getStyleClass().add("section-title");

        Label subtitle = new Label(
                "Register guests, search by name, phone, or national ID, and maintain guest records.");
        subtitle.getStyleClass().add("app-subtitle");

        VBox titleBox = new VBox(4, title, subtitle);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        countBadge.getStyleClass().add("count-badge");

        HBox header = new HBox(12, titleBox, spacer, countBadge);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private HBox buildToolbar() {
        searchField.setPromptText("Search by name, phone, or national ID...");
        searchField.setPrefWidth(280);
        HBox.setHgrow(searchField, Priority.SOMETIMES);

        Button refreshButton = new Button("Refresh");
        refreshButton.getStyleClass().add("secondary-button");
        refreshButton.setOnAction(event -> {
            searchField.clear();
            loadCustomers();
        });

        Button addButton = new Button("Add Customer");
        addButton.getStyleClass().add("primary-button");
        addButton.setOnAction(event -> openCustomerDialog(null));

        editButton.getStyleClass().add("secondary-button");
        editButton.setOnAction(event -> {
            Customer selected = requireSelectedCustomer();
            if (selected != null) {
                openCustomerDialog(selected);
            }
        });

        deleteButton.getStyleClass().add("danger-button");
        deleteButton.setOnAction(event -> handleDelete());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox toolbar = new HBox(10,
                searchField, refreshButton, spacer,
                addButton, editButton, deleteButton);
        toolbar.getStyleClass().add("toolbar-bar");
        toolbar.setAlignment(Pos.CENTER_LEFT);
        return toolbar;
    }

    private VBox buildTableCard() {
        configureTableColumns();

        customerTable.setItems(customers);
        customerTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        customerTable.setPlaceholder(new Label("No customers found."));
        customerTable.setRowFactory(table -> {
            TableRow<Customer> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    openCustomerDialog(row.getItem());
                }
            });
            return row;
        });

        VBox card = new VBox(customerTable);
        card.getStyleClass().add("table-card");
        VBox.setVgrow(customerTable, Priority.ALWAYS);
        return card;
    }

    private void configureTableColumns() {
        TableColumn<Customer, Integer> idCol = new TableColumn<>("Customer ID");
        idCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getId()));
        idCol.setMinWidth(85);
        idCol.setMaxWidth(110);

        TableColumn<Customer, String> nameCol = new TableColumn<>("Full Name");
        nameCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getName()));

        TableColumn<Customer, String> phoneCol = new TableColumn<>("Phone");
        phoneCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getPhone()));

        TableColumn<Customer, String> emailCol = new TableColumn<>("Email");
        emailCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getEmail()));

        TableColumn<Customer, String> nationalIdCol = new TableColumn<>("National ID");
        nationalIdCol.setCellValueFactory(
                cell -> new ReadOnlyStringWrapper(cell.getValue().getNationalId()));

        TableColumn<Customer, String> addressCol = new TableColumn<>("Address");
        addressCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().getAddress() != null ? cell.getValue().getAddress() : ""));

        customerTable.getColumns().setAll(
                List.of(idCol, nameCol, phoneCol, emailCol, nationalIdCol, addressCol));
    }

    private void configureSearch() {
        searchField.textProperty().addListener((obs, oldText, newText) -> runSearch(newText));
    }

    private void configureSelectionBindings() {
        var noSelection = customerTable.getSelectionModel().selectedItemProperty().isNull();
        editButton.disableProperty().bind(noSelection);
        deleteButton.disableProperty().bind(noSelection);
    }

    private void loadCustomers() {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_CUSTOMERS)) {
            AlertHelper.showError("Unauthorized", "You are not allowed to view customers.");
            return;
        }
        try {
            List<Customer> all = customerService.getAllCustomers();
            customers.setAll(all);
            updateCountBadge(all.size(), all.size());
        } catch (UnauthorizedException | StorageException exception) {
            AlertHelper.showError("Load Failed", exception.getMessage());
        }
    }

    private void runSearch(String query) {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_CUSTOMERS)) {
            return;
        }
        try {
            List<Customer> all = customerService.getAllCustomers();
            List<Customer> matches = (query == null || query.isBlank())
                    ? all
                    : customerService.search(query);
            customers.setAll(matches);
            updateCountBadge(matches.size(), all.size());
        } catch (UnauthorizedException | StorageException exception) {
            AlertHelper.showError("Search Failed", exception.getMessage());
        }
    }

    private void updateCountBadge(int visible, int total) {
        if (visible == total) {
            countBadge.setText(total + (total == 1 ? " Customer" : " Customers"));
        } else {
            countBadge.setText(visible + " of " + total + " Customers");
        }
    }

    private void openCustomerDialog(Customer existingCustomer) {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_CUSTOMERS)) {
            AlertHelper.showError("Unauthorized", "You are not allowed to manage customers.");
            return;
        }

        boolean isEdit = existingCustomer != null;
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle(isEdit ? "Edit Customer" : "Add Customer");
        dialog.setHeaderText(isEdit
                ? "Update details for customer #" + existingCustomer.getId()
                : "Register a new hotel guest");

        ButtonType saveButtonType = new ButtonType(
                isEdit ? "Save Changes" : "Add Customer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(16));

        TextField nameField = new TextField(isEdit ? existingCustomer.getName() : "");
        nameField.setPromptText("Full name");
        nameField.setPrefWidth(260);

        TextField phoneField = new TextField(isEdit ? existingCustomer.getPhone() : "");
        phoneField.setPromptText("7-15 digits (optional +)");

        TextField emailField = new TextField(isEdit ? existingCustomer.getEmail() : "");
        emailField.setPromptText("guest@example.com");

        TextField nationalIdField = new TextField(isEdit ? existingCustomer.getNationalId() : "");
        nationalIdField.setPromptText("5-30 letters, digits, or hyphens");

        TextField addressField = new TextField(
                isEdit && existingCustomer.getAddress() != null
                        ? existingCustomer.getAddress()
                        : "");
        addressField.setPromptText("City or street address (optional)");

        int row = 0;
        grid.add(new Label("Full Name:"), 0, row);
        grid.add(nameField, 1, row++);

        grid.add(new Label("Phone:"), 0, row);
        grid.add(phoneField, 1, row++);

        grid.add(new Label("Email:"), 0, row);
        grid.add(emailField, 1, row++);

        grid.add(new Label("National ID:"), 0, row);
        grid.add(nationalIdField, 1, row++);

        grid.add(new Label("Address:"), 0, row);
        grid.add(addressField, 1, row);

        dialog.getDialogPane().setContent(grid);

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveButtonType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                int id = isEdit ? existingCustomer.getId() : 0;
                Customer model = new Customer(
                        id,
                        nameField.getText(),
                        phoneField.getText(),
                        emailField.getText(),
                        nationalIdField.getText(),
                        addressField.getText());

                if (isEdit) {
                    customerService.updateCustomer(model);
                    runSearch(searchField.getText());
                    AlertHelper.showInfo("Customer Updated",
                            "Customer '" + model.getName() + "' was updated.");
                } else {
                    customerService.addCustomer(model);
                    runSearch(searchField.getText());
                    AlertHelper.showInfo("Customer Added",
                            "Customer '" + model.getName() + "' was registered.");
                }
            } catch (InvalidInputException | DuplicateRecordException
                     | RecordNotFoundException | UnauthorizedException
                     | StorageException exception) {
                AlertHelper.showError(
                        isEdit ? "Update Failed" : "Registration Failed",
                        exception.getMessage());
                event.consume();
            }
        });

        dialog.showAndWait();
    }

    private void handleDelete() {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_CUSTOMERS)) {
            AlertHelper.showError("Unauthorized", "You are not allowed to delete customers.");
            return;
        }
        Customer selected = requireSelectedCustomer();
        if (selected == null) {
            return;
        }

        boolean confirmed = AlertHelper.confirm(
                "Delete Customer",
                "Delete customer #" + selected.getId() + " (" + selected.getName() + ")?");
        if (!confirmed) {
            return;
        }

        try {
            customerService.deleteCustomer(selected.getId());
            runSearch(searchField.getText());
            AlertHelper.showInfo("Customer Deleted",
                    "Customer '" + selected.getName() + "' was deleted.");
        } catch (InvalidOperationException | RecordNotFoundException
                 | UnauthorizedException | StorageException exception) {
            AlertHelper.showError("Delete Failed", exception.getMessage());
        }
    }

    private Customer requireSelectedCustomer() {
        Customer selected = customerTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("No Customer Selected", "Please select a customer from the table.");
        }
        return selected;
    }
}
