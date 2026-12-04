package hotel.auth;

import hotel.exception.InvalidInputException;
import hotel.exception.InvalidLoginException;
import hotel.model.Admin;
import hotel.model.User;
import hotel.repository.Repository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    private static final String USERNAME = "admin";
    private static final String PASSWORD = "admin123";

    private FakeUserRepository repository;
    private MutableClock clock;
    private AuthService authService;
    private Admin admin;

    @BeforeEach
    void setUp() {
        Session.clear();
        repository = new FakeUserRepository();
        clock = new MutableClock(Instant.parse("2026-12-05T10:00:00Z"));
        authService = new AuthService(repository, clock);
        admin = newAdmin(USERNAME, PASSWORD);
        repository.add(admin);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    @Test
    void logsInAndStartsSession() {
        User result = authService.login(USERNAME, PASSWORD);

        assertSame(admin, result);
        assertSame(admin, Session.getCurrentUser());
    }

    @Test
    void rejectsWrongPasswordWithoutStartingSession() {
        InvalidLoginException exception = assertThrows(InvalidLoginException.class,
                () -> authService.login(USERNAME, "wrong-password"));

        assertTrue(exception.getMessage().contains("Invalid username or password"));
        assertNull(Session.getCurrentUser());
    }

    @Test
    void unknownUserGetsTheSameMessageAsWrongPassword() {
        InvalidLoginException unknown = assertThrows(InvalidLoginException.class,
                () -> authService.login("ghost", PASSWORD));
        InvalidLoginException wrongPassword = assertThrows(InvalidLoginException.class,
                () -> authService.login(USERNAME, "wrong-password"));

        assertEquals(wrongPassword.getMessage(), unknown.getMessage());
        assertNull(Session.getCurrentUser());
    }

    @Test
    void locksUsernameAfterThreeFailedAttempts() {
        failThreeTimes(USERNAME);

        InvalidLoginException locked = assertThrows(InvalidLoginException.class,
                () -> authService.login(USERNAME, PASSWORD));

        assertTrue(locked.getMessage().contains("Too many failed login attempts"));
        assertNull(Session.getCurrentUser());
    }

    @Test
    void unlockHappensAfterThirtySeconds() {
        failThreeTimes(USERNAME);

        clock.advance(Duration.ofSeconds(29));
        assertThrows(InvalidLoginException.class,
                () -> authService.login(USERNAME, PASSWORD));

        clock.advance(Duration.ofSeconds(1));
        assertSame(admin, authService.login(USERNAME, PASSWORD));
        assertSame(admin, Session.getCurrentUser());
    }

    @Test
    void invalidLoginMessageDoesNotEchoThePassword() {
        String attemptedPassword = "super-secret-attempt";

        InvalidLoginException exception = assertThrows(InvalidLoginException.class,
                () -> authService.login(USERNAME, attemptedPassword));

        assertFalse(exception.getMessage().contains(attemptedPassword));
    }

    @Test
    void expiredLockoutStartsAFreshFailureCount() {
        failThreeTimes(USERNAME);
        clock.advance(Duration.ofSeconds(30));

        InvalidLoginException firstFailure = assertThrows(InvalidLoginException.class,
                () -> authService.login(USERNAME, "wrong-password"));
        assertTrue(firstFailure.getMessage().contains("Invalid username or password"));

        assertThrows(InvalidLoginException.class,
                () -> authService.login(USERNAME, "wrong-password"));
        assertSame(admin, authService.login(USERNAME, PASSWORD));
    }

    @Test
    void successfulLoginResetsFailedAttemptCounter() {
        assertThrows(InvalidLoginException.class,
                () -> authService.login(USERNAME, "wrong-password"));
        assertThrows(InvalidLoginException.class,
                () -> authService.login(USERNAME, "wrong-password"));

        authService.login(USERNAME, PASSWORD);

        assertThrows(InvalidLoginException.class,
                () -> authService.login(USERNAME, "wrong-password"));
        assertThrows(InvalidLoginException.class,
                () -> authService.login(USERNAME, "wrong-password"));

        assertSame(admin, authService.login(USERNAME, PASSWORD));
    }

    @Test
    void unknownUsernameAttemptsAlsoTriggerLockout() {
        failThreeTimes("ghost");

        InvalidLoginException locked = assertThrows(InvalidLoginException.class,
                () -> authService.login("ghost", "whatever"));

        assertTrue(locked.getMessage().contains("Too many failed login attempts"));
        assertSame(admin, authService.login(USERNAME, PASSWORD));
    }

    @Test
    void trimsUsernameBeforeLookup() {
        assertSame(admin, authService.login("  admin  ", PASSWORD));
    }

    @Test
    void usernameMatchIsCaseSensitive() {
        assertThrows(InvalidLoginException.class,
                () -> authService.login("Admin", PASSWORD));
    }

    @Test
    void blankCredentialsAreRejected() {
        assertThrows(InvalidInputException.class, () -> authService.login("", PASSWORD));
        assertThrows(InvalidInputException.class, () -> authService.login("   ", PASSWORD));
        assertThrows(InvalidInputException.class, () -> authService.login(USERNAME, ""));
        assertThrows(InvalidInputException.class, () -> authService.login(USERNAME, "   "));
        assertThrows(InvalidInputException.class, () -> authService.login(null, PASSWORD));
        assertThrows(InvalidInputException.class, () -> authService.login(USERNAME, null));
    }

    private void failThreeTimes(String username) {
        for (int attempt = 0; attempt < 3; attempt++) {
            assertThrows(InvalidLoginException.class,
                    () -> authService.login(username, "wrong-password"));
        }
    }

    private static Admin newAdmin(String username, String password) {
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hashPassword(password, salt);
        return new Admin(0, "System Administrator", "0000000000",
                "admin@hotel.local", username, hash, salt);
    }

    private static final class FakeUserRepository implements Repository<User> {

        private final Map<Integer, User> store = new LinkedHashMap<>();
        private int nextId = 1;

        @Override
        public void add(User item) {
            item.setId(nextId++);
            store.put(item.getId(), item);
        }

        @Override
        public List<User> getAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public Optional<User> getById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public void update(User item) {
            store.put(item.getId(), item);
        }

        @Override
        public void delete(int id) {
            store.remove(id);
        }
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
