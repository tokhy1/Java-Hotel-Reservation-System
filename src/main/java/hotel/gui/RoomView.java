package hotel.gui;

import hotel.auth.AuthorizationService;
import hotel.auth.Session;
import hotel.exception.DuplicateRecordException;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.exception.UnauthorizedException;
import hotel.model.DoubleRoom;
import hotel.model.Room;
import hotel.model.SingleRoom;
import hotel.model.Suite;
import hotel.model.enums.Permission;
import hotel.model.enums.RoomStatus;
import hotel.model.enums.RoomType;
import hotel.service.RoomService;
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
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * JavaFX management view for hotel rooms (Feature 05).
 */
public class RoomView extends VBox {

    private static final String ALL_TYPES = "All Types";
    private static final String ALL_STATUSES = "All Statuses";

    private final RoomService roomService;
    private final boolean canManageRooms;
    private final ObservableList<Room> rooms = FXCollections.observableArrayList();

    private final Label totalBadge = new Label("Total: 0");
    private final Label availableBadge = new Label("Available: 0");
    private final Label occupiedBadge = new Label("Occupied: 0");
    private final Label maintenanceBadge = new Label("Maintenance: 0");

    private final TextField roomNumberSearchField = new TextField();
    private final ComboBox<String> typeFilterCombo = new ComboBox<>();
    private final ComboBox<String> statusFilterCombo = new ComboBox<>();
    private final ToggleButton sortPriceToggle = new ToggleButton("Sort by Price");

    private final DatePicker checkInPicker = new DatePicker();
    private final DatePicker checkOutPicker = new DatePicker();
    private boolean availabilityFilterActive = false;

    private final TableView<Room> roomTable = new TableView<>();
    private final Button addButton = new Button("Add Room");
    private final Button editButton = new Button("Edit Room");
    private final Button deleteButton = new Button("Delete Room");

    /**
     * Creates the room management view.
     *
     * @param roomService shared room service
     */
    public RoomView(RoomService roomService) {
        this.roomService = Objects.requireNonNull(roomService, "RoomService is required.");
        this.canManageRooms = AuthorizationService.hasPermission(Permission.MANAGE_ROOMS);

        getStyleClass().add("nb-screen");
        setSpacing(14);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        if (Session.getCurrentUser() == null) {
            getChildren().add(buildUnauthorizedCard());
            return;
        }

        getChildren().addAll(
                buildHeader(),
                buildFilterToolbar(),
                buildAvailabilityBar(),
                buildTableCard());
        VBox.setVgrow(roomTable.getParent(), Priority.ALWAYS);

        configureSelectionBindings();
        configureAvailabilityDateListeners();
        applyFiltersAndRefresh();
    }

    private VBox buildUnauthorizedCard() {
        Label tag = new Label("ACCESS RESTRICTED");
        tag.getStyleClass().addAll("placeholder-tag", "nb-count-badge");

        Label title = new Label("Authentication Required");
        title.getStyleClass().addAll("placeholder-title", "nb-view-title");

        Label message = new Label("Please sign in to view hotel rooms.");
        message.getStyleClass().addAll("placeholder-subtitle", "nb-view-subtitle");

        VBox card = new VBox(12, tag, title, message);
        card.getStyleClass().addAll("content-card", "nb-card");
        card.setMaxWidth(640);
        return card;
    }

    private HBox buildHeader() {
        Label title = new Label("Room Management");
        title.getStyleClass().addAll("section-title", "nb-view-title");

        Label subtitle = new Label(canManageRooms
                ? "Manage room inventory, pricing, status, and date availability."
                : "Browse room inventory, status, pricing, and date availability (view-only).");
        subtitle.getStyleClass().addAll("app-subtitle", "nb-view-subtitle");
        subtitle.setWrapText(true);

        VBox titleBox = new VBox(4, title, subtitle);
        titleBox.setMinWidth(180);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        totalBadge.getStyleClass().addAll("count-badge", "nb-count-badge", "nb-stat-total");
        availableBadge.getStyleClass().addAll(
                "stat-badge-available", "nb-stat-available");
        occupiedBadge.getStyleClass().addAll(
                "stat-badge-occupied", "nb-stat-occupied");
        maintenanceBadge.getStyleClass().addAll(
                "stat-badge-maintenance", "nb-stat-maintenance");

        FlowPane statsBox = new FlowPane(8, 8,
                totalBadge, availableBadge, occupiedBadge, maintenanceBadge);
        statsBox.setAlignment(Pos.CENTER_RIGHT);
        statsBox.setPrefWrapLength(400);
        statsBox.setMaxWidth(410);

        HBox header = new HBox(12, titleBox, spacer, statsBox);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private VBox buildFilterToolbar() {
        roomNumberSearchField.setPromptText("Room #");
        roomNumberSearchField.setPrefWidth(90);
        roomNumberSearchField.getStyleClass().add("nb-field");
        roomNumberSearchField.setOnAction(event -> applyFiltersAndRefresh());

        Button searchButton = new Button("Search");
        searchButton.getStyleClass().addAll("secondary-button", "nb-btn");
        searchButton.setOnAction(event -> applyFiltersAndRefresh());

        typeFilterCombo.getItems().setAll(
                ALL_TYPES,
                RoomType.SINGLE.name(),
                RoomType.DOUBLE.name(),
                RoomType.SUITE.name());
        typeFilterCombo.setValue(ALL_TYPES);
        typeFilterCombo.setPrefWidth(112);
        typeFilterCombo.getStyleClass().add("nb-combo");
        typeFilterCombo.setOnAction(event -> applyFiltersAndRefresh());

        statusFilterCombo.getItems().setAll(
                ALL_STATUSES,
                RoomStatus.AVAILABLE.name(),
                RoomStatus.OCCUPIED.name(),
                RoomStatus.MAINTENANCE.name());
        statusFilterCombo.setValue(ALL_STATUSES);
        statusFilterCombo.setPrefWidth(122);
        statusFilterCombo.getStyleClass().add("nb-combo");
        statusFilterCombo.setOnAction(event -> applyFiltersAndRefresh());

        sortPriceToggle.getStyleClass().addAll("secondary-button", "nb-btn");
        sortPriceToggle.setOnAction(event -> applyFiltersAndRefresh());

        Button refreshButton = new Button("Refresh");
        refreshButton.getStyleClass().addAll("secondary-button", "nb-btn");
        refreshButton.setOnAction(event -> resetAndRefresh());

        FlowPane filterRow = new FlowPane(8, 8,
                roomNumberSearchField, searchButton,
                typeFilterCombo, statusFilterCombo,
                sortPriceToggle, refreshButton);
        filterRow.setAlignment(Pos.CENTER_LEFT);

        VBox toolbar = new VBox(8, filterRow);
        toolbar.getStyleClass().addAll("toolbar-bar", "nb-toolbar");

        if (canManageRooms) {
            addButton.getStyleClass().addAll("primary-button", "nb-btn", "nb-btn-primary");
            addButton.setOnAction(event -> openRoomDialog(null));

            editButton.getStyleClass().addAll("secondary-button", "nb-btn");
            editButton.setOnAction(event -> {
                Room selected = requireSelectedRoom();
                if (selected != null) {
                    openRoomDialog(selected);
                }
            });

            deleteButton.getStyleClass().addAll("danger-button", "nb-btn", "nb-btn-danger");
            deleteButton.setOnAction(event -> handleDelete());

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox actionRow = new HBox(8, spacer, addButton, editButton, deleteButton);
            actionRow.setAlignment(Pos.CENTER_RIGHT);
            toolbar.getChildren().add(actionRow);
        }

        return toolbar;
    }

    private FlowPane buildAvailabilityBar() {
        Label label = new Label("Availability Search:");
        label.getStyleClass().addAll("form-label", "nb-label");

        checkInPicker.setPromptText("Check-in");
        checkInPicker.setPrefWidth(135);
        checkInPicker.getStyleClass().add("nb-date");

        checkOutPicker.setPromptText("Check-out");
        checkOutPicker.setPrefWidth(135);
        checkOutPicker.getStyleClass().add("nb-date");

        Button checkButton = new Button("Find Available");
        checkButton.getStyleClass().addAll("secondary-button", "nb-btn");
        checkButton.setOnAction(event -> handleAvailabilitySearch());

        Button clearDatesButton = new Button("Clear Dates");
        clearDatesButton.getStyleClass().addAll("secondary-button", "nb-btn");
        clearDatesButton.setOnAction(event -> {
            availabilityFilterActive = false;
            checkInPicker.setValue(null);
            checkOutPicker.setValue(null);
            applyFiltersAndRefresh();
        });

        FlowPane bar = new FlowPane(10, 8,
                label, checkInPicker, checkOutPicker, checkButton, clearDatesButton);
        bar.getStyleClass().addAll("toolbar-bar", "nb-toolbar");
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    private VBox buildTableCard() {
        configureTableColumns();

        roomTable.setItems(rooms);
        roomTable.getStyleClass().add("nb-table");
        roomTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        roomTable.setPlaceholder(new Label("No rooms match the current filters."));
        roomTable.setRowFactory(table -> {
            TableRow<Room> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty() && canManageRooms) {
                    openRoomDialog(row.getItem());
                }
            });
            return row;
        });

        VBox card = new VBox(roomTable);
        card.getStyleClass().addAll("table-card", "nb-table-card");
        VBox.setVgrow(roomTable, Priority.ALWAYS);
        return card;
    }

    private void configureTableColumns() {
        TableColumn<Room, Integer> numberCol = new TableColumn<>("Room Number");
        numberCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getRoomNumber()));

        TableColumn<Room, RoomType> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getType()));

        TableColumn<Room, Integer> floorCol = new TableColumn<>("Floor");
        floorCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getFloor()));

        TableColumn<Room, String> priceCol = new TableColumn<>("Price per Night");
        priceCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                String.format("$%.2f", cell.getValue().getPricePerNight())));

        TableColumn<Room, RoomStatus> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getStatus()));
        statusCol.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(RoomStatus status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label pill = new Label(status.name());
                pill.getStyleClass().addAll(
                        switch (status) {
                            case AVAILABLE -> "status-badge-available";
                            case OCCUPIED -> "status-badge-occupied";
                            case MAINTENANCE -> "status-badge-maintenance";
                        },
                        switch (status) {
                            case AVAILABLE -> "nb-stat-available";
                            case OCCUPIED -> "nb-stat-occupied";
                            case MAINTENANCE -> "nb-stat-maintenance";
                        });
                setGraphic(pill);
                setText(null);
            }
        });

        roomTable.getColumns().setAll(
                List.of(numberCol, typeCol, floorCol, priceCol, statusCol));
    }

    private void configureSelectionBindings() {
        var noSelection = roomTable.getSelectionModel().selectedItemProperty().isNull();
        editButton.disableProperty().bind(noSelection);
        deleteButton.disableProperty().bind(noSelection);
    }

    private void resetAndRefresh() {
        roomNumberSearchField.clear();
        typeFilterCombo.setValue(ALL_TYPES);
        statusFilterCombo.setValue(ALL_STATUSES);
        sortPriceToggle.setSelected(false);
        availabilityFilterActive = false;
        checkInPicker.setValue(null);
        checkOutPicker.setValue(null);
        applyFiltersAndRefresh();
    }

    private void configureAvailabilityDateListeners() {
        checkInPicker.valueProperty().addListener(
                (obs, oldDate, newDate) -> clearAvailabilityFilterWhenIncomplete());
        checkOutPicker.valueProperty().addListener(
                (obs, oldDate, newDate) -> clearAvailabilityFilterWhenIncomplete());
    }

    private void clearAvailabilityFilterWhenIncomplete() {
        if (availabilityFilterActive
                && (checkInPicker.getValue() == null || checkOutPicker.getValue() == null)) {
            availabilityFilterActive = false;
            applyFiltersAndRefresh();
        }
    }

    private void handleAvailabilitySearch() {
        LocalDate checkIn = checkInPicker.getValue();
        LocalDate checkOut = checkOutPicker.getValue();
        if (checkIn == null || checkOut == null) {
            AlertHelper.showWarningNeo(
                    "Missing Dates",
                    "Please select both check-in and check-out dates.");
            return;
        }
        try {
            Validator.requireDateOrder(checkIn, checkOut);
            availabilityFilterActive = true;
            applyFiltersAndRefresh();
        } catch (InvalidInputException exception) {
            AlertHelper.showWarningNeo("Invalid Date Range", exception.getMessage());
        }
    }

    private void applyFiltersAndRefresh() {
        if (Session.getCurrentUser() == null) {
            return;
        }
        if (availabilityFilterActive
                && (checkInPicker.getValue() == null || checkOutPicker.getValue() == null)) {
            availabilityFilterActive = false;
        }
        try {
            updateStatistics();

            List<Room> baseList;
            if (availabilityFilterActive) {
                baseList = roomService.getAvailableRooms(
                        checkInPicker.getValue(), checkOutPicker.getValue());
                if (sortPriceToggle.isSelected()) {
                    Set<Integer> availableNumbers = baseList.stream()
                            .map(Room::getRoomNumber)
                            .collect(Collectors.toSet());
                    baseList = roomService.getRoomsSortedByPrice().stream()
                            .filter(room -> availableNumbers.contains(room.getRoomNumber()))
                            .toList();
                }
            } else if (sortPriceToggle.isSelected()) {
                baseList = roomService.getRoomsSortedByPrice();
            } else {
                baseList = roomService.getAllRooms();
            }

            String selectedType = typeFilterCombo.getValue();
            if (selectedType != null && !ALL_TYPES.equals(selectedType)) {
                Set<Integer> typeNumbers = roomService.getRoomsByType(RoomType.valueOf(selectedType))
                        .stream()
                        .map(Room::getRoomNumber)
                        .collect(Collectors.toSet());
                baseList = baseList.stream()
                        .filter(room -> typeNumbers.contains(room.getRoomNumber()))
                        .toList();
            }

            String selectedStatus = statusFilterCombo.getValue();
            if (selectedStatus != null && !ALL_STATUSES.equals(selectedStatus)) {
                Set<Integer> statusNumbers = roomService.getRoomsByStatus(
                                RoomStatus.valueOf(selectedStatus))
                        .stream()
                        .map(Room::getRoomNumber)
                        .collect(Collectors.toSet());
                baseList = baseList.stream()
                        .filter(room -> statusNumbers.contains(room.getRoomNumber()))
                        .toList();
            }

            String numberQuery = roomNumberSearchField.getText();
            if (numberQuery != null && !numberQuery.isBlank()) {
                int targetNumber;
                try {
                    targetNumber = Integer.parseInt(numberQuery.trim());
                    Validator.requirePositive(targetNumber, "Room number");
                } catch (NumberFormatException | InvalidInputException exception) {
                    AlertHelper.showWarningNeo(
                            "Invalid Room Number",
                            "Please enter a positive whole room number.");
                    return;
                }
                boolean exists = roomService.searchRoom(targetNumber).isPresent();
                baseList = exists
                        ? baseList.stream()
                                .filter(room -> room.getRoomNumber() == targetNumber)
                                .toList()
                        : List.of();
            }

            rooms.setAll(baseList);
        } catch (InvalidInputException | UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Room Query Failed", exception.getMessage());
        }
    }

    private void updateStatistics() {
        List<Room> allRooms = roomService.getAllRooms();
        long available = allRooms.stream()
                .filter(room -> room.getStatus() == RoomStatus.AVAILABLE)
                .count();
        long occupied = allRooms.stream()
                .filter(room -> room.getStatus() == RoomStatus.OCCUPIED)
                .count();
        long maintenance = allRooms.stream()
                .filter(room -> room.getStatus() == RoomStatus.MAINTENANCE)
                .count();

        totalBadge.setText("Total: " + allRooms.size());
        availableBadge.setText("Available: " + available);
        occupiedBadge.setText("Occupied: " + occupied);
        maintenanceBadge.setText("Maintenance: " + maintenance);
    }

    private void openRoomDialog(Room existingRoom) {
        if (!canManageRooms || !AuthorizationService.hasPermission(Permission.MANAGE_ROOMS)) {
            AlertHelper.showErrorNeo("Unauthorized", "Only administrators can manage rooms.");
            return;
        }

        boolean isEdit = existingRoom != null;
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle(isEdit ? "Edit Room" : "Add Room");
        dialog.setHeaderText(isEdit
                ? "Update room #" + existingRoom.getRoomNumber()
                : "Register a new hotel room");

        ButtonType saveButtonType = new ButtonType(
                isEdit ? "Save Changes" : "Add Room", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(16));

        TextField numberField = new TextField(
                isEdit ? String.valueOf(existingRoom.getRoomNumber()) : "");
        numberField.setPromptText("e.g. 103");
        numberField.setPrefWidth(220);
        if (isEdit) {
            numberField.setDisable(true);
        }

        TextField floorField = new TextField(
                isEdit ? String.valueOf(existingRoom.getFloor()) : "");
        floorField.setPromptText("e.g. 1");

        ComboBox<RoomType> typeCombo = new ComboBox<>(
                FXCollections.observableArrayList(
                        RoomType.SINGLE, RoomType.DOUBLE, RoomType.SUITE));
        typeCombo.setValue(isEdit ? existingRoom.getType() : RoomType.SINGLE);
        typeCombo.setMaxWidth(Double.MAX_VALUE);

        TextField priceField = new TextField(
                isEdit ? String.valueOf(existingRoom.getPricePerNight()) : "");
        priceField.setPromptText("Base nightly rate (e.g. 120.00)");

        ComboBox<RoomStatus> statusCombo = new ComboBox<>(
                FXCollections.observableArrayList(
                        RoomStatus.AVAILABLE, RoomStatus.OCCUPIED, RoomStatus.MAINTENANCE));
        statusCombo.setValue(isEdit ? existingRoom.getStatus() : RoomStatus.AVAILABLE);
        statusCombo.setMaxWidth(Double.MAX_VALUE);

        grid.add(new Label("Room Number:"), 0, 0);
        grid.add(numberField, 1, 0);
        grid.add(new Label("Floor:"), 0, 1);
        grid.add(floorField, 1, 1);
        grid.add(new Label("Room Type:"), 0, 2);
        grid.add(typeCombo, 1, 2);
        grid.add(new Label("Price per Night:"), 0, 3);
        grid.add(priceField, 1, 3);
        grid.add(new Label("Status:"), 0, 4);
        grid.add(statusCombo, 1, 4);

        dialog.getDialogPane().setContent(grid);
        AlertHelper.applyNeoBrutalist(dialog.getDialogPane());

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveButtonType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                int roomNumber = isEdit
                        ? existingRoom.getRoomNumber()
                        : parseIntField(numberField.getText(), "Room number");
                int floor = parseIntField(floorField.getText(), "Floor");
                double price = parseDoubleField(priceField.getText(), "Price per night");
                RoomType type = typeCombo.getValue();
                RoomStatus status = statusCombo.getValue();
                if (type == null || status == null) {
                    throw new InvalidInputException("Room type and status are required.");
                }

                Room model = createRoomModel(roomNumber, floor, price, type, status);
                if (isEdit) {
                    roomService.updateRoom(model);
                    applyFiltersAndRefresh();
                    AlertHelper.showInfoNeo("Room Updated",
                            "Room #" + model.getRoomNumber() + " was updated.");
                } else {
                    roomService.addRoom(model);
                    applyFiltersAndRefresh();
                    AlertHelper.showInfoNeo("Room Added",
                            "Room #" + model.getRoomNumber() + " was added.");
                }
            } catch (InvalidInputException | DuplicateRecordException
                     | RecordNotFoundException | UnauthorizedException
                     | StorageException exception) {
                AlertHelper.showErrorNeo(
                        isEdit ? "Update Failed" : "Add Room Failed",
                        exception.getMessage());
                event.consume();
            }
        });

        dialog.showAndWait();
    }

    private void handleDelete() {
        if (!canManageRooms || !AuthorizationService.hasPermission(Permission.MANAGE_ROOMS)) {
            AlertHelper.showErrorNeo("Unauthorized", "Only administrators can delete rooms.");
            return;
        }
        Room selected = requireSelectedRoom();
        if (selected == null) {
            return;
        }

        boolean confirmed = AlertHelper.confirmNeo(
                "Delete Room",
                "Delete room #" + selected.getRoomNumber() + " (" + selected.getType() + ")?");
        if (!confirmed) {
            return;
        }

        try {
            roomService.deleteRoom(selected.getRoomNumber());
            applyFiltersAndRefresh();
            AlertHelper.showInfoNeo("Room Deleted",
                    "Room #" + selected.getRoomNumber() + " was deleted.");
        } catch (InvalidOperationException | RecordNotFoundException
                 | UnauthorizedException | StorageException exception) {
            AlertHelper.showErrorNeo("Delete Failed", exception.getMessage());
        }
    }

    private Room requireSelectedRoom() {
        Room selected = roomTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarningNeo("No Room Selected", "Please select a room from the table.");
        }
        return selected;
    }

    private static Room createRoomModel(int roomNumber, int floor, double pricePerNight,
                                        RoomType type, RoomStatus status) {
        return switch (type) {
            case SINGLE -> new SingleRoom(roomNumber, floor, pricePerNight, status);
            case DOUBLE -> new DoubleRoom(roomNumber, floor, pricePerNight, status);
            case SUITE -> new Suite(roomNumber, floor, pricePerNight, status);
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
