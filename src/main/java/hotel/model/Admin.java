package hotel.model;

import hotel.model.enums.Permission;
import hotel.model.enums.Role;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Administrator account with every permission.
 */
public class Admin extends User {

    public Admin(int id, String name, String phone, String email,
                 String username, String passwordHash, String salt) {
        super(id, name, phone, email, username, passwordHash, salt, Role.ADMIN);
    }

    public Admin(int id, String name, String phone, String email, String username) {
        super(id, name, phone, email, username, Role.ADMIN);
    }

    @Override
    public Set<Permission> getPermissions() {
        return Collections.unmodifiableSet(EnumSet.allOf(Permission.class));
    }
}
