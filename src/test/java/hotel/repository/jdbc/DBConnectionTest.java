package hotel.repository.jdbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DBConnectionTest {

    @TempDir
    Path tempDirectory;

    @BeforeEach
    void useTemporaryDatabase() {
        System.setProperty("hotel.db.path",
                tempDirectory.resolve("hotel-test.db").toString());
    }

    @Test
    void initializesAllSixTables() throws SQLException {
        Set<String> tables = new HashSet<>();
        try (Connection connection = DBConnection.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "SELECT name FROM sqlite_master "
                             + "WHERE type = 'table' AND name NOT LIKE 'sqlite_%'")) {
            while (resultSet.next()) {
                tables.add(resultSet.getString("name"));
            }
        }

        assertEquals(Set.of("users", "customers", "rooms", "reservations",
                "payments", "service_orders"), tables);
    }

    @Test
    void enablesForeignKeysOnEveryConnection() throws SQLException {
        try (Connection connection = DBConnection.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("PRAGMA foreign_keys")) {
            assertTrue(resultSet.next());
            assertEquals(1, resultSet.getInt(1));
        }
    }

    @Test
    void createsDatabaseFile() throws SQLException {
        DBConnection.initialize();
        assertTrue(Files.exists(Paths.get(DBConnection.getDatabasePath())));
    }

    @Test
    void seedsDefaultAdmin() throws SQLException {
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT username, role, length(password_hash), length(salt) "
                             + "FROM users WHERE username = ?")) {
            statement.setString(1, "admin");
            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());
                assertEquals("admin", resultSet.getString("username"));
                assertEquals("ADMIN", resultSet.getString("role"));
                assertEquals(64, resultSet.getInt(3));
                assertEquals(32, resultSet.getInt(4));
            }
        }
    }

    @Test
    void seedsOnlyDefaultAdminAndLeavesOperationalTablesEmpty() throws SQLException {
        assertEquals(1, countRows("users"));
        assertEquals(0, countRows("rooms"));
        assertEquals(0, countRows("customers"));
        assertEquals(0, countRows("reservations"));
        assertEquals(0, countRows("payments"));
        assertEquals(0, countRows("service_orders"));
    }

    @Test
    void schemaInitializationIsIdempotent() throws SQLException {
        DBConnection.initialize();
        DBConnection.initialize();
        assertEquals(0, countRows("rooms"));
        assertEquals(1, countRows("users"));
    }

    @Test
    void rejectsDuplicateUsername() throws SQLException {
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO users "
                             + "(name, phone, email, username, password_hash, salt, role) "
                             + "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            statement.setString(1, "Duplicate Admin");
            statement.setString(2, "01000000009");
            statement.setString(3, "duplicate@example.com");
            statement.setString(4, "admin");
            statement.setString(5, "a".repeat(64));
            statement.setString(6, "b".repeat(32));
            statement.setString(7, "RECEPTIONIST");

            assertThrows(SQLException.class, statement::executeUpdate);
        }
    }

    @Test
    void rejectsReservationWithMissingCustomer() throws SQLException {
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement seedRoom = connection.prepareStatement(
                     "INSERT INTO rooms (room_number, type, floor, price_per_night, status) "
                             + "VALUES (?, ?, ?, ?, ?)");
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO reservations "
                             + "(customer_id, room_number, check_in, check_out, status, total_price) "
                             + "VALUES (?, ?, ?, ?, ?, ?)")) {
            seedRoom.setInt(1, 101);
            seedRoom.setString(2, "SINGLE");
            seedRoom.setInt(3, 1);
            seedRoom.setDouble(4, 80.00);
            seedRoom.setString(5, "AVAILABLE");
            seedRoom.executeUpdate();

            statement.setInt(1, 999);
            statement.setInt(2, 101);
            statement.setString(3, "2027-01-10");
            statement.setString(4, "2027-01-12");
            statement.setString(5, "CONFIRMED");
            statement.setDouble(6, 160.00);

            assertThrows(SQLException.class, statement::executeUpdate);
        }
    }

    @Test
    void rejectsNegativeRoomPrice() throws SQLException {
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO rooms (room_number, type, floor, price_per_night, status) "
                             + "VALUES (?, ?, ?, ?, ?)")) {
            statement.setInt(1, 999);
            statement.setString(2, "SINGLE");
            statement.setInt(3, 9);
            statement.setDouble(4, -1.00);
            statement.setString(5, "AVAILABLE");

            assertThrows(SQLException.class, statement::executeUpdate);
        }
    }

    private int countRows(String table) throws SQLException {
        try (Connection connection = DBConnection.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            assertTrue(resultSet.next());
            return resultSet.getInt(1);
        }
    }
}
