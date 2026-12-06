package hotel.gui;

import hotel.auth.AuthorizationService;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.exception.UnauthorizedException;
import hotel.model.ExtraService;
import hotel.model.FoodService;
import hotel.model.LaundryService;
import hotel.model.Reservation;
import hotel.model.ServiceOrder;
import hotel.model.enums.Permission;
import hotel.model.enums.ReservationStatus;
import hotel.service.ReservationService;
import hotel.service.ServiceOrderService;
import hotel.util.DateUtil;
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
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * JavaFX management view for extra service orders (Feature 10).
 */
public class ExtraServiceView extends VBox {

    private static final String ALL_TYPES = "All Types";

    private final ServiceOrderService serviceOrderService;
    private final ReservationService reservationService;

    private final ObservableList<ServiceOrder> masterOrders =
            FXCollections.observableArrayList();
    private final FilteredList<ServiceOrder> filteredOrders =
            new FilteredList<>(masterOrders, order -> true);

    private final ComboBox<Reservation> reservationCombo = new ComboBox<>();
    private final Label reservationInfoLabel = new Label("Select a reservation to view orders.");

    private final Label countBadge = new Label("0 Orders");
    private final Label foodTotalBadge = new Label("Food: $0.00");
    private final Label laundryTotalBadge = new Label("Laundry: $0.00");
    private final Label serviceTotalBadge = new Label("Service Total: $0.00");

    private final ComboBox<String> typeFilterCombo = new ComboBox<>();
    private final TextField searchField = new TextField();
    private final TableView<ServiceOrder> orderTable = new TableView<>();

    private final Button updateQtyButton = new Button("Update Quantity");
    private final Button removeButton = new Button("Remove Order");

    /**
     * Creates the extra services management view.
     *
     * @param serviceOrderService shared service order service
     * @param reservationService  shared reservation service
     */
    public ExtraServiceView(ServiceOrderService serviceOrderService,
                            ReservationService reservationService) {
        this.serviceOrderService = Objects.requireNonNull(
                serviceOrderService, "ServiceOrderService is required.");
        this.reservationService = Objects.requireNonNull(
                reservationService, "ReservationService is required.");

        getStyleClass().add("nb-screen");
        setSpacing(16);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        if (!AuthorizationService.hasPermission(Permission.MANAGE_SERVICE_ORDERS)) {
            getChildren().add(buildUnauthorizedCard());
            return;
        }

        getChildren().addAll(
                buildHeader(),
                buildReservationBar(),
                buildToolbar(),
                buildTableCard());
        VBox.setVgrow(orderTable.getParent(), Priority.ALWAYS);

        configureFilters();
        configureSelectionBindings();
        loadReservations();
    }

    private VBox buildUnauthorizedCard() {
        Label tag = new Label("ACCESS RESTRICTED");
        tag.getStyleClass().addAll("placeholder-tag", "nb-count-badge");

        Label title = new Label("Unauthorized Access");
        title.getStyleClass().addAll("placeholder-title", "nb-view-title");

        Label message = new Label(
                "You do not have permission to manage extra services (MANAGE_SERVICE_ORDERS required).");
        message.getStyleClass().addAll("placeholder-subtitle", "nb-view-subtitle");

        VBox card = new VBox(12, tag, title, message);
        card.getStyleClass().addAll("content-card", "nb-card");
        card.setMaxWidth(640);
        return card;
    }

    private HBox buildHeader() {
        Label title = new Label("Extra Services Management");
        title.getStyleClass().addAll("section-title", "nb-view-title");

        Label subtitle = new Label(
                "Add food and laundry service orders to reservations, adjust quantities, and track service charges.");
        subtitle.getStyleClass().addAll("app-subtitle", "nb-view-subtitle");
        subtitle.setWrapText(true);

        VBox titleBox = new VBox(4, title, subtitle);
        titleBox.setMinWidth(180);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        countBadge.getStyleClass().addAll("count-badge", "nb-count-badge");
        foodTotalBadge.getStyleClass().addAll("service-badge-food", "nb-badge-food");
        laundryTotalBadge.getStyleClass().addAll(
                "service-badge-laundry", "nb-badge-laundry");
        serviceTotalBadge.getStyleClass().addAll(
                "count-badge", "nb-badge-money", "nb-service-total");

        FlowPane summaryBox = new FlowPane(8, 8,
                countBadge, foodTotalBadge, laundryTotalBadge, serviceTotalBadge);
        summaryBox.setAlignment(Pos.CENTER_RIGHT);
        summaryBox.setPrefWrapLength(440);
        summaryBox.setMaxWidth(450);

        // The long page title and four summary badges need more room at 900x600.
        widthProperty().addListener((obs, oldWidth, newWidth) -> {
            boolean compact = newWidth.doubleValue() < 780;
            title.getStyleClass().remove("nb-title-compact");
            if (compact) {
                title.getStyleClass().add("nb-title-compact");
            }
            summaryBox.setPrefWrapLength(compact ? 260 : 440);
            summaryBox.setMaxWidth(compact ? 270 : 450);
        });

        HBox header = new HBox(12, titleBox, spacer, summaryBox);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private VBox buildReservationBar() {
        Label selectorLabel = new Label("Reservation:");
        selectorLabel.getStyleClass().addAll("form-label", "nb-label");

        reservationCombo.setPrefWidth(460);
        reservationCombo.getStyleClass().add("nb-combo");
        reservationCombo.setConverter(reservationConverter());
        reservationCombo.setOnAction(event -> loadOrdersForSelectedReservation());

        Button reloadReservationsButton = new Button("Reload Reservations");
        reloadReservationsButton.getStyleClass().addAll("secondary-button", "nb-btn");
        reloadReservationsButton.setOnAction(event -> loadReservations());

        FlowPane topRow = new FlowPane(10, 8,
                selectorLabel, reservationCombo, reloadReservationsButton);
        topRow.setAlignment(Pos.CENTER_LEFT);

        reservationInfoLabel.getStyleClass().addAll("app-note", "nb-info-line");
        reservationInfoLabel.setWrapText(true);

        VBox bar = new VBox(8, topRow, reservationInfoLabel);
        bar.getStyleClass().addAll("toolbar-bar", "nb-toolbar");
        return bar;
    }

    private FlowPane buildToolbar() {
        typeFilterCombo.getItems().setAll(
                ALL_TYPES, FoodService.TYPE, LaundryService.TYPE);
        typeFilterCombo.setValue(ALL_TYPES);
        typeFilterCombo.setPrefWidth(132);
        typeFilterCombo.getStyleClass().add("nb-combo");

        searchField.setPromptText("Search by order ID or item name...");
        searchField.setPrefWidth(240);
        searchField.getStyleClass().add("nb-field");

        Button refreshButton = new Button("Refresh");
        refreshButton.getStyleClass().addAll("secondary-button", "nb-btn");
        refreshButton.setOnAction(event -> loadOrdersForSelectedReservation());

        Button addButton = new Button("Add Service");
        addButton.getStyleClass().addAll("primary-button", "nb-btn", "nb-btn-primary");
        addButton.setOnAction(event -> openAddOrderDialog());

        updateQtyButton.getStyleClass().addAll("secondary-button", "nb-btn");
        updateQtyButton.setOnAction(event -> handleUpdateQuantity());

        removeButton.getStyleClass().addAll("danger-button", "nb-btn", "nb-btn-danger");
        removeButton.setOnAction(event -> handleRemoveOrder());

        FlowPane toolbar = new FlowPane(10, 8,
                typeFilterCombo, searchField, refreshButton,
                addButton, updateQtyButton, removeButton);
        toolbar.getStyleClass().addAll("toolbar-bar", "nb-toolbar");
        toolbar.setAlignment(Pos.CENTER_LEFT);
        return toolbar;
    }

    private VBox buildTableCard() {
        configureTableColumns();

        SortedList<ServiceOrder> sortedOrders = new SortedList<>(filteredOrders);
        sortedOrders.comparatorProperty().bind(orderTable.comparatorProperty());
        orderTable.setItems(sortedOrders);
        orderTable.getStyleClass().add("nb-table");
        orderTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        orderTable.setPlaceholder(new Label("No extra service orders for this reservation."));

        VBox card = new VBox(orderTable);
        card.getStyleClass().addAll("table-card", "nb-table-card");
        VBox.setVgrow(orderTable, Priority.ALWAYS);
        return card;
    }

    private void configureTableColumns() {
        TableColumn<ServiceOrder, Integer> idCol = new TableColumn<>("Order ID");
        idCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getId()));
        idCol.setMinWidth(80);
        idCol.setMaxWidth(100);

        TableColumn<ServiceOrder, Integer> resCol = new TableColumn<>("Reservation ID");
        resCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getReservationId()));
        resCol.setMinWidth(105);
        resCol.setMaxWidth(125);

        TableColumn<ServiceOrder, String> typeCol = new TableColumn<>("Service Type");
        typeCol.setCellValueFactory(
                cell -> new ReadOnlyStringWrapper(cell.getValue().getServiceType()));
        typeCol.setMinWidth(110);
        typeCol.setMaxWidth(140);
        typeCol.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String type, boolean empty) {
                super.updateItem(type, empty);
                if (empty || type == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label pill = new Label(type);
                pill.getStyleClass().addAll(
                        FoodService.TYPE.equals(type)
                                ? "service-badge-food"
                                : "service-badge-laundry",
                        FoodService.TYPE.equals(type)
                                ? "nb-badge-food"
                                : "nb-badge-laundry");
                setGraphic(pill);
                setText(null);
            }
        });

        TableColumn<ServiceOrder, String> itemCol = new TableColumn<>("Item Name");
        itemCol.setCellValueFactory(
                cell -> new ReadOnlyStringWrapper(cell.getValue().getItemName()));

        TableColumn<ServiceOrder, Integer> qtyCol = new TableColumn<>("Quantity");
        qtyCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getQuantity()));
        qtyCol.setMinWidth(80);
        qtyCol.setMaxWidth(100);

        TableColumn<ServiceOrder, Double> chargeCol = new TableColumn<>("Total Charge");
        chargeCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getCharge()));
        chargeCol.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Double charge, boolean empty) {
                super.updateItem(charge, empty);
                setText(empty || charge == null ? null : String.format("$%.2f", charge));
            }
        });

        orderTable.getColumns().setAll(
                List.of(idCol, resCol, typeCol, itemCol, qtyCol, chargeCol));
    }

    private void configureFilters() {
        typeFilterCombo.valueProperty().addListener((obs, o, n) -> applyFilterPredicate());
        searchField.textProperty().addListener((obs, o, n) -> applyFilterPredicate());
    }

    private void applyFilterPredicate() {
        String selectedType = typeFilterCombo.getValue();
        String query = searchField.getText() == null
                ? ""
                : searchField.getText().trim().toLowerCase(Locale.ROOT);

        filteredOrders.setPredicate(order -> {
            if (selectedType != null && !ALL_TYPES.equals(selectedType)
                    && !selectedType.equals(order.getServiceType())) {
                return false;
            }
            if (!query.isEmpty()) {
                return String.valueOf(order.getId()).contains(query)
                        || order.getItemName().toLowerCase(Locale.ROOT).contains(query);
            }
            return true;
        });
    }

    private void configureSelectionBindings() {
        updateQtyButton.setDisable(true);
        removeButton.setDisable(true);
        orderTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldOrder, newOrder) -> updateActionButtons());
        reservationCombo.valueProperty().addListener(
                (obs, oldReservation, newReservation) -> updateActionButtons());
    }

    private void updateActionButtons() {
        boolean activeReservation = isActive(reservationCombo.getValue());
        boolean noOrderSelected = orderTable.getSelectionModel().getSelectedItem() == null;
        updateQtyButton.setDisable(!activeReservation || noOrderSelected);
        removeButton.setDisable(!activeReservation || noOrderSelected);
    }

    private static boolean isActive(Reservation reservation) {
        return reservation != null
                && (reservation.getStatus() == ReservationStatus.CONFIRMED
                        || reservation.getStatus() == ReservationStatus.CHECKED_IN);
    }

    private void loadReservations() {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_SERVICE_ORDERS)) {
            return;
        }
        try {
            Reservation previous = reservationCombo.getValue();
            List<Reservation> reservations = reservationService.getAllReservations();
            reservationCombo.getItems().setAll(reservations);

            if (reservations.isEmpty()) {
                reservationCombo.setValue(null);
                masterOrders.clear();
                reservationInfoLabel.setText("No reservations found.");
                resetSummaryBadges();
                return;
            }

            if (previous != null) {
                reservations.stream()
                        .filter(r -> r.getId() == previous.getId())
                        .findFirst()
                        .ifPresentOrElse(
                                reservationCombo::setValue,
                                () -> reservationCombo.setValue(reservations.get(0)));
            } else {
                reservationCombo.setValue(reservations.get(0));
            }
            loadOrdersForSelectedReservation();
        } catch (UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Load Failed", exception.getMessage());
        }
    }

    private void loadOrdersForSelectedReservation() {
        Reservation selected = reservationCombo.getValue();
        if (selected == null) {
            masterOrders.clear();
            reservationInfoLabel.setText("Select a reservation to view orders.");
            resetSummaryBadges();
            updateActionButtons();
            return;
        }

        String info = String.format(
                "Reservation #%d | Customer: %s | Room #%d | Stay: %s to %s | Status: %s",
                selected.getId(),
                selected.getCustomer().getName(),
                selected.getRoomNumber(),
                DateUtil.formatDate(selected.getCheckIn()),
                DateUtil.formatDate(selected.getCheckOut()),
                selected.getStatus());
        if (!isActive(selected)) {
            info += " | Read-only: service orders cannot be changed for this status.";
        }
        reservationInfoLabel.setText(info);

        try {
            List<ServiceOrder> orders = serviceOrderService.getOrdersByReservation(selected.getId());
            double serviceTotal = serviceOrderService.calculateServiceTotal(selected.getId());

            masterOrders.setAll(orders);
            updateSummaryBadges(orders, serviceTotal);
        } catch (RecordNotFoundException | UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Load Orders Failed", exception.getMessage());
        }
        updateActionButtons();
    }

    private void updateSummaryBadges(List<ServiceOrder> orders, double serviceTotal) {
        double foodTotal = orders.stream()
                .filter(o -> FoodService.TYPE.equals(o.getServiceType()))
                .mapToDouble(ServiceOrder::getCharge)
                .sum();
        double laundryTotal = orders.stream()
                .filter(o -> LaundryService.TYPE.equals(o.getServiceType()))
                .mapToDouble(ServiceOrder::getCharge)
                .sum();

        countBadge.setText(orders.size() + (orders.size() == 1 ? " Order" : " Orders"));
        foodTotalBadge.setText(String.format("Food: $%.2f", foodTotal));
        laundryTotalBadge.setText(String.format("Laundry: $%.2f", laundryTotal));
        serviceTotalBadge.setText(String.format("Service Total: $%.2f", serviceTotal));
    }

    private void resetSummaryBadges() {
        countBadge.setText("0 Orders");
        foodTotalBadge.setText("Food: $0.00");
        laundryTotalBadge.setText("Laundry: $0.00");
        serviceTotalBadge.setText("Service Total: $0.00");
    }

    private void openAddOrderDialog() {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_SERVICE_ORDERS)) {
            AlertHelper.showErrorNeo("Unauthorized", "You are not allowed to add service orders.");
            return;
        }

        List<Reservation> reservations;
        try {
            reservations = reservationService.getAllReservations().stream()
                    .filter(ExtraServiceView::isActive)
                    .toList();
        } catch (UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Load Failed", exception.getMessage());
            return;
        }
        if (reservations.isEmpty()) {
            AlertHelper.showWarningNeo(
                    "No Active Reservations",
                    "Service orders can only be added to confirmed or checked-in reservations.");
            return;
        }

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Add Extra Service Order");
        dialog.setHeaderText("Attach a food or laundry order to a reservation");

        ButtonType addButtonType = new ButtonType("Add Order", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(addButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(16));

        ComboBox<Reservation> dialogReservationCombo = new ComboBox<>(
                FXCollections.observableArrayList(reservations));
        dialogReservationCombo.setPrefWidth(320);
        dialogReservationCombo.setConverter(reservationConverter());
        Reservation previous = reservationCombo.getValue();
        reservations.stream()
                .filter(r -> previous != null && r.getId() == previous.getId())
                .findFirst()
                .ifPresentOrElse(
                        dialogReservationCombo::setValue,
                        () -> dialogReservationCombo.setValue(reservations.get(0)));

        ComboBox<String> serviceTypeCombo = new ComboBox<>(
                FXCollections.observableArrayList(FoodService.TYPE, LaundryService.TYPE));
        serviceTypeCombo.setValue(FoodService.TYPE);
        serviceTypeCombo.setMaxWidth(Double.MAX_VALUE);

        TextField itemNameField = new TextField();
        itemNameField.setPromptText("e.g. Breakfast or Shirt Pressing");

        TextField unitPriceField = new TextField();
        unitPriceField.setPromptText("e.g. 12.50");

        TextField quantityField = new TextField("1");
        quantityField.setPromptText("Positive integer");

        Label previewLabel = new Label("$0.00");
        previewLabel.getStyleClass().addAll("form-label", "nb-charge-preview");

        Runnable updatePreview = () -> {
            try {
                double unitPrice = Double.parseDouble(unitPriceField.getText().trim());
                int quantity = Integer.parseInt(quantityField.getText().trim());
                Validator.requireNonNegative(unitPrice, "Unit price");
                Validator.requirePositive(quantity, "Quantity");
                ExtraService model = createExtraService(serviceTypeCombo.getValue(), unitPrice);
                previewLabel.setText(String.format("$%.2f", model.calculateCharge(quantity)));
            } catch (RuntimeException exception) {
                previewLabel.setText("-");
            }
        };

        serviceTypeCombo.valueProperty().addListener((obs, o, n) -> updatePreview.run());
        unitPriceField.textProperty().addListener((obs, o, n) -> updatePreview.run());
        quantityField.textProperty().addListener((obs, o, n) -> updatePreview.run());

        int row = 0;
        grid.add(new Label("Reservation:"), 0, row);
        grid.add(dialogReservationCombo, 1, row++);
        grid.add(new Label("Service Type:"), 0, row);
        grid.add(serviceTypeCombo, 1, row++);
        grid.add(new Label("Item Name:"), 0, row);
        grid.add(itemNameField, 1, row++);
        grid.add(new Label("Unit Price ($):"), 0, row);
        grid.add(unitPriceField, 1, row++);
        grid.add(new Label("Quantity:"), 0, row);
        grid.add(quantityField, 1, row++);
        grid.add(new Label("Estimated Charge:"), 0, row);
        grid.add(previewLabel, 1, row);

        dialog.getDialogPane().setContent(grid);
        AlertHelper.applyNeoBrutalist(dialog.getDialogPane());

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(addButtonType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                Reservation targetReservation = dialogReservationCombo.getValue();
                Validator.requireNotNull(targetReservation, "Reservation");

                String serviceType = serviceTypeCombo.getValue();
                String itemName = Validator.requireNonBlank(itemNameField.getText(), "Item name");
                double unitPrice = parseDoubleField(unitPriceField.getText(), "Unit price");
                int quantity = parseIntField(quantityField.getText(), "Quantity");

                ExtraService extraService = createExtraService(serviceType, unitPrice);
                serviceOrderService.addOrder(
                        targetReservation.getId(), extraService, itemName, quantity);

                reservationCombo.getItems().stream()
                        .filter(r -> r.getId() == targetReservation.getId())
                        .findFirst()
                        .ifPresent(reservationCombo::setValue);
                loadOrdersForSelectedReservation();

                AlertHelper.showInfoNeo("Service Order Added",
                        String.format("Added %s (%d x %s) to reservation #%d.",
                                serviceType, quantity, itemName, targetReservation.getId()));
            } catch (InvalidInputException | RecordNotFoundException
                     | InvalidOperationException | UnauthorizedException
                     | StorageException exception) {
                AlertHelper.showErrorNeo("Add Order Failed", exception.getMessage());
                event.consume();
            }
        });

        dialog.showAndWait();
    }

    private void handleUpdateQuantity() {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_SERVICE_ORDERS)) {
            AlertHelper.showErrorNeo("Unauthorized", "You are not allowed to update service orders.");
            return;
        }
        ServiceOrder selected = orderTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarningNeo("No Order Selected", "Please select a service order first.");
            return;
        }
        if (!isActive(reservationCombo.getValue())) {
            AlertHelper.showWarningNeo(
                    "Read-Only Reservation",
                    "Service orders cannot be changed for a cancelled or checked-out reservation.");
            return;
        }

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Update Order Quantity");
        dialog.setHeaderText(String.format(
                "Order #%d: %s (%s)",
                selected.getId(), selected.getItemName(), selected.getServiceType()));

        ButtonType saveButtonType = new ButtonType("Update Quantity", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(16));

        TextField qtyField = new TextField(String.valueOf(selected.getQuantity()));
        qtyField.setPrefWidth(180);

        grid.add(new Label("Current Charge:"), 0, 0);
        grid.add(new Label(String.format("$%.2f", selected.getCharge())), 1, 0);
        grid.add(new Label("New Quantity:"), 0, 1);
        grid.add(qtyField, 1, 1);

        dialog.getDialogPane().setContent(grid);
        AlertHelper.applyNeoBrutalist(dialog.getDialogPane());

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveButtonType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                int newQuantity = parseIntField(qtyField.getText(), "Quantity");
                serviceOrderService.updateQuantity(selected.getId(), newQuantity);
                loadOrdersForSelectedReservation();
                AlertHelper.showInfoNeo("Quantity Updated",
                        "Order #" + selected.getId() + " quantity updated to " + newQuantity + ".");
            } catch (InvalidInputException | RecordNotFoundException
                     | InvalidOperationException | UnauthorizedException
                     | StorageException exception) {
                AlertHelper.showErrorNeo("Update Failed", exception.getMessage());
                event.consume();
            }
        });

        dialog.showAndWait();
    }

    private void handleRemoveOrder() {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_SERVICE_ORDERS)) {
            AlertHelper.showErrorNeo("Unauthorized", "You are not allowed to remove service orders.");
            return;
        }
        ServiceOrder selected = orderTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarningNeo("No Order Selected", "Please select a service order first.");
            return;
        }
        if (!isActive(reservationCombo.getValue())) {
            AlertHelper.showWarningNeo(
                    "Read-Only Reservation",
                    "Service orders cannot be changed for a cancelled or checked-out reservation.");
            return;
        }

        String message = String.format(
                "Remove this service order?%n%nItem: %s%nType: %s%nQuantity: %d%nCharge: $%.2f",
                selected.getItemName(),
                selected.getServiceType(),
                selected.getQuantity(),
                selected.getCharge());

        if (!AlertHelper.confirmNeo("Remove Service Order", message)) {
            return;
        }

        try {
            serviceOrderService.removeOrder(selected.getId());
            loadOrdersForSelectedReservation();
            AlertHelper.showInfoNeo("Order Removed",
                    "Removed '" + selected.getItemName() + "' from reservation #"
                            + selected.getReservationId() + ".");
        } catch (RecordNotFoundException | InvalidOperationException
                 | UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Remove Failed", exception.getMessage());
        }
    }

    private static ExtraService createExtraService(String serviceType, double unitPrice) {
        return switch (serviceType) {
            case FoodService.TYPE -> new FoodService(unitPrice);
            case LaundryService.TYPE -> new LaundryService(unitPrice);
            default -> throw new InvalidInputException("Service type must be FOOD or LAUNDRY.");
        };
    }

    private static StringConverter<Reservation> reservationConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(Reservation reservation) {
                if (reservation == null) {
                    return "";
                }
                return String.format(
                        "#%d - %s | Room #%d | %s to %s | %s",
                        reservation.getId(),
                        reservation.getCustomer().getName(),
                        reservation.getRoomNumber(),
                        DateUtil.formatDate(reservation.getCheckIn()),
                        DateUtil.formatDate(reservation.getCheckOut()),
                        reservation.getStatus());
            }

            @Override
            public Reservation fromString(String string) {
                return null;
            }
        };
    }

    private static int parseIntField(String text, String fieldName) {
        String trimmed = Validator.requireNonBlank(text, fieldName);
        try {
            return Integer.parseInt(trimmed);
        } catch (NumberFormatException exception) {
            throw new InvalidInputException(fieldName + " must be a whole number.");
        }
    }

    private static double parseDoubleField(String text, String fieldName) {
        String trimmed = Validator.requireNonBlank(text, fieldName);
        try {
            return Double.parseDouble(trimmed);
        } catch (NumberFormatException exception) {
            throw new InvalidInputException(fieldName + " must be a valid number.");
        }
    }
}
