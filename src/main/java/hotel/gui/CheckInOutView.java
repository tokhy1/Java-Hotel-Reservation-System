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
import javafx.scene.layout.FlowPane;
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
    private final FlowPane detailGrid = new FlowPane(18, 14);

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

        getStyleClass().add("nb-screen");
        setSpacing(16);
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
        tag.getStyleClass().addAll("placeholder-tag", "nb-count-badge");

        Label title = new Label("Unauthorized Access");
        title.getStyleClass().addAll("placeholder-title", "nb-view-title");

        Label message = new Label(
                "You do not have permission to perform check-in or check-out (CHECK_IN_OUT required).");
        message.getStyleClass().addAll("placeholder-subtitle", "nb-view-subtitle");

        VBox card = new VBox(12, tag, title, message);
        card.getStyleClass().addAll("content-card", "nb-card");
        card.setMaxWidth(640);
        return card;
    }

    private HBox buildHeader() {
        Label title = new Label("Check-in / Check-out Management");
        title.getStyleClass().addAll("section-title", "nb-view-title");

        Label subtitle = new Label(
                "Process guest arrivals and departures and review final stay bills.");
        subtitle.getStyleClass().addAll("app-subtitle", "nb-view-subtitle");
        subtitle.setWrapText(true);

        VBox titleBox = new VBox(4, title, subtitle);
        titleBox.setMinWidth(180);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        totalBadge.getStyleClass().addAll(
                "count-badge", "nb-count-badge", "nb-stat-total");
        confirmedBadge.getStyleClass().addAll(
                "res-badge-confirmed", "nb-stat-confirmed");
        checkedInBadge.getStyleClass().addAll(
                "res-badge-checked-in", "nb-stat-checked-in");
        checkedOutBadge.getStyleClass().addAll(
                "res-badge-checked-out", "nb-stat-checked-out");

        FlowPane statsBox = new FlowPane(8, 8,
                totalBadge, confirmedBadge, checkedInBadge, checkedOutBadge);
        statsBox.setAlignment(Pos.CENTER_RIGHT);
        statsBox.setPrefWrapLength(440);
        statsBox.setMaxWidth(450);

        // Keep the long page title readable at 900x600.
        widthProperty().addListener((obs, oldWidth, newWidth) -> {
            boolean compact = newWidth.doubleValue() < 780;
            title.getStyleClass().remove("nb-title-compact");
            if (compact) {
                title.getStyleClass().add("nb-title-compact");
            }
            statsBox.setPrefWrapLength(compact ? 290 : 440);
            statsBox.setMaxWidth(compact ? 300 : 450);
        });

        HBox header = new HBox(12, titleBox, spacer, statsBox);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private FlowPane buildToolbar() {
        searchField.setPromptText("Search by reservation ID, customer name, or room #...");
        searchField.setPrefWidth(290);
        searchField.getStyleClass().add("nb-field");

        statusFilterCombo.getItems().setAll(
                ALL_STATUSES,
                ReservationStatus.CONFIRMED.name(),
                ReservationStatus.CHECKED_IN.name(),
                ReservationStatus.CHECKED_OUT.name(),
                ReservationStatus.CANCELLED.name());
        statusFilterCombo.setValue(ALL_STATUSES);
        statusFilterCombo.setPrefWidth(150);
        statusFilterCombo.getStyleClass().add("nb-combo");

        Button refreshButton = new Button("Refresh");
        refreshButton.getStyleClass().addAll("secondary-button", "nb-btn");
        refreshButton.setOnAction(event -> loadReservations());

        FlowPane toolbar = new FlowPane(10, 8,
                searchField, statusFilterCombo, refreshButton);
        toolbar.getStyleClass().addAll("toolbar-bar", "nb-toolbar");
        toolbar.setAlignment(Pos.CENTER_LEFT);
        return toolbar;
    }

    private VBox buildTableCard() {
        configureTableColumns();

        SortedList<Reservation> sortedReservations = new SortedList<>(filteredReservations);
        sortedReservations.comparatorProperty().bind(reservationTable.comparatorProperty());
        reservationTable.setItems(sortedReservations);
        reservationTable.getStyleClass().add("nb-table");
        reservationTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        reservationTable.setPlaceholder(new Label("No reservations match the current filters."));

        VBox card = new VBox(reservationTable);
        card.getStyleClass().addAll("table-card", "nb-table-card");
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
                pill.getStyleClass().addAll(
                        statusBadgeStyle(status), statusNeoBadgeStyle(status));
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
                checkInBtn.getStyleClass().addAll(
                        "table-action-primary", "nb-table-action", "nb-table-action-primary");
                checkOutBtn.getStyleClass().addAll(
                        "table-action-button", "nb-table-action");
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
        detailHeaderLabel.getStyleClass().addAll("form-label", "nb-detail-title");

        detailGrid.setAlignment(Pos.TOP_LEFT);

        VBox card = new VBox(12, detailHeaderLabel, detailGrid);
        card.getStyleClass().addAll("details-panel", "nb-details-card");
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
            AlertHelper.showErrorNeo("Unauthorized", "You are not allowed to manage stays.");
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
            AlertHelper.showErrorNeo("Load Failed", exception.getMessage());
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

        detailHeaderLabel.setText(
                "Stay & Final Bill Details — Reservation #" + reservation.getId());

        Customer customer = reservation.getCustomer();
        Room room = reservation.getRoom();

        String finalBillText = "Unavailable";
        String paymentStatusText = "Unavailable";
        String balanceText = "Unavailable";
        String extraServicesText = "Unavailable";
        boolean paid = false;
        try {
            double finalBill = stayService.calculateFinalBill(reservation.getId());
            finalBillText = String.format("$%.2f", finalBill);
            paid = paymentService.isPaid(reservation.getId());
            double balance = paymentService.getBalance(reservation.getId());
            balanceText = String.format("$%.2f", balance);
            paymentStatusText = paid ? "PAID" : "UNPAID";
            double extraServices = Math.max(0.0,
                    Math.round((finalBill - reservation.getTotalPrice()) * 100.0) / 100.0);
            extraServicesText = String.format("$%.2f", extraServices);
        } catch (RecordNotFoundException | UnauthorizedException | StorageException exception) {
            paymentStatusText = "Unavailable";
        }

        addDetailCell("Guest:", customer.getName());
        addDetailCell("Room:", String.format("#%d (%s, Floor %d)",
                room.getRoomNumber(), room.getType(), room.getFloor()));
        addDetailPill("Status:", reservation.getStatus().name(),
                statusBadgeStyle(reservation.getStatus()),
                statusNeoBadgeStyle(reservation.getStatus()));

        addDetailCell("Stay Dates:", String.format("%s to %s",
                DateUtil.formatDate(reservation.getCheckIn()),
                DateUtil.formatDate(reservation.getCheckOut())));
        addDetailCell("Nights:", reservation.getNights()
                + (reservation.getNights() == 1 ? " night" : " nights"));
        addDetailPill("Payment:", paymentStatusText,
                paid ? "payment-badge-paid" : "payment-badge-unpaid",
                paid ? "nb-pay-paid" : "nb-pay-unpaid");

        addDetailCell("Room Charge:", String.format("$%.2f", reservation.getTotalPrice()));
        addDetailCell("Extra Services:", extraServicesText);
        addDetailCell("Final Bill:", finalBillText, "nb-detail-total");
        addDetailCell("Remaining Balance:", balanceText);
    }

    private void addDetailCell(String labelText, String valueText,
                               String... valueClasses) {
        Label label = new Label(labelText);
        label.getStyleClass().addAll("form-label", "nb-detail-key");

        Label value = new Label(valueText);
        value.getStyleClass().add("nb-detail-value");
        value.getStyleClass().addAll(valueClasses);
        value.setWrapText(true);
        value.setMaxWidth(300);

        VBox item = new VBox(3, label, value);
        item.getStyleClass().add("nb-detail-item");
        detailGrid.getChildren().add(item);
    }

    private void addDetailPill(String labelText, String valueText,
                               String... pillClasses) {
        Label label = new Label(labelText);
        label.getStyleClass().addAll("form-label", "nb-detail-key");

        Label pill = new Label(valueText);
        pill.getStyleClass().addAll(pillClasses);
        pill.setMaxWidth(Region.USE_PREF_SIZE);

        VBox item = new VBox(4, label, pill);
        item.getStyleClass().add("nb-detail-item");
        detailGrid.getChildren().add(item);
    }

    private void handleCheckIn(Reservation reservation) {
        if (!AuthorizationService.hasPermission(Permission.CHECK_IN_OUT)) {
            AlertHelper.showErrorNeo("Unauthorized", "You are not allowed to check in guests.");
            return;
        }
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            AlertHelper.showWarningNeo(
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

        if (!AlertHelper.confirmNeo("Confirm Check-in", message)) {
            return;
        }

        try {
            stayService.checkIn(reservation.getId());
            loadReservations();
            AlertHelper.showInfoNeo("Check-in Complete",
                    String.format("Reservation #%d is now CHECKED_IN and Room #%d is OCCUPIED.",
                            reservation.getId(), reservation.getRoomNumber()));
        } catch (InvalidOperationException | RecordNotFoundException
                 | UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Check-in Failed", exception.getMessage());
        }
    }

    private void handleCheckOut(Reservation reservation) {
        if (!AuthorizationService.hasPermission(Permission.CHECK_IN_OUT)) {
            AlertHelper.showErrorNeo("Unauthorized", "You are not allowed to check out guests.");
            return;
        }
        if (reservation.getStatus() != ReservationStatus.CHECKED_IN) {
            AlertHelper.showWarningNeo(
                    "Check-out Not Allowed",
                    "Only CHECKED_IN reservations can be checked out.");
            return;
        }

        double roomCharge = reservation.getTotalPrice();
        double finalBill;
        double balance;
        try {
            finalBill = stayService.calculateFinalBill(reservation.getId());
            balance = paymentService.getBalance(reservation.getId());
        } catch (RecordNotFoundException | UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Bill Calculation Failed", exception.getMessage());
            return;
        }
        double extraServices = Math.max(0.0, Math.round((finalBill - roomCharge) * 100.0) / 100.0);

        if (balance > 0.0) {
            AlertHelper.showWarningNeo(
                    "Outstanding Balance",
                    String.format("Reservation #%d still has an outstanding balance of $%.2f.%n%n"
                                    + "Record the remaining payment before checking out.",
                            reservation.getId(), balance));
            return;
        }

        String message = String.format(
                "Check out guest for Reservation #%d?%n%n"
                        + "Guest: %s%nRoom: #%d%nCheck-in: %s%nCheck-out: %s%n%n"
                        + "Final Bill Breakdown:%n"
                        + "  Room Charge: $%.2f%n"
                        + "  Extra Services: $%.2f%n"
                        + "  Final Bill: $%.2f%n"
                        + "  Remaining Balance: $%.2f",
                reservation.getId(),
                reservation.getCustomer().getName(),
                reservation.getRoomNumber(),
                DateUtil.formatDate(reservation.getCheckIn()),
                DateUtil.formatDate(reservation.getCheckOut()),
                roomCharge,
                extraServices,
                finalBill,
                balance);

        if (!AlertHelper.confirmNeo("Confirm Check-out", message)) {
            return;
        }

        try {
            stayService.checkOut(reservation.getId());
            loadReservations();
            AlertHelper.showInfoNeo("Check-out Complete",
                    String.format("Reservation #%d is now CHECKED_OUT and Room #%d is AVAILABLE.",
                            reservation.getId(), reservation.getRoomNumber()));
        } catch (InvalidOperationException | RecordNotFoundException
                 | UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Check-out Failed", exception.getMessage());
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

    private static String statusNeoBadgeStyle(ReservationStatus status) {
        return switch (status) {
            case CONFIRMED -> "nb-stat-confirmed";
            case CHECKED_IN -> "nb-stat-checked-in";
            case CHECKED_OUT -> "nb-stat-total";
            case CANCELLED -> "nb-stat-cancelled";
        };
    }
}
