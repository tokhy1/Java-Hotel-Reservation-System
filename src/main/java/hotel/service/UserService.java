package hotel.service;

import hotel.auth.AuthorizationService;
import hotel.auth.PasswordUtil;
import hotel.auth.Session;
import hotel.exception.DuplicateRecordException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.model.User;
import hotel.model.enums.Permission;
import hotel.model.enums.Role;
import hotel.repository.Repository;
import hotel.util.Validator;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Staff account rules and permissions.
 *
 * <p>Every operation requires {@link Permission#MANAGE_STAFF}, so only an
 * administrator can manage staff accounts. Passwords are hashed here and only
 * the salt and hash reach the repository.</p>
 */
public class UserService {

    private final Repository<User> userRepository;

    /**
     * Creates the service.
     *
     * @param userRepository staff repository
     */
    public UserService(Repository<User> userRepository) {
        this.userRepository = Objects.requireNonNull(
                userRepository, "User repository is required.");
    }

    /**
     * Creates a staff account and stores its salted password hash.
     *
     * @param user          new staff account
     * @param plainPassword plain-text password, never stored
     */
    public void addUser(User user, String plainPassword) {
        AuthorizationService.check(Permission.MANAGE_STAFF);
        User validUser = Validator.requireNotNull(user, "User");
        String password = Validator.requireValidPassword(plainPassword);
        ensureUsernameAvailable(validUser.getUsername(), 0);

        String salt = PasswordUtil.generateSalt();
        validUser.setCredentials(PasswordUtil.hashPassword(password, salt), salt);
        userRepository.add(validUser);
    }

    /**
     * Updates a staff account's profile. Existing credentials are kept when the
     * supplied user object does not carry a hash and salt.
     *
     * <p>An administrator cannot change their own role, and the last remaining
     * administrator cannot be demoted. When the logged-in account edits its own
     * profile, the session is refreshed so permissions and displayed details
     * stay in sync.</p>
     *
     * @param user staff account with an existing id
     * @throws InvalidOperationException when changing the current user's role or
     *                                   demoting the last administrator
     */
    public void updateUser(User user) {
        AuthorizationService.check(Permission.MANAGE_STAFF);
        User validUser = Validator.requireNotNull(user, "User");
        Validator.requirePositive(validUser.getId(), "User id");
        User currentUser = Session.requireCurrentUser();

        User existing = userRepository.getById(validUser.getId())
                .orElseThrow(() -> new RecordNotFoundException(
                        "User with id " + validUser.getId() + " was not found."));
        if (currentUser.getId() == validUser.getId()
                && existing.getRole() != validUser.getRole()) {
            throw new InvalidOperationException("You cannot change your own role.");
        }
        if (existing.getRole() == Role.ADMIN
                && validUser.getRole() != Role.ADMIN
                && countAdmins() <= 1) {
            throw new InvalidOperationException(
                    "At least one administrator account must remain.");
        }
        ensureUsernameAvailable(validUser.getUsername(), validUser.getId());

        if (validUser.getPasswordHash().isBlank() || validUser.getSalt().isBlank()) {
            validUser.setCredentials(existing.getPasswordHash(), existing.getSalt());
        }
        userRepository.update(validUser);
        if (currentUser.getId() == validUser.getId()) {
            Session.setCurrentUser(validUser);
        }
    }

    /**
     * Replaces a staff member's password with a new salted hash.
     *
     * @param userId      staff identifier
     * @param newPassword new plain-text password, never stored
     */
    public void resetPassword(int userId, String newPassword) {
        AuthorizationService.check(Permission.MANAGE_STAFF);
        Validator.requirePositive(userId, "User id");
        String password = Validator.requireValidPassword(newPassword);

        User user = userRepository.getById(userId)
                .orElseThrow(() -> new RecordNotFoundException(
                        "User with id " + userId + " was not found."));
        String salt = PasswordUtil.generateSalt();
        user.setCredentials(PasswordUtil.hashPassword(password, salt), salt);
        userRepository.update(user);
    }

    /**
     * Returns every staff account.
     *
     * @return unmodifiable list ordered by the repository
     */
    public List<User> getAllUsers() {
        AuthorizationService.check(Permission.MANAGE_STAFF);
        return List.copyOf(userRepository.getAll());
    }

    /**
     * Finds a staff account by id.
     *
     * @param userId staff identifier
     * @return matching account, or empty when absent
     */
    public Optional<User> getUser(int userId) {
        AuthorizationService.check(Permission.MANAGE_STAFF);
        Validator.requirePositive(userId, "User id");
        return userRepository.getById(userId);
    }

    /**
     * Deletes a staff account. The logged-in account cannot delete itself, and
     * the last remaining administrator cannot be deleted.
     *
     * @param userId staff identifier
     * @throws InvalidOperationException when deleting the current account or the
     *                                   last administrator
     */
    public void deleteUser(int userId) {
        AuthorizationService.check(Permission.MANAGE_STAFF);
        Validator.requirePositive(userId, "User id");

        User currentUser = Session.requireCurrentUser();
        if (currentUser.getId() == userId) {
            throw new InvalidOperationException("You cannot delete your own account.");
        }

        User target = userRepository.getById(userId)
                .orElseThrow(() -> new RecordNotFoundException(
                        "User with id " + userId + " was not found."));
        if (target.getRole() == Role.ADMIN && countAdmins() <= 1) {
            throw new InvalidOperationException(
                    "Cannot delete the last administrator account.");
        }
        userRepository.delete(userId);
    }

    private long countAdmins() {
        return userRepository.getAll().stream()
                .filter(user -> user.getRole() == Role.ADMIN)
                .count();
    }

    private void ensureUsernameAvailable(String username, int excludedUserId) {
        Set<String> usernames = new HashSet<>();
        for (User user : userRepository.getAll()) {
            if (user.getId() != excludedUserId) {
                usernames.add(user.getUsername());
            }
        }
        if (usernames.contains(username)) {
            throw new DuplicateRecordException("Username '" + username + "' is already in use.");
        }
    }
}
