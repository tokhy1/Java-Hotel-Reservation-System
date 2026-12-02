package hotel.auth;

import hotel.exception.UnauthorizedException;
import hotel.model.User;

import java.util.Objects;

/**
 * Holds the staff member who is currently logged in.
 */
public final class Session {

    private static User currentUser;

    private Session() {
        // Utility class.
    }

    /**
     * Returns the logged-in user, or {@code null} before login.
     *
     * @return current user or {@code null}
     */
    public static User getCurrentUser() {
        return currentUser;
    }

    /**
     * Stores the logged-in user.
     *
     * @param user authenticated user
     */
    public static void setCurrentUser(User user) {
        currentUser = Objects.requireNonNull(user, "User is required.");
    }

    /**
     * Ends the current session.
     */
    public static void clear() {
        currentUser = null;
    }

    /**
     * Returns the logged-in user or throws when nobody is logged in.
     *
     * @return current user
     * @throws UnauthorizedException when there is no active session
     */
    public static User requireCurrentUser() {
        if (currentUser == null) {
            throw new UnauthorizedException("You must be logged in to perform this action.");
        }
        return currentUser;
    }
}
