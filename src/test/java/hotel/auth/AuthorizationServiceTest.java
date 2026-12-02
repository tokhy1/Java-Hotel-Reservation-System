package hotel.auth;

import hotel.exception.UnauthorizedException;
import hotel.model.Admin;
import hotel.model.Receptionist;
import hotel.model.User;
import hotel.model.enums.Permission;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthorizationServiceTest {

    @BeforeEach
    void setUp() {
        Session.clear();
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    @Test
    void adminHoldsEveryPermission() {
        User admin = admin();

        assertEquals(EnumSet.allOf(Permission.class), admin.getPermissions());
    }

    @Test
    void receptionistHoldsOnlyOperationalPermissions() {
        User receptionist = receptionist();

        assertEquals(Set.of(
                Permission.MANAGE_CUSTOMERS,
                Permission.MANAGE_RESERVATIONS,
                Permission.RECORD_PAYMENTS,
                Permission.CHECK_IN_OUT,
                Permission.MANAGE_SERVICE_ORDERS,
                Permission.VIEW_DASHBOARD
        ), receptionist.getPermissions());
    }

    @Test
    void checkRejectsAnEmptySession() {
        assertThrows(UnauthorizedException.class,
                () -> AuthorizationService.check(Permission.VIEW_DASHBOARD));
    }

    @Test
    void checkRejectsAPermissionTheRoleDoesNotHold() {
        Session.setCurrentUser(receptionist());

        assertThrows(UnauthorizedException.class,
                () -> AuthorizationService.check(Permission.MANAGE_STAFF));
    }

    @Test
    void checkAllowsAPermissionTheRoleHolds() {
        Session.setCurrentUser(receptionist());

        assertDoesNotThrow(() -> AuthorizationService.check(Permission.MANAGE_CUSTOMERS));
    }

    @Test
    void adminPassesEveryPermissionCheck() {
        Session.setCurrentUser(admin());

        for (Permission permission : Permission.values()) {
            assertDoesNotThrow(() -> AuthorizationService.check(permission));
        }
    }

    @Test
    void hasPermissionIsFalseWithoutASession() {
        assertFalse(AuthorizationService.hasPermission(Permission.VIEW_DASHBOARD));
    }

    @Test
    void hasPermissionReflectsTheCurrentRole() {
        Session.setCurrentUser(receptionist());

        assertTrue(AuthorizationService.hasPermission(Permission.CHECK_IN_OUT));
        assertFalse(AuthorizationService.hasPermission(Permission.VIEW_REPORTS));
    }

    private User admin() {
        return new Admin(1, "System Administrator", "0000000000",
                "admin@hotel.local", "admin");
    }

    private User receptionist() {
        return new Receptionist(2, "Receptionist", "01000000002",
                "reception@hotel.local", "reception");
    }
}
