package hotel.model;

import hotel.model.enums.Permission;
import hotel.model.enums.Role;
import hotel.util.Validator;

import java.util.Objects;
import java.util.Set;

/**
 * Base class for staff accounts.
 *
 * <p>Passwords are never stored in this object. Only the salted hash and salt
 * are kept, and there is no plain-text password setter.</p>
 */
public abstract class User extends Person {

    private String username;
    private String passwordHash;
    private String salt;
    private final Role role;

    /**
     * Creates a staff account loaded from the database.
     *
     * @param id           database identifier, or {@code 0} for a new record
     * @param name         full name
     * @param phone        contact phone number
     * @param email        contact e-mail address
     * @param username     login name
     * @param passwordHash salted password hash
     * @param salt         password salt
     * @param role         staff role
     */
    protected User(int id, String name, String phone, String email,
                   String username, String passwordHash, String salt, Role role) {
        super(id, name, phone, email);
        setUsername(username);
        this.role = Objects.requireNonNull(role, "Role is required.");
        setCredentials(passwordHash, salt);
    }

    /**
     * Creates a new staff account before its password credentials are set.
     *
     * @param id       database identifier, or {@code 0} for a new record
     * @param name     full name
     * @param phone    contact phone number
     * @param email    contact e-mail address
     * @param username login name
     * @param role     staff role
     */
    protected User(int id, String name, String phone, String email,
                   String username, Role role) {
        super(id, name, phone, email);
        setUsername(username);
        this.role = Objects.requireNonNull(role, "Role is required.");
        this.passwordHash = "";
        this.salt = "";
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = Validator.requireValidUsername(username);
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getSalt() {
        return salt;
    }

    /**
     * Stores the salted credentials. The password itself is never accepted by
     * this method.
     *
     * @param passwordHash salted password hash
     * @param salt         password salt
     */
    public final void setCredentials(String passwordHash, String salt) {
        this.passwordHash = Validator.requireNonBlank(passwordHash, "Password hash");
        this.salt = Validator.requireNonBlank(salt, "Salt");
    }

    public Role getRole() {
        return role;
    }

    /**
     * Returns the permissions granted to this role.
     *
     * @return immutable permission set
     */
    public abstract Set<Permission> getPermissions();

    @Override
    public String toString() {
        return String.format("User{id=%d, name='%s', username='%s', role=%s}",
                getId(), getName(), username, role);
    }
}
