package hotel.service;

import hotel.auth.PasswordUtil;
import hotel.auth.Session;
import hotel.exception.DuplicateRecordException;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.UnauthorizedException;
import hotel.model.Admin;
import hotel.model.Receptionist;
import hotel.model.User;
import hotel.model.enums.Permission;
import hotel.model.enums.Role;
import hotel.repository.Repository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserServiceTest {

    private FakeUserRepository repository;
    private UserService service;

    @BeforeEach
    void setUp() {
        Session.clear();
        repository = new FakeUserRepository();
        service = new UserService(repository);
        Session.setCurrentUser(new Admin(100, "System Administrator", "0000000000",
                "admin@hotel.local", "admin"));
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    @Test
    void adminCanAddUserAndPasswordIsHashed() {
        Receptionist user = newReceptionist("desk");

        service.addUser(user, "secret123");

        assertTrue(user.getId() > 0);
        assertNotEquals("secret123", user.getPasswordHash());
        assertEquals(32, user.getSalt().length());
        assertEquals(64, user.getPasswordHash().length());
        assertTrue(PasswordUtil.verifyPassword(
                "secret123", user.getSalt(), user.getPasswordHash()));
        assertTrue(repository.getById(user.getId()).isPresent());
    }

    @Test
    void addRejectsDuplicateUsername() {
        service.addUser(newReceptionist("alice"), "secret123");

        assertThrows(DuplicateRecordException.class,
                () -> service.addUser(newReceptionist("alice"), "secret123"));
        assertEquals(1, repository.getAll().size());
    }

    @Test
    void addRejectsShortPassword() {
        Receptionist user = newReceptionist("desk");

        assertThrows(InvalidInputException.class,
                () -> service.addUser(user, "12345"));
        assertTrue(repository.getAll().isEmpty());
    }

    @Test
    void receptionistCannotManageStaff() {
        Session.setCurrentUser(new Receptionist(200, "Receptionist", "01000000002",
                "reception@example.com", "reception"));
        Receptionist target = newReceptionist("target");

        assertThrows(UnauthorizedException.class,
                () -> service.addUser(target, "secret123"));
        assertThrows(UnauthorizedException.class, () -> service.updateUser(target));
        assertThrows(UnauthorizedException.class,
                () -> service.resetPassword(1, "secret123"));
        assertThrows(UnauthorizedException.class, () -> service.deleteUser(1));
        assertThrows(UnauthorizedException.class, service::getAllUsers);
        assertThrows(UnauthorizedException.class, () -> service.getUser(1));
    }

    @Test
    void emptySessionCannotManageStaff() {
        Session.clear();
        Receptionist target = newReceptionist("target");

        assertThrows(UnauthorizedException.class,
                () -> service.addUser(target, "secret123"));
        assertThrows(UnauthorizedException.class, service::getAllUsers);
    }

    @Test
    void updateChangesProfileAndKeepsCredentials() {
        Receptionist user = newReceptionist("desk");
        service.addUser(user, "secret123");
        String originalHash = user.getPasswordHash();
        String originalSalt = user.getSalt();

        user.setName("Front Desk");
        user.setPhone("01000000005");
        user.setEmail("frontdesk@example.com");
        user.setUsername("frontdesk");
        service.updateUser(user);

        User stored = repository.getById(user.getId()).orElseThrow();
        assertEquals("Front Desk", stored.getName());
        assertEquals("01000000005", stored.getPhone());
        assertEquals("frontdesk@example.com", stored.getEmail());
        assertEquals("frontdesk", stored.getUsername());
        assertEquals(originalHash, stored.getPasswordHash());
        assertEquals(originalSalt, stored.getSalt());
    }

    @Test
    void updatePreservesCredentialsWhenTheEditedUserHasNone() {
        Receptionist user = newReceptionist("desk");
        service.addUser(user, "secret123");
        String originalHash = user.getPasswordHash();
        String originalSalt = user.getSalt();

        Receptionist edited = new Receptionist(user.getId(), "Front Desk", "01000000005",
                "frontdesk@example.com", "frontdesk");
        service.updateUser(edited);

        User stored = repository.getById(user.getId()).orElseThrow();
        assertEquals(originalHash, stored.getPasswordHash());
        assertEquals(originalSalt, stored.getSalt());
        assertTrue(PasswordUtil.verifyPassword(
                "secret123", stored.getSalt(), stored.getPasswordHash()));
    }

    @Test
    void updateRejectsDuplicateUsername() {
        Receptionist alice = newReceptionist("alice");
        Receptionist bob = newReceptionist("bob");
        service.addUser(alice, "secret123");
        service.addUser(bob, "secret123");
        bob.setUsername("alice");

        assertThrows(DuplicateRecordException.class, () -> service.updateUser(bob));
    }

    @Test
    void updateMissingUserThrowsRecordNotFoundException() {
        Receptionist missing = new Receptionist(999, "Ghost", "01000000006",
                "ghost@example.com", "ghost");

        assertThrows(RecordNotFoundException.class, () -> service.updateUser(missing));
    }

    @Test
    void cannotChangeOwnRole() {
        Admin self = new Admin(0, "Self Admin", "01000000008",
                "self@example.com", "self_admin");
        service.addUser(self, "secret123");
        Session.setCurrentUser(self);

        Receptionist demoted = new Receptionist(self.getId(), self.getName(), self.getPhone(),
                self.getEmail(), self.getUsername());

        assertThrows(InvalidOperationException.class, () -> service.updateUser(demoted));
        assertTrue(repository.getById(self.getId()).orElseThrow() instanceof Admin);
        assertEquals(Role.ADMIN, Session.getCurrentUser().getRole());
    }

    @Test
    void selfProfileUpdateRefreshesSession() {
        Admin self = new Admin(0, "Self Admin", "01000000008",
                "self@example.com", "self_admin");
        service.addUser(self, "secret123");
        Session.setCurrentUser(self);

        Admin updated = new Admin(self.getId(), "Updated Admin", "01000000009",
                "updated@example.com", "self_admin");
        service.updateUser(updated);

        assertEquals("Updated Admin",
                repository.getById(self.getId()).orElseThrow().getName());
        assertEquals("Updated Admin", Session.getCurrentUser().getName());
        assertEquals("01000000009", Session.getCurrentUser().getPhone());
    }

    @Test
    void cannotDemoteLastAdmin() {
        Admin onlyAdmin = new Admin(0, "Only Admin", "01000000010",
                "only@example.com", "only_admin");
        service.addUser(onlyAdmin, "secret123");
        Session.setCurrentUser(staffManagerWithoutAdminRole());

        Receptionist demoted = new Receptionist(onlyAdmin.getId(), onlyAdmin.getName(),
                onlyAdmin.getPhone(), onlyAdmin.getEmail(), onlyAdmin.getUsername());

        assertThrows(InvalidOperationException.class, () -> service.updateUser(demoted));
        assertTrue(repository.getById(onlyAdmin.getId()).orElseThrow() instanceof Admin);
    }

    @Test
    void allowsDemotingAdminWhenAnotherAdminRemains() {
        Admin first = new Admin(0, "First Admin", "01000000011",
                "first@example.com", "first_admin");
        Admin second = new Admin(0, "Second Admin", "01000000012",
                "second@example.com", "second_admin");
        service.addUser(first, "secret123");
        service.addUser(second, "secret123");
        Session.setCurrentUser(first);

        Receptionist demoted = new Receptionist(second.getId(), second.getName(),
                second.getPhone(), second.getEmail(), second.getUsername());
        service.updateUser(demoted);

        assertEquals(Role.RECEPTIONIST,
                repository.getById(second.getId()).orElseThrow().getRole());
    }

    @Test
    void cannotDeleteLastAdmin() {
        Admin onlyAdmin = new Admin(0, "Only Admin", "01000000010",
                "only@example.com", "only_admin");
        service.addUser(onlyAdmin, "secret123");
        Session.setCurrentUser(staffManagerWithoutAdminRole());

        assertThrows(InvalidOperationException.class,
                () -> service.deleteUser(onlyAdmin.getId()));
        assertTrue(repository.getById(onlyAdmin.getId()).isPresent());
    }

    @Test
    void resetPasswordReplacesHashAndSalt() {
        Receptionist user = newReceptionist("desk");
        service.addUser(user, "secret123");
        String oldHash = user.getPasswordHash();
        String oldSalt = user.getSalt();

        service.resetPassword(user.getId(), "newsecret");

        User stored = repository.getById(user.getId()).orElseThrow();
        assertNotEquals(oldHash, stored.getPasswordHash());
        assertNotEquals(oldSalt, stored.getSalt());
        assertFalse(PasswordUtil.verifyPassword(
                "secret123", stored.getSalt(), stored.getPasswordHash()));
        assertTrue(PasswordUtil.verifyPassword(
                "newsecret", stored.getSalt(), stored.getPasswordHash()));
    }

    @Test
    void resetPasswordRejectsShortPassword() {
        Receptionist user = newReceptionist("desk");
        service.addUser(user, "secret123");

        assertThrows(InvalidInputException.class,
                () -> service.resetPassword(user.getId(), "12345"));
    }

    @Test
    void resetPasswordMissingUserThrowsRecordNotFoundException() {
        assertThrows(RecordNotFoundException.class,
                () -> service.resetPassword(999, "newsecret"));
    }

    @Test
    void deleteRemovesAnotherUser() {
        Receptionist user = newReceptionist("desk");
        service.addUser(user, "secret123");

        service.deleteUser(user.getId());

        assertTrue(repository.getById(user.getId()).isEmpty());
    }

    @Test
    void cannotDeleteSelf() {
        Admin secondAdmin = new Admin(0, "Second Admin", "01000000007",
                "second@example.com", "second_admin");
        service.addUser(secondAdmin, "secret123");
        Session.setCurrentUser(secondAdmin);

        assertThrows(InvalidOperationException.class,
                () -> service.deleteUser(secondAdmin.getId()));
        assertTrue(repository.getById(secondAdmin.getId()).isPresent());
    }

    @Test
    void deleteMissingUserThrowsRecordNotFoundException() {
        assertThrows(RecordNotFoundException.class, () -> service.deleteUser(999));
    }

    @Test
    void getUserReturnsEmptyForMissingUser() {
        assertTrue(service.getUser(999).isEmpty());
    }

    @Test
    void getAllUsersReturnsEveryStaffAccount() {
        service.addUser(newReceptionist("alice"), "secret123");
        service.addUser(newReceptionist("bob"), "secret123");

        assertEquals(2, service.getAllUsers().size());
    }

    private static User staffManagerWithoutAdminRole() {
        return new User(500, "Staff Manager", "01000000013",
                "manager@example.com", "staff_manager", Role.RECEPTIONIST) {
            @Override
            public Set<Permission> getPermissions() {
                return Set.of(Permission.MANAGE_STAFF);
            }
        };
    }

    private Receptionist newReceptionist(String username) {
        return new Receptionist(0, "Test Receptionist", "01000000003",
                username + "@example.com", username);
    }

    private static final class FakeUserRepository implements Repository<User> {

        private final List<User> users = new ArrayList<>();
        private int nextId = 1;

        @Override
        public void add(User user) {
            user.setId(nextId++);
            users.add(user);
        }

        @Override
        public List<User> getAll() {
            return new ArrayList<>(users);
        }

        @Override
        public Optional<User> getById(int id) {
            return users.stream()
                    .filter(user -> user.getId() == id)
                    .findFirst();
        }

        @Override
        public void update(User user) {
            for (int index = 0; index < users.size(); index++) {
                if (users.get(index).getId() == user.getId()) {
                    users.set(index, user);
                    return;
                }
            }
            throw new RecordNotFoundException(
                    "User with id " + user.getId() + " was not found.");
        }

        @Override
        public void delete(int id) {
            boolean removed = users.removeIf(user -> user.getId() == id);
            if (!removed) {
                throw new RecordNotFoundException("User with id " + id + " was not found.");
            }
        }
    }
}
