package hotel.gui;

import hotel.auth.AuthorizationService;
import hotel.auth.Session;
import hotel.exception.StorageException;
import hotel.exception.UnauthorizedException;
import hotel.model.Reservation;
import hotel.model.User;
import hotel.model.enums.Permission;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.RoomStatus;
import hotel.service.ReportService;
import hotel.util.DateUtil;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * JavaFX dashboard and reports view (Feature 09).
 */
public class DashboardView extends ScrollPane {

    private final ReportService reportService;
    private final boolean canViewDashboard;
    private final boolean canViewReports;

    private final Label totalRoomsValue = new Label("0");
    private final Label availableRoomsValue = new Label("0");
    private final Label occupiedRoomsValue = new Label("0");
    private final Label maintenanceRoomsValue = new Label("0");

    private final Label occupancyPercentValue = new Label("0.0%");
    private final ProgressBar occupancyBar = new ProgressBar(0.0);

    private final ObservableList<Reservation> todayCheckIns = FXCollections.observableArrayList();
    private final TableView<Reservation> checkInsTable = new TableView<>();

    private TreeMap<LocalDate, Double> latestRevenueMap = new TreeMap<>();
    private DatePicker revenueFromPicker;
    private DatePicker revenueToPicker;
    private StackPane chartContainer;
    private Label totalRevenueLabel;

    /**
     * Creates the dashboard view.
     *
     * @param reportService shared report service
     */
    public DashboardView(ReportService reportService) {
        this.reportService = Objects.requireNonNull(
                reportService, "ReportService is required.");
        this.canViewDashboard = AuthorizationService.hasPermission(Permission.VIEW_DASHBOARD);
        this.canViewReports = AuthorizationService.hasPermission(Permission.VIEW_REPORTS);

        setFitToWidth(true);
        getStyleClass().add("dashboard-scroll");
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        if (!canViewDashboard) {
            setContent(buildUnauthorizedCard());
            return;
        }

        VBox content = new VBox(16);
        content.setMaxWidth(Double.MAX_VALUE);
        content.getChildren().addAll(
                buildHeader(),
                buildKpiRow(),
                buildTodayCheckInsCard());

        if (canViewReports) {
            content.getChildren().add(buildRevenueCard());
        }

        setContent(content);
        refreshDashboard();
    }

    private VBox buildUnauthorizedCard() {
        Label tag = new Label("ACCESS RESTRICTED");
        tag.getStyleClass().add("placeholder-tag");

        Label title = new Label("Unauthorized Access");
        title.getStyleClass().add("placeholder-title");

        Label message = new Label(
                "You do not have permission to view the dashboard (VIEW_DASHBOARD required).");
        message.getStyleClass().add("placeholder-subtitle");

        VBox card = new VBox(12, tag, title, message);
        card.getStyleClass().add("content-card");
        card.setMaxWidth(640);
        return card;
    }

    private HBox buildHeader() {
        User currentUser = Session.getCurrentUser();
        String name = currentUser != null ? currentUser.getName() : "Staff";
        String role = currentUser != null ? currentUser.getRole().name() : "";

        Label title = new Label("Dashboard");
        title.getStyleClass().add("section-title");

        Label greeting = new Label(String.format(
                "Welcome, %s (%s) — live hotel occupancy and operations overview.",
                name, role));
        greeting.getStyleClass().add("app-subtitle");

        VBox titleBox = new VBox(4, title, greeting);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button refreshButton = new Button("Refresh Dashboard");
        refreshButton.getStyleClass().add("primary-button");
        refreshButton.setOnAction(event -> refreshDashboard());

        HBox header = new HBox(12, titleBox, spacer, refreshButton);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private HBox buildKpiRow() {
        VBox totalCard = createKpiCard("Total Rooms", totalRoomsValue, "kpi-card");
        VBox availableCard = createKpiCard("Available", availableRoomsValue, "kpi-card-available");
        VBox occupiedCard = createKpiCard("Occupied", occupiedRoomsValue, "kpi-card-occupied");
        VBox maintenanceCard = createKpiCard(
                "Maintenance", maintenanceRoomsValue, "kpi-card-maintenance");

        Label occupancyTitle = new Label("Occupancy Rate");
        occupancyTitle.getStyleClass().add("metric-label");

        occupancyPercentValue.getStyleClass().add("kpi-value");
        occupancyBar.setMaxWidth(Double.MAX_VALUE);
        occupancyBar.getStyleClass().add("occupancy-bar");

        VBox occupancyCard = new VBox(6, occupancyTitle, occupancyPercentValue, occupancyBar);
        occupancyCard.getStyleClass().add("kpi-card");
        HBox.setHgrow(occupancyCard, Priority.ALWAYS);

        HBox row = new HBox(12,
                totalCard, availableCard, occupiedCard, maintenanceCard, occupancyCard);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static VBox createKpiCard(String labelText, Label valueLabel, String styleClass) {
        Label label = new Label(labelText);
        label.getStyleClass().add("metric-label");
        valueLabel.getStyleClass().add("kpi-value");

        VBox card = new VBox(6, label, valueLabel);
        card.getStyleClass().add(styleClass);
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    private VBox buildTodayCheckInsCard() {
        Label sectionTitle = new Label("Today's Scheduled Check-ins");
        sectionTitle.getStyleClass().add("card-section-title");

        configureCheckInsTable();
        checkInsTable.setItems(todayCheckIns);
        checkInsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        checkInsTable.setPrefHeight(220);
        checkInsTable.setPlaceholder(new Label("No check-ins scheduled for today."));

        VBox card = new VBox(10, sectionTitle, checkInsTable);
        card.getStyleClass().add("table-card");
        return card;
    }

    private void configureCheckInsTable() {
        TableColumn<Reservation, Integer> idCol = new TableColumn<>("Reservation ID");
        idCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getId()));
        idCol.setMinWidth(95);
        idCol.setMaxWidth(120);

        TableColumn<Reservation, String> customerCol = new TableColumn<>("Customer");
        customerCol.setCellValueFactory(
                cell -> new ReadOnlyStringWrapper(cell.getValue().getCustomer().getName()));

        TableColumn<Reservation, Integer> roomCol = new TableColumn<>("Room");
        roomCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getRoomNumber()));
        roomCol.setMinWidth(75);
        roomCol.setMaxWidth(95);

        TableColumn<Reservation, LocalDate> checkInCol = new TableColumn<>("Check-in Date");
        checkInCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getCheckIn()));

        TableColumn<Reservation, LocalDate> checkOutCol = new TableColumn<>("Check-out Date");
        checkOutCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getCheckOut()));

        TableColumn<Reservation, ReservationStatus> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getStatus()));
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
                pill.getStyleClass().add(switch (status) {
                    case CONFIRMED -> "res-badge-confirmed";
                    case CHECKED_IN -> "res-badge-checked-in";
                    case CHECKED_OUT -> "res-badge-checked-out";
                    case CANCELLED -> "res-badge-cancelled";
                });
                setGraphic(pill);
                setText(null);
            }
        });

        checkInsTable.getColumns().setAll(List.of(
                idCol, customerCol, roomCol, checkInCol, checkOutCol, statusCol));
    }

    private VBox buildRevenueCard() {
        Label sectionTitle = new Label("Daily Revenue / Recorded Payments");
        sectionTitle.getStyleClass().add("card-section-title");

        totalRevenueLabel = new Label("Period Total: $0.00");
        totalRevenueLabel.getStyleClass().add("count-badge");

        revenueFromPicker = new DatePicker();
        revenueFromPicker.setPromptText("From date");
        revenueFromPicker.setPrefWidth(135);
        revenueFromPicker.valueProperty().addListener((obs, o, n) -> renderRevenueChart());

        revenueToPicker = new DatePicker();
        revenueToPicker.setPromptText("To date");
        revenueToPicker.setPrefWidth(135);
        revenueToPicker.valueProperty().addListener((obs, o, n) -> renderRevenueChart());

        Button clearDatesButton = new Button("Clear");
        clearDatesButton.getStyleClass().add("secondary-button");
        clearDatesButton.setOnAction(event -> {
            revenueFromPicker.setValue(null);
            revenueToPicker.setValue(null);
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox topBar = new HBox(10,
                sectionTitle, spacer,
                revenueFromPicker, revenueToPicker, clearDatesButton, totalRevenueLabel);
        topBar.setAlignment(Pos.CENTER_LEFT);

        chartContainer = new StackPane();
        chartContainer.getStyleClass().add("chart-container");
        chartContainer.setMinHeight(260);

        VBox card = new VBox(12, topBar, chartContainer);
        card.getStyleClass().add("table-card");
        return card;
    }

    private void refreshDashboard() {
        if (!canViewDashboard) {
            return;
        }
        try {
            Map<String, Long> counts = reportService.getRoomCounts();
            totalRoomsValue.setText(String.valueOf(counts.getOrDefault("TOTAL", 0L)));
            availableRoomsValue.setText(
                    String.valueOf(counts.getOrDefault(RoomStatus.AVAILABLE.name(), 0L)));
            occupiedRoomsValue.setText(
                    String.valueOf(counts.getOrDefault(RoomStatus.OCCUPIED.name(), 0L)));
            maintenanceRoomsValue.setText(
                    String.valueOf(counts.getOrDefault(RoomStatus.MAINTENANCE.name(), 0L)));

            double occupancyRate = reportService.getOccupancyRate();
            occupancyPercentValue.setText(String.format("%.1f%%", occupancyRate * 100.0));
            occupancyBar.setProgress(Math.max(0.0, Math.min(1.0, occupancyRate)));

            todayCheckIns.setAll(reportService.getTodayCheckIns());

            if (canViewReports) {
                latestRevenueMap = reportService.getRevenuePerDay();
                renderRevenueChart();
            }
        } catch (UnauthorizedException | StorageException exception) {
            AlertHelper.showError("Dashboard Refresh Failed", exception.getMessage());
        }
    }

    private void renderRevenueChart() {
        if (!canViewReports || chartContainer == null) {
            return;
        }

        LocalDate from = revenueFromPicker.getValue();
        LocalDate to = revenueToPicker.getValue();

        TreeMap<LocalDate, Double> filtered = new TreeMap<>();
        double periodTotal = 0.0;
        for (Map.Entry<LocalDate, Double> entry : latestRevenueMap.entrySet()) {
            LocalDate date = entry.getKey();
            if (from != null && date.isBefore(from)) {
                continue;
            }
            if (to != null && date.isAfter(to)) {
                continue;
            }
            filtered.put(date, entry.getValue());
            periodTotal += entry.getValue();
        }

        totalRevenueLabel.setText(String.format("Period Total: $%.2f", periodTotal));

        if (filtered.isEmpty()) {
            Label emptyLabel = new Label("No recorded payments match the selected date range.");
            emptyLabel.getStyleClass().add("empty-state-label");
            chartContainer.getChildren().setAll(emptyLabel);
            return;
        }

        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Payment Date");

        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Recorded Amount ($)");

        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Daily Revenue / Recorded Payments");
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setPrefHeight(260);

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (Map.Entry<LocalDate, Double> entry : filtered.entrySet()) {
            series.getData().add(new XYChart.Data<>(
                    DateUtil.formatDate(entry.getKey()), entry.getValue()));
        }
        chart.getData().add(series);

        chartContainer.getChildren().setAll(chart);
    }
}
