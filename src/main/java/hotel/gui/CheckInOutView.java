package hotel.gui;

import hotel.auth.AuthorizationService;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.exception.UnauthorizedException;
import hotel.model.Customer;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.enums.Permission;
import hotel.model.enums.ReservationStatus;
import hotel.service.PaymentService;
import hotel.service.ReservationService;
import hotel.service.StayService;
import hotel.util.DateUtil;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * JavaFX front-desk view for guest check-in, check-out, and final bill review (Feature 08).
 */
public class CheckInOutView extends VBox {

    private static final String ALL_STATUSES = "All Statuses";

    private final StayService stayService;
    private final ReservationService reservationService;
    private final PaymentService paymentService;

    private final ObservableList<Reservation> masterReservations =
            FXCollections.observableArrayList();
    private final FilteredList<Reservation> filteredReservations =
            new FilteredList<>(masterReservations, reservation -> true);

    private final Label totalBadge = new Label("Total: 0");
    private final Label confirmedBadge = new Label("Confirmed: 0");
    private final Label checkedInBadge = new Label("Checked In: 0");
    private final Label checkedOutBadge = new Label("Checked Out: 0");

    private final TextField searchField = new TextField();
    private final ComboBox<String> statusFilterCombo = new ComboBox<>();
    private final TableView<Reservation> reservationTable = new TableView<>();

    private final Label detailHeaderLabel = new Label("Select a reservation to inspect stay details.");
    private final GridPane detailGrid = new GridPane();

    /**
     * Creates the check-in / check-out management view.
     *
     * @param stayService        shared stay service
     * @param reservationService shared reservation service
     * @param paymentService     shared payment service for informational payment status
     */
    public CheckInOutView(StayService stayService,
                          ReservationService reservationService,
                          PaymentService paymentService) {
        this.stayService = Objects.requireNonNull(stayService, "StayService is required.");
        this.reservationService = Objects.requireNonNull(
                reservationService, "ReservationService is required.");
        this.paymentService = Objects.requireNonNull(
                paymentService, "PaymentService is required.");

        setSpacing(14);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        if (!AuthorizationService.hasPermission(Permission.CHECK_IN_OUT)) {
            getChildren().add(buildUnauthorizedCard());
            return;
        }

        getChildren().addAll(
                buildHeader(),
                buildToolbar(),
                buildTableCard(),
                buildDetailsCard());
        VBox.setVgrow(reservationTable.getParent(), Priority.ALWAYS);

        configureFilters();
        configureSelectionListener();
        loadReservations();
    }

    private VBox buildUnauthorizedCard() {
        Label tag = new Label("ACCESS RESTRICTED");
        tag.getStyleClass().add("placeholder-tag");

        Label title = new Label("Unauthorized Access");
        title.getStyleClass().add("placeholder-title");

        Label message = new Label(
                "You do not have permission to perform check-in or check-out (CHECK_IN_OUT required).");
        message.getStyleClass().add("placeholder-subtitle");

        VBox card = new VBox(12, tag, title, message);
        card.getStyleClass().add("content-card");
        card.setMaxWidth(640);
        return card;
    }

    private HBox buildHeader() {
        Label title = new Label("Check-in / Check-out Management");
        title.getStyleClass().add("section-title");

        Label subtitle = new Label(
                "Process guest arrivals and departures and review final stay bills.");
        subtitle.getStyleClass().add("app-subtitle");

        VBox titleBox = new VBox(4, title, subtitle);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        totalBadge.getStyleClass().add("count-badge");
        confirmedBadge.getStyleClass().add("res-badge-confirmed");
        checkedInBadge.getStyleClass().add("res-badge-checked-in");
        checkedOutBadge.getStyleClass().add("res-badge-checked-out");

        HBox statsBox = new HBox(8, totalBadge, confirmedBadge, checkedInBadge, checkedOutBadge);
        statsBox.setAlignment(Pos.CENTER_RIGHT);

        HBox header = new HBox(12, titleBox, spacer, statsBox);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private HBox buildToolbar() {
        searchField.setPromptText("Search by reservation ID, customer name, or room #...");
        searchField.setPrefWidth(290);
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

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox toolbar = new HBox(10, searchField, statusFilterCombo, spacer, refreshButton);
        toolbar.getStyleClass().add("toolbar-bar");
        toolbar.setAlignment(Pos.CENTER_LEFT);
        return toolbar;
    }

    private VBox buildTableCard() {
        configureTableColumns();

        SortedList<Reservation> sortedReservations = new SortedList<>(filteredReservations);
        sortedReservations.comparatorProperty().bind(reservationTable.comparatorProperty());
        reservationTable.setItems(sortedReservations);
        reservationTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        reservationTable.setPlaceholder(new Label("No reservations match the current filters."));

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
        roomCol.setMinWidth(75);
        roomCol.setMaxWidth(90);

        TableColumn<Reservation, String> typeCol = new TableColumn<>("Room Type");
        typeCol.setCellValueFactory(
                cell -> new ReadOnlyStringWrapper(cell.getValue().getRoom().getType().name()));

        TableColumn<Reservation, LocalDate> checkInCol = new TableColumn<>("Check-in Date");
        checkInCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getCheckIn()));

        TableColumn<Reservation, LocalDate> checkOutCol = new TableColumn<>("Check-out Date");
        checkOutCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getCheckOut()));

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

        TableColumn<Reservation, Void> actionsCol = new TableColumn<>("Actions");
        actionsCol.setSortable(false);
        actionsCol.setMinWidth(175);
        actionsCol.setCellFactory(column -> new TableCell<>() {
            private final Button checkInBtn = new Button("Check In");
            private final Button checkOutBtn = new Button("Check Out");
            private final HBox box = new HBox(8, checkInBtn, checkOutBtn);

            {
                checkInBtn.getStyleClass().add("table-action-primary");
                checkOutBtn.getStyleClass().add("table-action-button");
                box.setAlignment(Pos.CENTER_LEFT);

                checkInBtn.setOnAction(event -> {
                    Reservation item = getTableView().getItems().get(getIndex());
                    handleCheckIn(item);
                });
                checkOutBtn.setOnAction(event -> {
                    Reservation item = getTableView().getItems().get(getIndex());
                    handleCheckOut(item);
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
                checkInBtn.setDisable(status != ReservationStatus.CONFIRMED);
                checkOutBtn.setDisable(status != ReservationStatus.CHECKED_IN);
                setGraphic(box);
            }
        });

        reservationTable.getColumns().setAll(List.of(
                idCol, customerCol, roomCol, typeCol,
                checkInCol, checkOutCol, statusCol, chargeCol, actionsCol));
    }

    private VBox buildDetailsCard() {
        detailHeaderLabel.getStyleClass().add("form-label");

        detailGrid.setHgap(24);
        detailGrid.setVgap(8);

        VBox card = new VBox(10, detailHeaderLabel, detailGrid);
        card.getStyleClass().add("details-panel");
        return card;
    }

    private void configureFilters() {
        searchField.textProperty().addListener((obs, o, n) -> applyFilterPredicate());
        statusFilterCombo.valueProperty().addListener((obs, o, n) -> applyFilterPredicate());
    }

    private void applyFilterPredicate() {
        String query = searchField.getText() == null
                ? ""
                : searchField.getText().trim().toLowerCase(Locale.ROOT);
        String statusValue = statusFilterCombo.getValue();

        filteredReservations.setPredicate(reservation -> {
            if (!query.isEmpty()) {
                boolean matches = String.valueOf(reservation.getId()).contains(query)
                        || String.valueOf(reservation.getRoomNumber()).contains(query)
                        || reservation.getCustomer().getName()
                                .toLowerCase(Locale.ROOT).contains(query);
                if (!matches) {
                    return false;
                }
            }
            if (statusValue != null && !ALL_STATUSES.equals(statusValue)
                    && reservation.getStatus() != ReservationStatus.valueOf(statusValue)) {
                return false;
            }
            return true;
        });
    }

    private void configureSelectionListener() {
        reservationTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldSel, newSel) -> updateDetailsPanel(newSel));
    }

    private void loadReservations() {
        if (!AuthorizationService.hasPermission(Permission.CHECK_IN_OUT)) {
            AlertHelper.showError("Unauthorized", "You are not allowed to manage stays.");
            return;
        }
        try {
            Reservation previouslySelected = reservationTable.getSelectionModel().getSelectedItem();
            List<Reservation> all = reservationService.getAllReservations();
            masterReservations.setAll(all);
            updateStatistics(all);

            if (previouslySelected != null) {
                all.stream()
                        .filter(r -> r.getId() == previouslySelected.getId())
                        .findFirst()
                        .ifPresent(r -> {
                            reservationTable.getSelectionModel().select(r);
                            updateDetailsPanel(r);
                        });
            } else {
                updateDetailsPanel(reservationTable.getSelectionModel().getSelectedItem());
            }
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
        long checkedOut = all.stream()
                .filter(r -> r.getStatus() == ReservationStatus.CHECKED_OUT)
                .count();

        totalBadge.setText("Total: " + all.size());
        confirmedBadge.setText("Confirmed: " + confirmed);
        checkedInBadge.setText("Checked In: " + checkedIn);
        checkedOutBadge.setText("Checked Out: " + checkedOut);
    }

    private void updateDetailsPanel(Reservation reservation) {
        detailGrid.getChildren().clear();
        if (reservation == null) {
            detailHeaderLabel.setText("Select a reservation to inspect stay details and final bill.");
            return;
        }

        detailHeaderLabel.setText("Stay & Final Bill Details - Reservation #" + reservation.getId());

        Customer customer = reservation.getCustomer();
        Room room = reservation.getRoom();

        String finalBillText;
        String paymentStatusText;
        try {
            double finalBill = stayService.calculateFinalBill(reservation.getId());
            finalBillText = String.format("$%.2f", finalBill);
            boolean paid = paymentService.isPaid(reservation.getId());
            double balance = paymentService.getBalance(reservation.getId());
            paymentStatusText = paid
                    ? "PAID ($0.00 remaining)"
                    : String.format("UNPAID ($%.2f remaining)", balance);
        } catch (RecordNotFoundException | UnauthorizedException | StorageException exception) {
            finalBillText = "Unavailable";
            paymentStatusText = "Unavailable";
        }

        addDetailCell(0, 0, "Guest:", customer.getName());
        addDetailCell(2, 0, "Room:", String.format("#%d (%s, Floor %d)",
                room.getRoomNumber(), room.getType(), room.getFloor()));
        addDetailCell(4, 0, "Status:", reservation.getStatus().name());

        addDetailCell(0, 1, "Stay Dates:", String.format("%s to %s (%d nights)",
                DateUtil.formatDate(reservation.getCheckIn()),
                DateUtil.formatDate(reservation.getCheckOut()),
                reservation.getNights()));
        addDetailCell(2, 1, "Room Charge:", String.format("$%.2f", reservation.getTotalPrice()));
        addDetailCell(4, 1, "Final Bill:", finalBillText + " | " + paymentStatusText);
    }

    private void addDetailCell(int col, int row, String labelText, String valueText) {
        Label label = new Label(labelText);
        label.getStyleClass().add("form-label");
        Label value = new Label(valueText);
        detailGrid.add(label, col, row);
        detailGrid.add(value, col + 1, row);
    }

    private void handleCheckIn(Reservation reservation) {
        if (!AuthorizationService.hasPermission(Permission.CHECK_IN_OUT)) {
            AlertHelper.showError("Unauthorized", "You are not allowed to check in guests.");
            return;
        }
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            AlertHelper.showWarning(
                    "Check-in Not Allowed",
                    "Only CONFIRMED reservations can be checked in.");
            return;
        }

        String message = String.format(
                "Check in guest for Reservation #%d?%n%n"
                        + "Guest: %s%nRoom: #%d (%s)%nCheck-in: %s%nCheck-out: %s",
                reservation.getId(),
                reservation.getCustomer().getName(),
                reservation.getRoomNumber(),
                reservation.getRoom().getType(),
                DateUtil.formatDate(reservation.getCheckIn()),
                DateUtil.formatDate(reservation.getCheckOut()));

        if (!AlertHelper.confirm("Confirm Check-in", message)) {
            return;
        }

        try {
            stayService.checkIn(reservation.getId());
            loadReservations();
            AlertHelper.showInfo("Check-in Complete",
                    String.format("Reservation #%d is now CHECKED_IN and Room #%d is OCCUPIED.",
                            reservation.getId(), reservation.getRoomNumber()));
        } catch (InvalidOperationException | RecordNotFoundException
                 | UnauthorizedException | StorageException exception) {
            AlertHelper.showError("Check-in Failed", exception.getMessage());
        }
    }

    private void handleCheckOut(Reservation reservation) {
        if (!AuthorizationService.hasPermission(Permission.CHECK_IN_OUT)) {
            AlertHelper.showError("Unauthorized", "You are not allowed to check out guests.");
            return;
        }
        if (reservation.getStatus() != ReservationStatus.CHECKED_IN) {
            AlertHelper.showWarning(
                    "Check-out Not Allowed",
                    "Only CHECKED_IN reservations can be checked out.");
            return;
        }

        double roomCharge = reservation.getTotalPrice();
        double finalBill;
        try {
            finalBill = stayService.calculateFinalBill(reservation.getId());
        } catch (RecordNotFoundException | UnauthorizedException | StorageException exception) {
            AlertHelper.showError("Bill Calculation Failed", exception.getMessage());
            return;
        }
        double extraServices = Math.max(0.0, Math.round((finalBill - roomCharge) * 100.0) / 100.0);

        String message = String.format(
                "Check out guest for Reservation #%d?%n%n"
                        + "Guest: %s%nRoom: #%d%nCheck-in: %s%nCheck-out: %s%n%n"
                        + "Informational Bill Breakdown:%n"
                        + "  Room Charge: $%.2f%n"
                        + "  Extra Services: $%.2f%n"
                        + "  Final Bill: $%.2f",
                reservation.getId(),
                reservation.getCustomer().getName(),
                reservation.getRoomNumber(),
                DateUtil.formatDate(reservation.getCheckIn()),
                DateUtil.formatDate(reservation.getCheckOut()),
                roomCharge,
                extraServices,
                finalBill);

        if (!AlertHelper.confirm("Confirm Check-out", message)) {
            return;
        }

        try {
            stayService.checkOut(reservation.getId());
            loadReservations();
            AlertHelper.showInfo("Check-out Complete",
                    String.format("Reservation #%d is now CHECKED_OUT and Room #%d is AVAILABLE.",
                            reservation.getId(), reservation.getRoomNumber()));
        } catch (InvalidOperationException | RecordNotFoundException
                 | UnauthorizedException | StorageException exception) {
            AlertHelper.showError("Check-out Failed", exception.getMessage());
        }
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
