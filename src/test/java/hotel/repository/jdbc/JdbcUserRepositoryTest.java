package hotel.repository.jdbc;

import hotel.auth.PasswordUtil;
import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.model.Admin;
import hotel.model.Receptionist;
import hotel.model.User;
import hotel.model.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcUserRepositoryTest {

    @TempDir
    Path tempDirectory;

    private JdbcUserRepository repository;

    @BeforeEach
    void setUp() {
        System.setProperty("hotel.db.path",
                tempDirectory.resolve("users-test.db").toString());
        repository = new JdbcUserRepository();
    }

    @Test
    void addAssignsGeneratedIdAndPersistsAllFields() {
        Receptionist user = newReceptionist("alice");

        repository.add(user);

        assertTrue(user.getId() > 0);
        User stored = repository.getById(user.getId()).orElseThrow();
        assertEquals("Test Receptionist", stored.getName());
        assertEquals("01000000003", stored.getPhone());
        assertEquals("alice@example.com", stored.getEmail());
        assertEquals("alice", stored.getUsername());
        assertEquals(Role.RECEPTIONIST, stored.getRole());
        assertEquals(user.getPasswordHash(), stored.getPasswordHash());
        assertEquals(user.getSalt(), stored.getSalt());
        assertTrue(PasswordUtil.verifyPassword(
                "secret123", stored.getSalt(), stored.getPasswordHash()));
    }

    @Test
    void mapsAdminAndReceptionistRoles() {
        Admin admin = newAdmin("manager");
        Receptionist receptionist = newReceptionist("desk");

        repository.add(admin);
        repository.add(receptionist);

        User storedAdmin = repository.getById(admin.getId()).orElseThrow();
        User storedReceptionist = repository.getById(receptionist.getId()).orElseThrow();
        assertInstanceOf(Admin.class, storedAdmin);
        assertInstanceOf(Receptionist.class, storedReceptionist);
        assertEquals(Role.ADMIN, storedAdmin.getRole());
        assertEquals(Role.RECEPTIONIST, storedReceptionist.getRole());
    }

    @Test
    void getAllIncludesSeededAdminAndAddedUsersInIdOrder() {
        repository.add(newAdmin("manager"));
        repository.add(newReceptionist("desk"));

        List<User> users = repository.getAll();

        assertEquals(3, users.size());
        assertEquals("admin", users.get(0).getUsername());
        assertEquals("manager", users.get(1).getUsername());
        assertEquals("desk", users.get(2).getUsername());
    }

    @Test
    void getByIdReturnsEmptyForMissingUser() {
        assertTrue(repository.getById(9999).isEmpty());
    }

    @Test
    void updateChangesProfileAndCredentials() {
        Receptionist user = newReceptionist("alice");
        repository.add(user);

        String newSalt = PasswordUtil.generateSalt();
        user.setName("Alice Updated");
        user.setPhone("01000000005");
        user.setEmail("alice.updated@example.com");
        user.setUsername("alice_updated");
        user.setCredentials(PasswordUtil.hashPassword("newsecret", newSalt), newSalt);

        repository.update(user);

        User stored = repository.getById(user.getId()).orElseThrow();
        assertEquals("Alice Updated", stored.getName());
        assertEquals("01000000005", stored.getPhone());
        assertEquals("alice.updated@example.com", stored.getEmail());
        assertEquals("alice_updated", stored.getUsername());
        assertTrue(PasswordUtil.verifyPassword(
                "newsecret", stored.getSalt(), stored.getPasswordHash()));
        assertFalse(PasswordUtil.verifyPassword(
                "secret123", stored.getSalt(), stored.getPasswordHash()));
    }

    @Test
    void deleteRemovesUser() {
        Receptionist user = newReceptionist("alice");
        repository.add(user);

        repository.delete(user.getId());

        assertTrue(repository.getById(user.getId()).isEmpty());
        assertEquals(1, repository.getAll().size());
    }

    @Test
    void addRejectsDuplicateUsername() {
        repository.add(newReceptionist("alice"));

        assertThrows(StorageException.class,
                () -> repository.add(newReceptionist("alice")));
    }

    @Test
    void updateMissingUserThrowsRecordNotFoundException() {
        Receptionist missing = newReceptionist("ghost");
        missing.setId(9999);

        assertThrows(RecordNotFoundException.class, () -> repository.update(missing));
    }

    @Test
    void deleteMissingUserThrowsRecordNotFoundException() {
        assertThrows(RecordNotFoundException.class, () -> repository.delete(9999));
    }

    private Admin newAdmin(String username) {
        Admin user = new Admin(0, "Test Admin", "01000000004",
                username + "@example.com", username);
        String salt = PasswordUtil.generateSalt();
        user.setCredentials(PasswordUtil.hashPassword("secret123", salt), salt);
        return user;
    }

    private Receptionist newReceptionist(String username) {
        Receptionist user = new Receptionist(0, "Test Receptionist", "01000000003",
                username + "@example.com", username);
        String salt = PasswordUtil.generateSalt();
        user.setCredentials(PasswordUtil.hashPassword("secret123", salt), salt);
        return user;
    }
}
