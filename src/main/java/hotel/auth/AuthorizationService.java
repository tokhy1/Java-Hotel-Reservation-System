package hotel.auth;

import hotel.exception.UnauthorizedException;
import hotel.model.User;
import hotel.model.enums.Permission;

import java.util.Objects;

/**
 * Central permission checks for services and the GUI.
 */
public final class AuthorizationService {

    private AuthorizationService() {
        // Utility class.
    }

    /**
     * Requires an active session whose role holds the permission.
     *
     * @param permission required permission
     * @throws UnauthorizedException when there is no session or the role lacks
     *                               the permission
     */
    public static void check(Permission permission) {
        User user = Session.requireCurrentUser();
        Permission required = Objects.requireNonNull(permission, "Permission is required.");
        if (!user.getPermissions().contains(required)) {
            throw new UnauthorizedException(
                    "Your role is not allowed to perform this action: " + required + ".");
        }
    }

    /**
     * Checks whether the current role holds a permission without throwing.
     *
     * @param permission permission to test
     * @return {@code true} when a user is logged in and holds the permission
     */
    public static boolean hasPermission(Permission permission) {
        if (permission == null) {
            return false;
        }
        User user = Session.getCurrentUser();
        return user != null && user.getPermissions().contains(permission);
    }
}
