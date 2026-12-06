package hotel.gui;

import hotel.auth.AuthorizationService;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidPaymentException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.exception.UnauthorizedException;
import hotel.model.CardPayment;
import hotel.model.CashPayment;
import hotel.model.Payment;
import hotel.model.Reservation;
import hotel.model.enums.PaymentMethod;
import hotel.model.enums.Permission;
import hotel.model.enums.ReservationStatus;
import hotel.service.PaymentService;
import hotel.service.ReservationService;
import hotel.service.ServiceOrderService;
import hotel.util.DateUtil;
import hotel.util.Validator;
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

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * JavaFX management view for reservation payments (Feature 07).
 */
public class PaymentView extends VBox {

    private static final DateTimeFormatter DISPLAY_DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final PaymentService paymentService;
    private final ReservationService reservationService;
    private final ServiceOrderService serviceOrderService;

    private final boolean canRecordPayments;
    private final boolean canManagePayments;

    private final List<Reservation> allReservations = new ArrayList<>();
    private final ObservableList<Payment> payments = FXCollections.observableArrayList();

    private final TextField reservationSearchField = new TextField();
    private final ComboBox<Reservation> reservationCombo = new ComboBox<>();
    private final Label reservationInfoLabel = new Label("Select a reservation to view payments.");

    private final Label roomChargeValue = new Label("$0.00");
    private final Label extraServicesValue = new Label("$0.00");
    private final Label totalBillValue = new Label("$0.00");
    private final Label totalPaidValue = new Label("$0.00");
    private final Label remainingBalanceValue = new Label("$0.00");
    private final Label paidStatusBadge = new Label("UNPAID");

    private final TableView<Payment> paymentTable = new TableView<>();
    private final Button recordPaymentButton = new Button("Record Payment");
    private final Button correctAmountButton = new Button("Correct Amount");
    private final Button voidPaymentButton = new Button("VOID PAYMENT");

    /**
     * Creates the payment management view.
     *
     * @param paymentService      shared payment service
     * @param reservationService  shared reservation service
     * @param serviceOrderService shared service order service
     */
    public PaymentView(PaymentService paymentService,
                       ReservationService reservationService,
                       ServiceOrderService serviceOrderService) {
        this.paymentService = Objects.requireNonNull(
                paymentService, "PaymentService is required.");
        this.reservationService = Objects.requireNonNull(
                reservationService, "ReservationService is required.");
        this.serviceOrderService = Objects.requireNonNull(
                serviceOrderService, "ServiceOrderService is required.");

        this.canRecordPayments = AuthorizationService.hasPermission(Permission.RECORD_PAYMENTS);
        this.canManagePayments = AuthorizationService.hasPermission(Permission.MANAGE_PAYMENTS);

        getStyleClass().add("nb-screen");
        setSpacing(16);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        if (!canRecordPayments && !canManagePayments) {
            getChildren().add(buildUnauthorizedCard());
            return;
        }

        getChildren().addAll(
                buildHeader(),
                buildReservationBar(),
                buildFinancialSummaryCard(),
                buildToolbar(),
                buildTableCard());
        VBox.setVgrow(paymentTable.getParent(), Priority.ALWAYS);

        configureSelectionBindings();
        loadReservations();
    }

    private VBox buildUnauthorizedCard() {
        Label tag = new Label("ACCESS RESTRICTED");
        tag.getStyleClass().addAll("placeholder-tag", "nb-count-badge");

        Label title = new Label("Unauthorized Access");
        title.getStyleClass().addAll("placeholder-title", "nb-view-title");

        Label message = new Label(
                "You do not have permission to view or record payments.");
        message.getStyleClass().addAll("placeholder-subtitle", "nb-view-subtitle");

        VBox card = new VBox(12, tag, title, message);
        card.getStyleClass().addAll("content-card", "nb-card");
        card.setMaxWidth(640);
        return card;
    }

    private HBox buildHeader() {
        Label title = new Label("Payment Management");
        title.getStyleClass().addAll("section-title", "nb-view-title");

        Label subtitle = new Label(
                "Record cash or card payments, track partial balances, and inspect reservation billing.");
        subtitle.getStyleClass().addAll("app-subtitle", "nb-view-subtitle");
        subtitle.setWrapText(true);

        VBox titleBox = new VBox(4, title, subtitle);
        titleBox.setMinWidth(180);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        paidStatusBadge.getStyleClass().addAll(
                "payment-badge-unpaid", "nb-pay-status", "nb-pay-unpaid");

        HBox header = new HBox(12, titleBox, spacer, paidStatusBadge);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private VBox buildReservationBar() {
        reservationSearchField.setPromptText("Filter reservations by ID, customer, or room #...");
        reservationSearchField.setPrefWidth(250);
        reservationSearchField.getStyleClass().add("nb-field");
        reservationSearchField.textProperty().addListener(
                (obs, oldVal, newVal) -> filterReservations(newVal));

        Label selectorLabel = new Label("Reservation:");
        selectorLabel.getStyleClass().addAll("form-label", "nb-label");

        reservationCombo.setPrefWidth(400);
        reservationCombo.getStyleClass().add("nb-combo");
        reservationCombo.setConverter(reservationConverter());
        reservationCombo.setOnAction(event -> refreshSelectedReservation());
        HBox.setHgrow(reservationCombo, Priority.SOMETIMES);

        Button refreshButton = new Button("Refresh");
        refreshButton.getStyleClass().addAll("secondary-button", "nb-btn");
        refreshButton.setOnAction(event -> loadReservations());

        FlowPane topRow = new FlowPane(10, 8,
                reservationSearchField, selectorLabel, reservationCombo, refreshButton);
        topRow.setAlignment(Pos.CENTER_LEFT);

        reservationInfoLabel.getStyleClass().addAll("app-note", "nb-info-line");
        reservationInfoLabel.setWrapText(true);

        VBox bar = new VBox(8, topRow, reservationInfoLabel);
        bar.getStyleClass().addAll("toolbar-bar", "nb-toolbar");
        return bar;
    }

    private FlowPane buildFinancialSummaryCard() {
        FlowPane summary = new FlowPane(12, 12,
                createMetricCard("Room Charge", roomChargeValue),
                createMetricCard("Extra Services", extraServicesValue,
                        "nb-fin-card-cream"),
                createMetricCard("Total Bill", totalBillValue,
                        "nb-fin-card-dark"),
                createMetricCard("Total Paid", totalPaidValue,
                        "nb-fin-card-lime"),
                createMetricCard("Remaining Balance", remainingBalanceValue,
                        "nb-fin-card-orange"));
        summary.setAlignment(Pos.CENTER_LEFT);
        return summary;
    }

    private static VBox createMetricCard(String titleText, Label valueLabel,
                                         String... variantClasses) {
        Label title = new Label(titleText);
        title.getStyleClass().add("nb-fin-label");
        valueLabel.getStyleClass().add("nb-fin-value");

        VBox card = new VBox(6, title, valueLabel);
        card.getStyleClass().addAll("nb-fin-card");
        card.getStyleClass().addAll(variantClasses);
        card.setMinWidth(132);
        card.setPrefWidth(150);
        return card;
    }

    private FlowPane buildToolbar() {
        Label historyLabel = new Label("Payment History");
        historyLabel.getStyleClass().addAll("form-label", "nb-label");

        recordPaymentButton.getStyleClass().addAll(
                "primary-button", "nb-btn", "nb-btn-primary");
        recordPaymentButton.setOnAction(event -> openRecordPaymentDialog());
        if (!canRecordPayments) {
            recordPaymentButton.setVisible(false);
            recordPaymentButton.setManaged(false);
        }

        FlowPane toolbar = new FlowPane(10, 8, historyLabel, recordPaymentButton);
        toolbar.getStyleClass().addAll("toolbar-bar", "nb-toolbar");
        toolbar.setAlignment(Pos.CENTER_LEFT);

        if (canManagePayments) {
            correctAmountButton.getStyleClass().addAll("secondary-button", "nb-btn");
            correctAmountButton.setOnAction(event -> handleCorrectAmount());

            voidPaymentButton.getStyleClass().addAll(
                    "danger-button", "nb-btn", "nb-btn-danger");
            voidPaymentButton.setOnAction(event -> handleVoidPayment());

            toolbar.getChildren().addAll(correctAmountButton, voidPaymentButton);
        }

        return toolbar;
    }

    private VBox buildTableCard() {
        configureTableColumns();

        paymentTable.setItems(payments);
        paymentTable.getStyleClass().add("nb-table");
        paymentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        paymentTable.setPlaceholder(new Label("No payments recorded for this reservation."));

        VBox card = new VBox(paymentTable);
        card.getStyleClass().addAll("table-card", "nb-table-card");
        VBox.setVgrow(paymentTable, Priority.ALWAYS);
        return card;
    }

    private void configureTableColumns() {
        TableColumn<Payment, Integer> idCol = new TableColumn<>("Payment ID");
        idCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getId()));
        idCol.setMinWidth(90);
        idCol.setMaxWidth(115);

        TableColumn<Payment, Double> amountCol = new TableColumn<>("Amount");
        amountCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getAmount()));
        amountCol.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Double amount, boolean empty) {
                super.updateItem(amount, empty);
                setText(empty || amount == null ? null : String.format("$%.2f", amount));
            }
        });

        TableColumn<Payment, PaymentMethod> methodCol = new TableColumn<>("Method");
        methodCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getMethod()));
        methodCol.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(PaymentMethod method, boolean empty) {
                super.updateItem(method, empty);
                if (empty || method == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label pill = new Label(method.name());
                pill.getStyleClass().addAll(
                        method == PaymentMethod.CASH
                                ? "method-badge-cash"
                                : "method-badge-card",
                        method == PaymentMethod.CASH
                                ? "nb-method-cash"
                                : "nb-method-card");
                setGraphic(pill);
                setText(null);
            }
        });

        TableColumn<Payment, String> dateCol = new TableColumn<>("Payment Date");
        dateCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().getPaymentDate().format(DISPLAY_DATE_TIME)));

        TableColumn<Payment, String> cardCol = new TableColumn<>("Card Last 4 Digits");
        cardCol.setCellValueFactory(cell -> {
            Payment payment = cell.getValue();
            String last4 = payment instanceof CardPayment cardPayment
                    ? cardPayment.getCardLast4()
                    : "N/A";
            return new ReadOnlyStringWrapper(last4);
        });

        paymentTable.getColumns().setAll(
                List.of(idCol, amountCol, methodCol, dateCol, cardCol));
    }

    private void configureSelectionBindings() {
        var noSelection = paymentTable.getSelectionModel().selectedItemProperty().isNull();
        correctAmountButton.disableProperty().bind(noSelection);
        voidPaymentButton.disableProperty().bind(noSelection);
    }

    private void loadReservations() {
        try {
            Reservation previous = reservationCombo.getValue();
            allReservations.clear();
            allReservations.addAll(reservationService.getAllReservations());
            filterReservations(reservationSearchField.getText());

            if (previous != null) {
                reservationCombo.getItems().stream()
                        .filter(r -> r.getId() == previous.getId())
                        .findFirst()
                        .ifPresent(reservationCombo::setValue);
            }
            if (reservationCombo.getValue() == null && !reservationCombo.getItems().isEmpty()) {
                reservationCombo.setValue(reservationCombo.getItems().get(0));
            }
            refreshSelectedReservation();
        } catch (UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Load Failed", exception.getMessage());
        }
    }

    private void filterReservations(String queryText) {
        String query = queryText == null ? "" : queryText.trim().toLowerCase(Locale.ROOT);
        Reservation current = reservationCombo.getValue();

        List<Reservation> filtered = allReservations.stream()
                .filter(r -> query.isEmpty()
                        || String.valueOf(r.getId()).contains(query)
                        || String.valueOf(r.getRoomNumber()).contains(query)
                        || r.getCustomer().getName().toLowerCase(Locale.ROOT).contains(query))
                .toList();

        reservationCombo.getItems().setAll(filtered);
        if (current != null) {
            filtered.stream()
                    .filter(r -> r.getId() == current.getId())
                    .findFirst()
                    .ifPresent(reservationCombo::setValue);
        }
        if (reservationCombo.getValue() == null && !filtered.isEmpty()) {
            reservationCombo.setValue(filtered.get(0));
        }
        refreshSelectedReservation();
    }

    private void refreshSelectedReservation() {
        Reservation selected = reservationCombo.getValue();
        if (selected == null) {
            payments.clear();
            reservationInfoLabel.setText("Select a reservation to view payments.");
            resetSummary();
            return;
        }

        reservationInfoLabel.setText(String.format(
                "Reservation #%d | Customer: %s | Room #%d | Stay: %s to %s | Status: %s",
                selected.getId(),
                selected.getCustomer().getName(),
                selected.getRoomNumber(),
                DateUtil.formatDate(selected.getCheckIn()),
                DateUtil.formatDate(selected.getCheckOut()),
                selected.getStatus()));

        try {
            int reservationId = selected.getId();
            double roomCharge = selected.getTotalPrice();
            double serviceTotal = serviceOrderService.calculateServiceTotal(reservationId);
            double totalBill = Math.round((roomCharge + serviceTotal) * 100.0) / 100.0;

            List<Payment> history = paymentService.getPaymentsByReservation(reservationId);
            double totalPaid = history.stream().mapToDouble(Payment::getAmount).sum();
            double balance = paymentService.getBalance(reservationId);
            boolean paid = paymentService.isPaid(reservationId);

            payments.setAll(history);
            roomChargeValue.setText(String.format("$%.2f", roomCharge));
            extraServicesValue.setText(String.format("$%.2f", serviceTotal));
            totalBillValue.setText(String.format("$%.2f", totalBill));
            totalPaidValue.setText(String.format("$%.2f", totalPaid));
            remainingBalanceValue.setText(String.format("$%.2f", balance));

            paidStatusBadge.setText(paid ? "PAID" : "UNPAID");
            paidStatusBadge.getStyleClass().removeAll(
                    "payment-badge-paid", "payment-badge-unpaid",
                    "nb-pay-paid", "nb-pay-unpaid");
            paidStatusBadge.getStyleClass().add(
                    paid ? "payment-badge-paid" : "payment-badge-unpaid");
            paidStatusBadge.getStyleClass().add(
                    paid ? "nb-pay-paid" : "nb-pay-unpaid");

            recordPaymentButton.setDisable(
                    selected.getStatus() == ReservationStatus.CANCELLED || paid);
        } catch (RecordNotFoundException | UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Load Payments Failed", exception.getMessage());
        }
    }

    private void resetSummary() {
        roomChargeValue.setText("$0.00");
        extraServicesValue.setText("$0.00");
        totalBillValue.setText("$0.00");
        totalPaidValue.setText("$0.00");
        remainingBalanceValue.setText("$0.00");
        paidStatusBadge.setText("UNPAID");
        paidStatusBadge.getStyleClass().removeAll(
                "payment-badge-paid", "payment-badge-unpaid",
                "nb-pay-paid", "nb-pay-unpaid");
        paidStatusBadge.getStyleClass().addAll("payment-badge-unpaid", "nb-pay-unpaid");
        recordPaymentButton.setDisable(true);
    }

    private void openRecordPaymentDialog() {
        if (!canRecordPayments || !AuthorizationService.hasPermission(Permission.RECORD_PAYMENTS)) {
            AlertHelper.showErrorNeo("Unauthorized", "You are not allowed to record payments.");
            return;
        }
        Reservation selected = reservationCombo.getValue();
        if (selected == null) {
            AlertHelper.showWarningNeo("No Reservation Selected", "Please select a reservation.");
            return;
        }
        if (selected.getStatus() == ReservationStatus.CANCELLED) {
            AlertHelper.showWarningNeo(
                    "Cancelled Reservation",
                    "Payments cannot be recorded for a cancelled reservation.");
            return;
        }

        double currentBalance;
        try {
            currentBalance = paymentService.getBalance(selected.getId());
        } catch (RecordNotFoundException | UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Balance Error", exception.getMessage());
            return;
        }

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Record Payment");
        dialog.setResizable(true);
        dialog.setHeaderText(String.format(
                "Reservation #%d - %s (Remaining Balance: $%.2f)",
                selected.getId(), selected.getCustomer().getName(), currentBalance));

        ButtonType payButtonType = new ButtonType("Record Payment", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(payButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(16));

        Label balancePreview = new Label(String.format("$%.2f", currentBalance));
        balancePreview.getStyleClass().add("form-label");

        TextField amountField = new TextField(
                currentBalance > 0 ? String.format("%.2f", currentBalance) : "");
        amountField.setPromptText("Positive amount up to balance");
        amountField.setPrefWidth(220);

        ComboBox<PaymentMethod> methodCombo = new ComboBox<>(
                FXCollections.observableArrayList(PaymentMethod.CASH, PaymentMethod.CARD));
        methodCombo.setValue(PaymentMethod.CASH);
        methodCombo.setMaxWidth(Double.MAX_VALUE);

        Label cardLast4Label = new Label("Card Last 4 Digits:");
        TextField cardLast4Field = new TextField();
        cardLast4Field.setPromptText("4 digits only (e.g. 1234)");

        // Keep both nodes managed so the dialog always reserves the card row.
        // Toggling only visibility prevents the growing dialog from pushing the
        // button bar below the window edge when CARD is selected.
        cardLast4Label.setVisible(false);
        cardLast4Field.setVisible(false);

        methodCombo.valueProperty().addListener((obs, oldMethod, newMethod) -> {
            boolean isCard = newMethod == PaymentMethod.CARD;
            cardLast4Label.setVisible(isCard);
            cardLast4Field.setVisible(isCard);
            if (!isCard) {
                cardLast4Field.clear();
            }
        });

        grid.add(new Label("Remaining Balance:"), 0, 0);
        grid.add(balancePreview, 1, 0);
        grid.add(new Label("Amount ($):"), 0, 1);
        grid.add(amountField, 1, 1);
        grid.add(new Label("Payment Method:"), 0, 2);
        grid.add(methodCombo, 1, 2);
        grid.add(cardLast4Label, 0, 3);
        grid.add(cardLast4Field, 1, 3);

        dialog.getDialogPane().setContent(grid);
        AlertHelper.applyNeoBrutalist(dialog.getDialogPane());

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(payButtonType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                double amount = parseDoubleField(amountField.getText(), "Payment amount");
                PaymentMethod method = methodCombo.getValue();
                Validator.requireNotNull(method, "Payment method");

                LocalDateTime now = LocalDateTime.now();
                Payment payment = switch (method) {
                    case CASH -> new CashPayment(selected.getId(), amount, now);
                    case CARD -> new CardPayment(
                            selected.getId(), amount, now, cardLast4Field.getText());
                };

                paymentService.recordPayment(payment);
                refreshSelectedReservation();
                AlertHelper.showInfoNeo("Payment Recorded",
                        String.format("Recorded %s payment of $%.2f for reservation #%d.",
                                method, payment.getAmount(), selected.getId()));
            } catch (InvalidInputException | InvalidPaymentException
                     | RecordNotFoundException | UnauthorizedException
                     | StorageException exception) {
                AlertHelper.showErrorNeo("Payment Failed", exception.getMessage());
                event.consume();
            }
        });

        dialog.showAndWait();
    }

    private void handleCorrectAmount() {
        if (!canManagePayments || !AuthorizationService.hasPermission(Permission.MANAGE_PAYMENTS)) {
            AlertHelper.showErrorNeo("Unauthorized", "Only administrators can correct payments.");
            return;
        }
        Payment selected = paymentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarningNeo("No Payment Selected", "Please select a payment to correct.");
            return;
        }

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Correct Payment Amount");
        dialog.setResizable(true);
        dialog.setHeaderText(String.format(
                "Payment #%d (%s) for Reservation #%d",
                selected.getId(), selected.getMethod(), selected.getReservationId()));

        ButtonType saveButtonType = new ButtonType("Save Amount", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(16));

        TextField amountField = new TextField(String.format("%.2f", selected.getAmount()));
        amountField.setPrefWidth(200);

        grid.add(new Label("Current Amount:"), 0, 0);
        grid.add(new Label(String.format("$%.2f", selected.getAmount())), 1, 0);
        grid.add(new Label("Corrected Amount ($):"), 0, 1);
        grid.add(amountField, 1, 1);

        dialog.getDialogPane().setContent(grid);
        AlertHelper.applyNeoBrutalist(dialog.getDialogPane());

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveButtonType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                double correctedAmount = parseDoubleField(amountField.getText(), "Corrected amount");
                Payment corrected = switch (selected.getMethod()) {
                    case CASH -> new CashPayment(
                            selected.getId(),
                            selected.getReservationId(),
                            correctedAmount,
                            selected.getPaymentDate());
                    case CARD -> new CardPayment(
                            selected.getId(),
                            selected.getReservationId(),
                            correctedAmount,
                            selected.getPaymentDate(),
                            ((CardPayment) selected).getCardLast4());
                };

                paymentService.updatePayment(corrected);
                refreshSelectedReservation();
                AlertHelper.showInfoNeo("Payment Updated",
                        String.format("Payment #%d corrected to $%.2f.",
                                corrected.getId(), corrected.getAmount()));
            } catch (InvalidInputException | InvalidPaymentException
                     | RecordNotFoundException | UnauthorizedException
                     | StorageException exception) {
                AlertHelper.showErrorNeo("Correction Failed", exception.getMessage());
                event.consume();
            }
        });

        dialog.showAndWait();
    }

    private void handleVoidPayment() {
        if (!canManagePayments || !AuthorizationService.hasPermission(Permission.MANAGE_PAYMENTS)) {
            AlertHelper.showErrorNeo("Unauthorized", "Only administrators can void payments.");
            return;
        }
        Payment selected = paymentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarningNeo("No Payment Selected", "Please select a payment to void.");
            return;
        }

        String message = String.format(
                "VOID PAYMENT #%d?%n%nReservation: #%d%nAmount: $%.2f%nMethod: %s%n%n"
                        + "Voiding removes this payment record and restores the reservation balance.",
                selected.getId(),
                selected.getReservationId(),
                selected.getAmount(),
                selected.getMethod());

        if (!AlertHelper.confirmNeo("Confirm VOID PAYMENT", message)) {
            return;
        }

        try {
            paymentService.voidPayment(selected.getId());
            refreshSelectedReservation();
            AlertHelper.showInfoNeo("Payment Voided",
                    "Payment #" + selected.getId() + " was voided.");
        } catch (RecordNotFoundException | UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Void Failed", exception.getMessage());
        }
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

    private static double parseDoubleField(String text, String fieldName) {
        String trimmed = Validator.requireNonBlank(text, fieldName);
        try {
            return Double.parseDouble(trimmed);
        } catch (NumberFormatException exception) {
            throw new InvalidInputException(fieldName + " must be a valid number.");
        }
    }
}
