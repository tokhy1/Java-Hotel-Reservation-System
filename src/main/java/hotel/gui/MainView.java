package hotel.gui;

import hotel.AppServices;
import hotel.auth.AuthorizationService;
import hotel.auth.Session;
import hotel.model.User;
import hotel.model.enums.Permission;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Main application shell containing the sidebar navigation, top header,
 * content area, and logout control.
 */
public class MainView extends BorderPane {

    private final AppServices services;
    private final Runnable onLogout;

    private final Label sectionTitleLabel;
    private final StackPane contentContainer;
    private final VBox navContainer;
    private final List<Button> navButtons = new ArrayList<>();

    /**
     * Creates the main application shell for the currently signed-in user.
     *
     * @param services shared application services
     * @param onLogout callback invoked after the session is cleared
     */
    public MainView(AppServices services, Runnable onLogout) {
        this.services = Objects.requireNonNull(services, "AppServices is required.");
        this.onLogout = Objects.requireNonNull(onLogout, "Logout callback is required.");

        getStyleClass().add("shell-root");

        sectionTitleLabel = new Label("Dashboard");
        sectionTitleLabel.getStyleClass().addAll("section-title", "nb-section-title");

        contentContainer = new StackPane();
        contentContainer.getStyleClass().add("content-area");

        navContainer = new VBox(6);

        setLeft(buildSidebar());
        setTop(buildTopHeader());
        setCenter(contentContainer);

        populateNavigation();
    }

    private VBox buildSidebar() {
        Label brand = new Label("HOTEL SYSTEM");
        brand.getStyleClass().addAll("sidebar-brand", "nb-brand");

        Label subtitle = new Label("Front Desk & Operations");
        subtitle.getStyleClass().addAll("sidebar-subtitle", "nb-brand-sub");

        Region divider = new Region();
        divider.getStyleClass().addAll("sidebar-divider", "nb-divider");

        VBox sidebar = new VBox(10, brand, subtitle, divider, navContainer);
        sidebar.getStyleClass().addAll("sidebar", "nb-sidebar");
        VBox.setMargin(divider, new Insets(0, 0, 8, 0));
        return sidebar;
    }

    private HBox buildTopHeader() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        User currentUser = Session.getCurrentUser();
        String displayName = currentUser != null ? currentUser.getName() : "Guest";
        String displayRole = currentUser != null ? currentUser.getRole().name() : "";

        Label userNameLabel = new Label(displayName);
        userNameLabel.getStyleClass().addAll("user-name", "nb-user-name");

        Label userRoleLabel = new Label(displayRole);
        userRoleLabel.getStyleClass().addAll("user-role", "nb-user-role");

        HBox userPill = new HBox(10, userNameLabel, userRoleLabel);
        userPill.getStyleClass().addAll("user-pill", "nb-user-pill");
        userPill.setAlignment(Pos.CENTER);

        Button logoutButton = new Button("Logout");
        logoutButton.getStyleClass().addAll("logout-button", "nb-logout");
        logoutButton.setOnAction(event -> handleLogout());

        HBox header = new HBox(12, sectionTitleLabel, spacer, userPill, logoutButton);
        header.getStyleClass().addAll("top-header", "nb-header");
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private void populateNavigation() {
        navContainer.getChildren().clear();
        navButtons.clear();

        List<NavItem> items = List.of(
                new NavItem(
                        "Dashboard",
                        () -> AuthorizationService.hasPermission(Permission.VIEW_DASHBOARD),
                        () -> showView(new DashboardView(services.getReportService()))),
                new NavItem(
                        "Users",
                        () -> AuthorizationService.hasPermission(Permission.MANAGE_STAFF),
                        () -> showView(new UserView(services.getUserService()))),
                new NavItem(
                        "Customers",
                        () -> AuthorizationService.hasPermission(Permission.MANAGE_CUSTOMERS),
                        () -> showView(new CustomerView(services.getCustomerService()))),
                new NavItem(
                        "Rooms",
                        () -> Session.getCurrentUser() != null,
                        () -> showView(new RoomView(services.getRoomService()))),
                new NavItem(
                        "Reservations",
                        () -> AuthorizationService.hasPermission(Permission.MANAGE_RESERVATIONS),
                        () -> showView(new ReservationView(
                                services.getReservationService(),
                                services.getCustomerService(),
                                services.getRoomService()))),
                new NavItem(
                        "Payments",
                        () -> AuthorizationService.hasPermission(Permission.RECORD_PAYMENTS)
                                || AuthorizationService.hasPermission(Permission.MANAGE_PAYMENTS),
                        () -> showView(new PaymentView(
                                services.getPaymentService(),
                                services.getReservationService(),
                                services.getServiceOrderService()))),
                new NavItem(
                        "Check-in / Check-out",
                        () -> AuthorizationService.hasPermission(Permission.CHECK_IN_OUT),
                        () -> showView(new CheckInOutView(
                                services.getStayService(),
                                services.getReservationService(),
                                services.getPaymentService()))),
                new NavItem(
                        "Extra Services",
                        () -> AuthorizationService.hasPermission(Permission.MANAGE_SERVICE_ORDERS),
                        () -> showView(new ExtraServiceView(
                                services.getServiceOrderService(),
                                services.getReservationService())))
        );

        Button firstVisibleButton = null;
        NavItem firstVisibleItem = null;

        for (NavItem item : items) {
            if (!item.visible.getAsBoolean()) {
                continue;
            }
            Button button = new Button(item.label);
            button.getStyleClass().addAll("nav-button", "nb-nav-button");
            button.setOnAction(event -> selectNavItem(button, item));
            navContainer.getChildren().add(button);
            navButtons.add(button);

            if (firstVisibleButton == null) {
                firstVisibleButton = button;
                firstVisibleItem = item;
            }
        }

        if (firstVisibleButton != null) {
            selectNavItem(firstVisibleButton, firstVisibleItem);
        } else {
            showPlaceholder(
                    "No Accessible Modules",
                    "Your current role does not have access to any navigation modules.");
        }
    }

    private void selectNavItem(Button selectedButton, NavItem item) {
        for (Button button : navButtons) {
            button.getStyleClass().removeAll("nav-button-active", "nb-nav-active");
        }
        selectedButton.getStyleClass().addAll("nav-button-active", "nb-nav-active");
        sectionTitleLabel.setText(item.label);
        item.onSelect.run();
    }

    private void showView(Node view) {
        contentContainer.getStyleClass().remove("nb-content-active");
        if (view instanceof UserView
                || view instanceof CustomerView
                || view instanceof RoomView
                || view instanceof ReservationView
                || view instanceof PaymentView
                || view instanceof ExtraServiceView
                || view instanceof CheckInOutView
                || view instanceof DashboardView) {
            contentContainer.getStyleClass().add("nb-content-active");
        }
        contentContainer.getChildren().setAll(view);
        StackPane.setAlignment(view, Pos.TOP_LEFT);
    }

    private void showPlaceholder(String title, String description) {
        Label tag = new Label("MODULE PLACEHOLDER");
        tag.getStyleClass().add("placeholder-tag");

        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("placeholder-title");

        Label descriptionLabel = new Label(description);
        descriptionLabel.getStyleClass().add("placeholder-subtitle");

        VBox card = new VBox(12, tag, titleLabel, descriptionLabel);
        card.getStyleClass().add("content-card");
        card.setMaxWidth(640);
        card.setAlignment(Pos.TOP_LEFT);

        contentContainer.getChildren().setAll(card);
        StackPane.setAlignment(card, Pos.TOP_LEFT);
    }

    private void handleLogout() {
        Session.clear();
        onLogout.run();
    }

    /**
     * Returns the shared application services container.
     *
     * @return shared application services
     */
    protected AppServices getServices() {
        return services;
    }

    private record NavItem(String label, BooleanSupplier visible, Runnable onSelect) {
    }
}
