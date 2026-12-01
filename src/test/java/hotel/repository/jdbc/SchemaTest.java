package hotel.repository.jdbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchemaTest {

    @TempDir
    Path tempDirectory;

    @BeforeEach
    void useTemporaryDatabase() {
        System.setProperty("hotel.db.path",
                tempDirectory.resolve("schema-test.db").toString());
    }

    @Test
    void roomsUseRoomNumberAsPrimaryKey() throws SQLException {
        try (Connection connection = DBConnection.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("PRAGMA table_info(rooms)")) {
            boolean found = false;
            while (resultSet.next()) {
                if (resultSet.getInt("pk") == 1) {
                    found = true;
                    assertEquals("room_number", resultSet.getString("name"));
                }
            }
            assertTrue(found);
        }
    }

    @Test
    void reservationsReferenceCustomersAndRooms() throws SQLException {
        Set<String> referencedTables = foreignKeyTables("reservations");
        assertTrue(referencedTables.contains("customers"));
        assertTrue(referencedTables.contains("rooms"));
    }

    @Test
    void paymentsAndServiceOrdersReferenceReservations() throws SQLException {
        assertTrue(foreignKeyTables("payments").contains("reservations"));
        assertTrue(foreignKeyTables("service_orders").contains("reservations"));
    }

    @Test
    void tablesUseTheApprovedColumnNames() throws SQLException {
        assertEquals(Set.of("id", "name", "phone", "email", "username",
                        "password_hash", "salt", "role"),
                columnNames("users"));
        assertEquals(Set.of("id", "name", "phone", "email", "national_id", "address"),
                columnNames("customers"));
        assertEquals(Set.of("room_number", "type", "floor", "price_per_night", "status"),
                columnNames("rooms"));
        assertEquals(Set.of("id", "customer_id", "room_number", "check_in", "check_out",
                        "status", "total_price"),
                columnNames("reservations"));
        assertEquals(Set.of("id", "reservation_id", "amount", "method", "payment_date",
                        "card_last4"),
                columnNames("payments"));
        assertEquals(Set.of("id", "reservation_id", "service_type", "item_name",
                        "quantity", "charge"),
                columnNames("service_orders"));
    }

    @Test
    void defaultAdminHashMatchesTheSharedPasswordContract() throws Exception {
        String salt;
        String hash;
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT salt, password_hash FROM users WHERE username = ?")) {
            statement.setString(1, "admin");
            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());
                salt = resultSet.getString("salt");
                hash = resultSet.getString("password_hash");
            }
        }

        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        String calculated = HexFormat.of().formatHex(
                digest.digest((salt + "admin123").getBytes(StandardCharsets.UTF_8)));

        assertEquals(calculated, hash);
    }

    private Set<String> columnNames(String table) throws SQLException {
        Set<String> columns = new HashSet<>();
        try (Connection connection = DBConnection.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (resultSet.next()) {
                columns.add(resultSet.getString("name"));
            }
        }
        return columns;
    }

    private Set<String> foreignKeyTables(String table) throws SQLException {
        Set<String> referencedTables = new HashSet<>();
        try (Connection connection = DBConnection.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "PRAGMA foreign_key_list(" + table + ")")) {
            while (resultSet.next()) {
                referencedTables.add(resultSet.getString("table"));
            }
        }
        return referencedTables;
    }
}
