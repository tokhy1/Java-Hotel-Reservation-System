package hotel.model;

import hotel.model.enums.Permission;
import hotel.model.enums.Role;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Receptionist account with operational permissions.
 */
public class Receptionist extends User {

    private static final Set<Permission> PERMISSIONS = Collections.unmodifiableSet(
            EnumSet.of(
                    Permission.MANAGE_CUSTOMERS,
                    Permission.MANAGE_RESERVATIONS,
                    Permission.RECORD_PAYMENTS,
                    Permission.CHECK_IN_OUT,
                    Permission.MANAGE_SERVICE_ORDERS,
                    Permission.VIEW_DASHBOARD
            ));

    public Receptionist(int id, String name, String phone, String email,
                        String username, String passwordHash, String salt) {
        super(id, name, phone, email, username, passwordHash, salt, Role.RECEPTIONIST);
    }

    public Receptionist(int id, String name, String phone, String email, String username) {
        super(id, name, phone, email, username, Role.RECEPTIONIST);
    }

    @Override
    public Set<Permission> getPermissions() {
        return PERMISSIONS;
    }
}
