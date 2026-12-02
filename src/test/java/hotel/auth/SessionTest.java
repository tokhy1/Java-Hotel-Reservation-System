package hotel.auth;

import hotel.exception.UnauthorizedException;
import hotel.model.Admin;
import hotel.model.Receptionist;
import hotel.model.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SessionTest {

    @BeforeEach
    void setUp() {
        Session.clear();
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    @Test
    void sessionStartsEmpty() {
        assertNull(Session.getCurrentUser());
    }

    @Test
    void sessionStoresAndReturnsTheLoggedInUser() {
        User user = admin();

        Session.setCurrentUser(user);

        assertSame(user, Session.getCurrentUser());
        assertSame(user, Session.requireCurrentUser());
    }

    @Test
    void clearEndsTheSession() {
        Session.setCurrentUser(receptionist());

        Session.clear();

        assertNull(Session.getCurrentUser());
    }

    @Test
    void requireCurrentUserRejectsAnEmptySession() {
        assertThrows(UnauthorizedException.class, Session::requireCurrentUser);
    }

    @Test
    void sessionRejectsANullUser() {
        assertThrows(NullPointerException.class, () -> Session.setCurrentUser(null));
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
