package hotel.gui;

import hotel.auth.AuthorizationService;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.RoomNotAvailableException;
import hotel.exception.StorageException;
import hotel.exception.UnauthorizedException;
import hotel.model.Customer;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.enums.Permission;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.RoomStatus;
import hotel.service.CustomerService;
import hotel.service.ReservationService;
import hotel.service.RoomService;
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
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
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
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * JavaFX management view for hotel reservations (Feature 06).
 */
public class ReservationView extends VBox {

    private static final String ALL_STATUSES = "All Statuses";

    private final ReservationService reservationService;
    private final CustomerService customerService;
    private final RoomService roomService;

    private final ObservableList<Reservation> masterReservations =
            FXCollections.observableArrayList();
    private final FilteredList<Reservation> filteredReservations =
            new FilteredList<>(masterReservations, reservation -> true);

    private final Label totalBadge = new Label("Total: 0");
    private final Label confirmedBadge = new Label("Confirmed: 0");
    private final Label checkedInBadge = new Label("Checked In: 0");
    private final Label cancelledBadge = new Label("Cancelled: 0");

    private final TextField searchField = new TextField();
    private final ComboBox<String> statusFilterCombo = new ComboBox<>();
    private final DatePicker checkInFromPicker = new DatePicker();
    private final DatePicker checkInToPicker = new DatePicker();
    private final DatePicker checkOutFromPicker = new DatePicker();
    private final DatePicker checkOutToPicker = new DatePicker();

    private final TableView<Reservation> reservationTable = new TableView<>();

    /**
     * Creates the reservation management view.
     *
     * @param reservationService shared reservation service
     * @param customerService    shared customer service
     * @param roomService        shared room service
     */
    public ReservationView(ReservationService reservationService,
                           CustomerService customerService,
                           RoomService roomService) {
        this.reservationService = Objects.requireNonNull(
                reservationService, "ReservationService is required.");
        this.customerService = Objects.requireNonNull(
                customerService, "CustomerService is required.");
        this.roomService = Objects.requireNonNull(
                roomService, "RoomService is required.");

        setSpacing(14);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        if (!AuthorizationService.hasPermission(Permission.MANAGE_RESERVATIONS)) {
            getChildren().add(buildUnauthorizedCard());
            return;
        }

        getChildren().addAll(
                buildHeader(),
                buildToolbar(),
                buildDateFilterBar(),
                buildTableCard());
        VBox.setVgrow(reservationTable.getParent(), Priority.ALWAYS);

        configureFilters();
        loadReservations();
    }

    private VBox buildUnauthorizedCard() {
        Label tag = new Label("ACCESS RESTRICTED");
        tag.getStyleClass().add("placeholder-tag");

        Label title = new Label("Unauthorized Access");
        title.getStyleClass().add("placeholder-title");

        Label message = new Label(
                "You do not have permission to manage reservations (MANAGE_RESERVATIONS required).");
        message.getStyleClass().add("placeholder-subtitle");

        VBox card = new VBox(12, tag, title, message);
        card.getStyleClass().add("content-card");
        card.setMaxWidth(640);
        return card;
    }

    private HBox buildHeader() {
        Label title = new Label("Reservation Management");
        title.getStyleClass().add("section-title");

        Label subtitle = new Label(
                "Create bookings, inspect stay details, update dates or rooms, and cancel confirmed reservations.");
        subtitle.getStyleClass().add("app-subtitle");

        VBox titleBox = new VBox(4, title, subtitle);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        totalBadge.getStyleClass().add("count-badge");
        confirmedBadge.getStyleClass().add("res-badge-confirmed");
        checkedInBadge.getStyleClass().add("res-badge-checked-in");
        cancelledBadge.getStyleClass().add("res-badge-cancelled");

        HBox statsBox = new HBox(8, totalBadge, confirmedBadge, checkedInBadge, cancelledBadge);
        statsBox.setAlignment(Pos.CENTER_RIGHT);

        HBox header = new HBox(12, titleBox, spacer, statsBox);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private HBox buildToolbar() {
        searchField.setPromptText("Search ID, customer name/ID, or room #...");
        searchField.setPrefWidth(270);
        HBox.setHgrow(searchField, Priority.SOMETIMES);

        statusFilterCombo.getItems().setAll(
                ALL_STATUSES,
                ReservationStatus.CONFIRMED.name(),
                ReservationStatus.CHECKED_IN.name(),
                ReservationStatus.CHECKED_OUT.name(),
                ReservationStatus.CANCELLED.name());
        statusFilterCombo.setValue(ALL_STATUSES);

        Button refreshButton = new Button("Refresh");
        refreshButton.getStyleClass().add("secondary-button");
        refreshButton.setOnAction(event -> loadReservations());

        Button newButton = new Button("New Reservation");
        newButton.getStyleClass().add("primary-button");
        newButton.setOnAction(event -> openReservationDialog(null));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox toolbar = new HBox(10,
                searchField, statusFilterCombo, refreshButton, spacer, newButton);
        toolbar.getStyleClass().add("toolbar-bar");
        toolbar.setAlignment(Pos.CENTER_LEFT);
        return toolbar;
    }

    private HBox buildDateFilterBar() {
        Label checkInLabel = new Label("Check-in:");
        checkInLabel.getStyleClass().add("form-label");

        checkInFromPicker.setPromptText("From");
        checkInFromPicker.setPrefWidth(130);
        checkInToPicker.setPromptText("To");
        checkInToPicker.setPrefWidth(130);

        Label checkOutLabel = new Label("Check-out:");
        checkOutLabel.getStyleClass().add("form-label");

        checkOutFromPicker.setPromptText("From");
        checkOutFromPicker.setPrefWidth(130);
        checkOutToPicker.setPromptText("To");
        checkOutToPicker.setPrefWidth(130);

        Button clearFiltersButton = new Button("Clear Filters");
        clearFiltersButton.getStyleClass().add("secondary-button");
        clearFiltersButton.setOnAction(event -> {
            searchField.clear();
            statusFilterCombo.setValue(ALL_STATUSES);
            checkInFromPicker.setValue(null);
            checkInToPicker.setValue(null);
            checkOutFromPicker.setValue(null);
            checkOutToPicker.setValue(null);
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox bar = new HBox(8,
                checkInLabel, checkInFromPicker, checkInToPicker,
                checkOutLabel, checkOutFromPicker, checkOutToPicker,
                spacer, clearFiltersButton);
        bar.getStyleClass().add("toolbar-bar");
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    private VBox buildTableCard() {
        configureTableColumns();

        SortedList<Reservation> sortedReservations = new SortedList<>(filteredReservations);
        sortedReservations.comparatorProperty().bind(reservationTable.comparatorProperty());
        reservationTable.setItems(sortedReservations);
        reservationTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        reservationTable.setPlaceholder(new Label("No reservations match the current filters."));
        reservationTable.setRowFactory(table -> {
            TableRow<Reservation> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    openDetailsDialog(row.getItem());
                }
            });
            return row;
        });

        VBox card = new VBox(reservationTable);
        card.getStyleClass().add("table-card");
        VBox.setVgrow(reservationTable, Priority.ALWAYS);
        return card;
    }

    private void configureTableColumns() {
        TableColumn<Reservation, Integer> idCol = new TableColumn<>("Reservation ID");
        idCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getId()));
        idCol.setMinWidth(95);
        idCol.setMaxWidth(115);

        TableColumn<Reservation, String> customerCol = new TableColumn<>("Customer Name");
        customerCol.setCellValueFactory(
                cell -> new ReadOnlyStringWrapper(cell.getValue().getCustomer().getName()));

        TableColumn<Reservation, Integer> roomCol = new TableColumn<>("Room #");
        roomCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getRoomNumber()));
        roomCol.setMinWidth(70);
        roomCol.setMaxWidth(85);

        TableColumn<Reservation, String> roomTypeCol = new TableColumn<>("Room Type");
        roomTypeCol.setCellValueFactory(
                cell -> new ReadOnlyStringWrapper(cell.getValue().getRoom().getType().name()));

        TableColumn<Reservation, LocalDate> checkInCol = new TableColumn<>("Check-in");
        checkInCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getCheckIn()));

        TableColumn<Reservation, LocalDate> checkOutCol = new TableColumn<>("Check-out");
        checkOutCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getCheckOut()));

        TableColumn<Reservation, Integer> nightsCol = new TableColumn<>("Nights");
        nightsCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getNights()));
        nightsCol.setMinWidth(60);
        nightsCol.setMaxWidth(75);

        TableColumn<Reservation, Double> chargeCol = new TableColumn<>("Room Charge");
        chargeCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getTotalPrice()));
        chargeCol.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Double price, boolean empty) {
                super.updateItem(price, empty);
                setText(empty || price == null ? null : String.format("$%.2f", price));
            }
        });

        TableColumn<Reservation, ReservationStatus> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getStatus()));
        statusCol.setMinWidth(115);
        statusCol.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(ReservationStatus status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label pill = new Label(status.name());
                pill.getStyleClass().add(statusBadgeStyle(status));
                setGraphic(pill);
                setText(null);
            }
        });

        TableColumn<Reservation, Void> actionsCol = new TableColumn<>("Actions");
        actionsCol.setSortable(false);
        actionsCol.setMinWidth(205);
        actionsCol.setCellFactory(column -> new TableCell<>() {
            private final Button detailsBtn = new Button("Details");
            private final Button editBtn = new Button("Edit");
            private final Button cancelBtn = new Button("Cancel");
            private final HBox box = new HBox(6, detailsBtn, editBtn, cancelBtn);

            {
                detailsBtn.getStyleClass().add("table-action-button");
                editBtn.getStyleClass().add("table-action-button");
                cancelBtn.getStyleClass().add("table-action-danger");
                box.setAlignment(Pos.CENTER_LEFT);

                detailsBtn.setOnAction(event -> {
                    Reservation item = getTableView().getItems().get(getIndex());
                    openDetailsDialog(item);
                });
                editBtn.setOnAction(event -> {
                    Reservation item = getTableView().getItems().get(getIndex());
                    openReservationDialog(item);
                });
                cancelBtn.setOnAction(event -> {
                    Reservation item = getTableView().getItems().get(getIndex());
                    handleCancel(item);
                });
            }

            @Override
            protected void updateItem(Void unused, boolean empty) {
                super.updateItem(unused, empty);
                if (empty) {
                    setGraphic(null);
                    return;
                }
                Reservation item = getTableView().getItems().get(getIndex());
                ReservationStatus status = item.getStatus();
                editBtn.setDisable(status == ReservationStatus.CANCELLED
                        || status == ReservationStatus.CHECKED_OUT);
                cancelBtn.setDisable(status != ReservationStatus.CONFIRMED);
                setGraphic(box);
            }
        });

        reservationTable.getColumns().setAll(List.of(
                idCol, customerCol, roomCol, roomTypeCol,
                checkInCol, checkOutCol, nightsCol, chargeCol,
                statusCol, actionsCol));
    }

    private void configureFilters() {
        searchField.textProperty().addListener((obs, oldVal, newVal) -> applyFilterPredicate());
        statusFilterCombo.valueProperty().addListener(
                (obs, oldVal, newVal) -> applyFilterPredicate());
        checkInFromPicker.valueProperty().addListener(
                (obs, oldVal, newVal) -> applyFilterPredicate());
        checkInToPicker.valueProperty().addListener(
                (obs, oldVal, newVal) -> applyFilterPredicate());
        checkOutFromPicker.valueProperty().addListener(
                (obs, oldVal, newVal) -> applyFilterPredicate());
        checkOutToPicker.valueProperty().addListener(
                (obs, oldVal, newVal) -> applyFilterPredicate());
    }

    private void applyFilterPredicate() {
        String query = searchField.getText() == null
                ? ""
                : searchField.getText().trim().toLowerCase(Locale.ROOT);
        String statusValue = statusFilterCombo.getValue();
        LocalDate checkInFrom = checkInFromPicker.getValue();
        LocalDate checkInTo = checkInToPicker.getValue();
        LocalDate checkOutFrom = checkOutFromPicker.getValue();
        LocalDate checkOutTo = checkOutToPicker.getValue();

        filteredReservations.setPredicate(reservation -> {
            if (!query.isEmpty() && !matchesSearch(reservation, query)) {
                return false;
            }
            if (statusValue != null && !ALL_STATUSES.equals(statusValue)
                    && reservation.getStatus() != ReservationStatus.valueOf(statusValue)) {
                return false;
            }
            if (checkInFrom != null && reservation.getCheckIn().isBefore(checkInFrom)) {
                return false;
            }
            if (checkInTo != null && reservation.getCheckIn().isAfter(checkInTo)) {
                return false;
            }
            if (checkOutFrom != null && reservation.getCheckOut().isBefore(checkOutFrom)) {
                return false;
            }
            if (checkOutTo != null && reservation.getCheckOut().isAfter(checkOutTo)) {
                return false;
            }
            return true;
        });
    }

    private static boolean matchesSearch(Reservation reservation, String lowerQuery) {
        return String.valueOf(reservation.getId()).contains(lowerQuery)
                || String.valueOf(reservation.getCustomerId()).contains(lowerQuery)
                || String.valueOf(reservation.getRoomNumber()).contains(lowerQuery)
                || reservation.getCustomer().getName().toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    private void loadReservations() {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_RESERVATIONS)) {
            AlertHelper.showError("Unauthorized", "You are not allowed to view reservations.");
            return;
        }
        try {
            List<Reservation> all = reservationService.getAllReservations();
            masterReservations.setAll(all);
            updateStatistics(all);
        } catch (UnauthorizedException | StorageException exception) {
            AlertHelper.showError("Load Failed", exception.getMessage());
        }
    }

    private void updateStatistics(List<Reservation> all) {
        long confirmed = all.stream()
                .filter(r -> r.getStatus() == ReservationStatus.CONFIRMED)
                .count();
        long checkedIn = all.stream()
                .filter(r -> r.getStatus() == ReservationStatus.CHECKED_IN)
                .count();
        long cancelled = all.stream()
                .filter(r -> r.getStatus() == ReservationStatus.CANCELLED)
                .count();

        totalBadge.setText("Total: " + all.size());
        confirmedBadge.setText("Confirmed: " + confirmed);
        checkedInBadge.setText("Checked In: " + checkedIn);
        cancelledBadge.setText("Cancelled: " + cancelled);
    }

    private void openReservationDialog(Reservation existing) {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_RESERVATIONS)) {
            AlertHelper.showError("Unauthorized", "You are not allowed to manage reservations.");
            return;
        }

        boolean isEdit = existing != null;
        if (isEdit && (existing.getStatus() == ReservationStatus.CANCELLED
                || existing.getStatus() == ReservationStatus.CHECKED_OUT)) {
            AlertHelper.showWarning(
                    "Update Not Allowed",
                    "Reservations with status " + existing.getStatus() + " cannot be updated.");
            return;
        }

        List<Customer> customers;
        List<Room> allRooms;
        try {
            customers = customerService.getAllCustomers();
            allRooms = roomService.getAllRooms();
        } catch (UnauthorizedException | StorageException exception) {
            AlertHelper.showError("Load Failed", exception.getMessage());
            return;
        }

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle(isEdit ? "Edit Reservation #" + existing.getId() : "New Reservation");
        dialog.setHeaderText(isEdit
                ? "Update customer, room, or stay dates (Status: " + existing.getStatus() + ")"
                : "Create a new hotel reservation");

        ButtonType saveButtonType = new ButtonType(
                isEdit ? "Save Changes" : "Create Reservation",
                ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(16));

        ComboBox<Customer> customerCombo = new ComboBox<>(
                FXCollections.observableArrayList(customers));
        customerCombo.setPrefWidth(300);
        customerCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Customer customer) {
                return customer == null ? "" : String.format(
                        "#%d - %s (%s)",
                        customer.getId(), customer.getName(), customer.getNationalId());
            }

            @Override
            public Customer fromString(String string) {
                return null;
            }
        });
        if (isEdit) {
            customers.stream()
                    .filter(c -> c.getId() == existing.getCustomerId())
                    .findFirst()
                    .ifPresent(customerCombo::setValue);
        }

        DatePicker checkInPicker = new DatePicker(isEdit ? existing.getCheckIn() : LocalDate.now());
        checkInPicker.setPrefWidth(300);

        DatePicker checkOutPicker = new DatePicker(
                isEdit ? existing.getCheckOut() : LocalDate.now().plusDays(1));
        checkOutPicker.setPrefWidth(300);

        ComboBox<Room> roomCombo = new ComboBox<>();
        roomCombo.setPrefWidth(300);
        roomCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Room room) {
                return room == null ? "" : String.format(
                        "Room #%d - %s (Base $%.2f/night)",
                        room.getRoomNumber(), room.getType(), room.getPricePerNight());
            }

            @Override
            public Room fromString(String string) {
                return null;
            }
        });

        Label availabilityLabel = new Label();
        availabilityLabel.setWrapText(true);
        availabilityLabel.setMaxWidth(300);

        Label nightsLabel = new Label("-");
        nightsLabel.getStyleClass().add("form-label");

        Label chargeLabel = new Label("-");
        chargeLabel.getStyleClass().add("form-label");

        Runnable refreshAvailabilityAndPrice = () -> {
            LocalDate checkIn = checkInPicker.getValue();
            LocalDate checkOut = checkOutPicker.getValue();
            Room previousRoom = roomCombo.getValue();

            if (checkIn == null || checkOut == null) {
                availabilityLabel.setText("Select both check-in and check-out dates.");
                nightsLabel.setText("-");
                chargeLabel.setText("-");
                return;
            }
            if (!checkOut.isAfter(checkIn)) {
                availabilityLabel.setText("Check-out date must be after check-in date.");
                if (!isEdit) {
                    roomCombo.getItems().clear();
                }
                nightsLabel.setText("-");
                chargeLabel.setText("-");
                return;
            }

            try {
                if (isEdit) {
                    List<Room> candidateRooms = allRooms.stream()
                            .filter(r -> r.getStatus() != RoomStatus.MAINTENANCE
                                    || r.getRoomNumber() == existing.getRoomNumber())
                            .toList();
                    roomCombo.getItems().setAll(candidateRooms);
                    Room match = previousRoom != null ? previousRoom : existing.getRoom();
                    candidateRooms.stream()
                            .filter(r -> r.getRoomNumber() == match.getRoomNumber())
                            .findFirst()
                            .ifPresent(roomCombo::setValue);
                    availabilityLabel.setText(
                            "Availability for reservation #" + existing.getId()
                                    + " is verified by ReservationService on save.");
                } else {
                    List<Room> available = roomService.getAvailableRooms(checkIn, checkOut);
                    roomCombo.getItems().setAll(available);
                    if (available.isEmpty()) {
                        availabilityLabel.setText("No rooms are available for the selected dates.");
                        roomCombo.setValue(null);
                    } else {
                        availabilityLabel.setText(
                                available.size() + " room(s) available for the selected dates.");
                        if (previousRoom != null) {
                            available.stream()
                                    .filter(r -> r.getRoomNumber() == previousRoom.getRoomNumber())
                                    .findFirst()
                                    .ifPresent(roomCombo::setValue);
                        }
                    }
                }

                Room selectedRoom = roomCombo.getValue();
                if (selectedRoom != null) {
                    int nights = DateUtil.nightsBetween(checkIn, checkOut);
                    double roomCharge = reservationService.calculateTotal(
                            selectedRoom, checkIn, checkOut);
                    nightsLabel.setText(nights + (nights == 1 ? " night" : " nights"));
                    chargeLabel.setText(String.format("$%.2f (Room Charge)", roomCharge));
                } else {
                    int nights = DateUtil.nightsBetween(checkIn, checkOut);
                    nightsLabel.setText(nights + (nights == 1 ? " night" : " nights"));
                    chargeLabel.setText("Select a room");
                }
            } catch (InvalidInputException | UnauthorizedException | StorageException exception) {
                availabilityLabel.setText(exception.getMessage());
                nightsLabel.setText("-");
                chargeLabel.setText("-");
            }
        };

        checkInPicker.valueProperty().addListener(
                (obs, o, n) -> refreshAvailabilityAndPrice.run());
        checkOutPicker.valueProperty().addListener(
                (obs, o, n) -> refreshAvailabilityAndPrice.run());
        roomCombo.valueProperty().addListener((obs, o, selectedRoom) -> {
            LocalDate checkIn = checkInPicker.getValue();
            LocalDate checkOut = checkOutPicker.getValue();
            if (selectedRoom != null && checkIn != null && checkOut != null
                    && checkOut.isAfter(checkIn)) {
                int nights = DateUtil.nightsBetween(checkIn, checkOut);
                double roomCharge = reservationService.calculateTotal(
                        selectedRoom, checkIn, checkOut);
                nightsLabel.setText(nights + (nights == 1 ? " night" : " nights"));
                chargeLabel.setText(String.format("$%.2f (Room Charge)", roomCharge));
            }
        });

        refreshAvailabilityAndPrice.run();

        int row = 0;
        grid.add(new Label("Customer:"), 0, row);
        grid.add(customerCombo, 1, row++);

        grid.add(new Label("Check-in Date:"), 0, row);
        grid.add(checkInPicker, 1, row++);

        grid.add(new Label("Check-out Date:"), 0, row);
        grid.add(checkOutPicker, 1, row++);

        grid.add(new Label("Room:"), 0, row);
        grid.add(roomCombo, 1, row++);

        grid.add(new Label("Availability:"), 0, row);
        grid.add(availabilityLabel, 1, row++);

        grid.add(new Label("Stay Length:"), 0, row);
        grid.add(nightsLabel, 1, row++);

        grid.add(new Label("Estimated Room Charge:"), 0, row);
        grid.add(chargeLabel, 1, row);

        dialog.getDialogPane().setContent(grid);

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveButtonType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                Customer customer = customerCombo.getValue();
                Room room = roomCombo.getValue();
                LocalDate checkIn = checkInPicker.getValue();
                LocalDate checkOut = checkOutPicker.getValue();

                Validator.requireNotNull(customer, "Customer");
                Validator.requireNotNull(checkIn, "Check-in date");
                Validator.requireNotNull(checkOut, "Check-out date");
                Validator.requireDateOrder(checkIn, checkOut);
                Validator.requireNotNull(room, "Room");

                if (isEdit) {
                    Reservation updated = new Reservation(
                            existing.getId(),
                            customer,
                            room,
                            checkIn,
                            checkOut,
                            existing.getStatus(),
                            existing.getTotalPrice());
                    reservationService.updateReservation(updated);
                    loadReservations();
                    AlertHelper.showInfo("Reservation Updated",
                            "Reservation #" + updated.getId() + " was updated.");
                } else {
                    Reservation created = new Reservation(customer, room, checkIn, checkOut);
                    reservationService.addReservation(created);
                    loadReservations();
                    AlertHelper.showInfo("Reservation Created",
                            "Reservation #" + created.getId()
                                    + " was confirmed for " + customer.getName() + ".");
                }
            } catch (InvalidInputException | RoomNotAvailableException
                     | InvalidOperationException | RecordNotFoundException
                     | UnauthorizedException | StorageException exception) {
                AlertHelper.showError(
                        isEdit ? "Update Failed" : "Reservation Failed",
                        exception.getMessage());
                event.consume();
            }
        });

        dialog.showAndWait();
    }

    private void handleCancel(Reservation reservation) {
        if (!AuthorizationService.hasPermission(Permission.MANAGE_RESERVATIONS)) {
            AlertHelper.showError("Unauthorized", "You are not allowed to cancel reservations.");
            return;
        }
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            AlertHelper.showWarning(
                    "Cannot Cancel",
                    "Only CONFIRMED reservations can be cancelled.");
            return;
        }

        String message = String.format(
                "Cancel Reservation #%d?%n%nCustomer: %s%nRoom: #%d%nStay: %s to %s",
                reservation.getId(),
                reservation.getCustomer().getName(),
                reservation.getRoomNumber(),
                DateUtil.formatDate(reservation.getCheckIn()),
                DateUtil.formatDate(reservation.getCheckOut()));

        if (!AlertHelper.confirm("Confirm Cancellation", message)) {
            return;
        }

        try {
            reservationService.cancelReservation(reservation.getId());
            loadReservations();
            AlertHelper.showInfo("Reservation Cancelled",
                    "Reservation #" + reservation.getId() + " is now CANCELLED.");
        } catch (InvalidOperationException | RecordNotFoundException
                 | UnauthorizedException | StorageException exception) {
            AlertHelper.showError("Cancellation Failed", exception.getMessage());
        }
    }

    private void openDetailsDialog(Reservation reservation) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Reservation Details #" + reservation.getId());
        dialog.setHeaderText("Booking Summary (Read-Only)");
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        Customer customer = reservation.getCustomer();
        Room room = reservation.getRoom();

        int row = 0;
        addDetailRow(grid, row++, "Reservation ID:", "#" + reservation.getId());
        addDetailRow(grid, row++, "Status:", reservation.getStatus().name());
        addDetailRow(grid, row++, "Customer:",
                String.format("%s (ID #%d)", customer.getName(), customer.getId()));
        addDetailRow(grid, row++, "Phone / Email:",
                customer.getPhone() + " | " + customer.getEmail());
        addDetailRow(grid, row++, "National ID:", customer.getNationalId());
        addDetailRow(grid, row++, "Room Number:", "#" + room.getRoomNumber());
        addDetailRow(grid, row++, "Room Type / Floor:",
                room.getType().name() + " (Floor " + room.getFloor() + ")");
        addDetailRow(grid, row++, "Check-in Date:",
                DateUtil.formatDate(reservation.getCheckIn()));
        addDetailRow(grid, row++, "Check-out Date:",
                DateUtil.formatDate(reservation.getCheckOut()));
        addDetailRow(grid, row++, "Nights:", String.valueOf(reservation.getNights()));
        addDetailRow(grid, row, "Room Charge:",
                String.format("$%.2f (excluding extra services)", reservation.getTotalPrice()));

        dialog.getDialogPane().setContent(grid);
        dialog.showAndWait();
    }

    private static void addDetailRow(GridPane grid, int row, String labelText, String valueText) {
        Label label = new Label(labelText);
        label.getStyleClass().add("form-label");
        Label value = new Label(valueText);
        grid.add(label, 0, row);
        grid.add(value, 1, row);
    }

    private static String statusBadgeStyle(ReservationStatus status) {
        return switch (status) {
            case CONFIRMED -> "res-badge-confirmed";
            case CHECKED_IN -> "res-badge-checked-in";
            case CHECKED_OUT -> "res-badge-checked-out";
            case CANCELLED -> "res-badge-cancelled";
        };
    }
}
