package hotel.auth;

import hotel.exception.InvalidLoginException;
import hotel.model.User;
import hotel.repository.Repository;
import hotel.util.Validator;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Authenticates staff accounts and starts their session.
 *
 * <p>Credentials are verified against the salted hash stored on the
 * {@link User}. A username is locked for 30 seconds after three failed
 * attempts. The counter is kept in memory and is reset by a successful login
 * or an application restart.</p>
 */
public class AuthService {

    private static final int MAX_FAILED_ATTEMPTS = 3;
    private static final Duration LOCKOUT_DURATION = Duration.ofSeconds(30);
    private static final String INVALID_CREDENTIALS_MESSAGE =
            "Invalid username or password.";
    private static final String LOCKED_MESSAGE =
            "Too many failed login attempts. Try again in "
                    + LOCKOUT_DURATION.toSeconds() + " seconds.";

    private final Repository<User> userRepository;
    private final Clock clock;
    private final Map<String, AttemptState> attempts = new HashMap<>();

    /**
     * Creates an authentication service using the system clock.
     *
     * @param userRepository repository that stores staff accounts
     */
    public AuthService(Repository<User> userRepository) {
        this(userRepository, Clock.systemUTC());
    }

    /**
     * Creates an authentication service with a custom clock for tests.
     *
     * @param userRepository repository that stores staff accounts
     * @param clock          time source used for lockout calculations
     */
    AuthService(Repository<User> userRepository, Clock clock) {
        this.userRepository = Objects.requireNonNull(
                userRepository, "User repository is required.");
        this.clock = Objects.requireNonNull(clock, "Clock is required.");
    }

    /**
     * Authenticates a staff member and starts a session.
     *
     * <p>The username is trimmed before lookup. Unknown usernames and wrong
     * passwords return the same message so the login form does not reveal
     * which accounts exist. A locked username rejects even the correct
     * password until the lockout expires.</p>
     *
     * @param username login name
     * @param password plain-text password
     * @return the authenticated user
     * @throws InvalidLoginException when the credentials are wrong or the
     *                               username is locked
     */
    public User login(String username, String password) {
        String candidate = Validator.requireNonBlank(username, "Username");
        Validator.requireNonBlank(password, "Password");

        Instant now = clock.instant();
        AttemptState state = attempts.get(candidate);
        if (state != null && state.isLocked(now)) {
            throw new InvalidLoginException(LOCKED_MESSAGE);
        }
        if (state != null && state.isExpired(now)) {
            attempts.remove(candidate);
        }

        Optional<User> match = findByUsername(candidate);
        if (match.isEmpty()
                || !PasswordUtil.verifyPassword(password, match.get().getSalt(),
                match.get().getPasswordHash())) {
            recordFailure(candidate, now);
            throw new InvalidLoginException(INVALID_CREDENTIALS_MESSAGE);
        }

        User user = match.get();
        attempts.remove(candidate);
        Session.setCurrentUser(user);
        return user;
    }

    private Optional<User> findByUsername(String username) {
        Map<String, User> usersByUsername = new HashMap<>();
        for (User user : userRepository.getAll()) {
            usersByUsername.put(user.getUsername(), user);
        }
        return Optional.ofNullable(usersByUsername.get(username));
    }

    /**
     * Counts one failed attempt and starts the lockout at the third failure.
     *
     * @param username username that failed
     * @param now      current time
     */
    private void recordFailure(String username, Instant now) {
        AttemptState state = attempts.get(username);
        if (state == null || state.isExpired(now)) {
            state = new AttemptState();
            attempts.put(username, state);
        }

        state.failures++;
        if (state.failures >= MAX_FAILED_ATTEMPTS) {
            state.lockedUntil = now.plus(LOCKOUT_DURATION);
        }
    }

    /**
     * Tracks consecutive failures and the end of a lockout for one username.
     */
    private static final class AttemptState {

        private int failures;
        private Instant lockedUntil;

        private boolean isLocked(Instant now) {
            return lockedUntil != null && now.isBefore(lockedUntil);
        }

        private boolean isExpired(Instant now) {
            return lockedUntil != null && !now.isBefore(lockedUntil);
        }
    }
}
