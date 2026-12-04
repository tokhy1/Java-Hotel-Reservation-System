package hotel.repository.jdbc;

import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.model.Admin;
import hotel.model.Receptionist;
import hotel.model.User;
import hotel.model.enums.Role;
import hotel.repository.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * SQLite persistence for staff accounts.
 *
 * <p>The repository maps the {@code role} column to {@link Admin} or
 * {@link Receptionist}. It performs no permission checks and no password
 * hashing; those rules belong to the service layer.</p>
 */
public class JdbcUserRepository implements Repository<User> {

    private static final String SELECT_COLUMNS =
            "id, name, phone, email, username, password_hash, salt, role";

    /**
     * Creates a repository that uses {@link DBConnection} for every operation.
     */
    public JdbcUserRepository() {
        // Stateless repository.
    }

    @Override
    public void add(User user) {
        Objects.requireNonNull(user, "User is required.");
        String sql = "INSERT INTO users "
                + "(name, phone, email, username, password_hash, salt, role) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {
            bindProfile(statement, user);
            statement.executeUpdate();

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (!generatedKeys.next()) {
                    throw new StorageException("Could not read the generated user id.");
                }
                user.setId(generatedKeys.getInt(1));
            }
        } catch (SQLException exception) {
            throw new StorageException(
                    "Could not add user '" + user.getUsername() + "'.", exception);
        }
    }

    @Override
    public List<User> getAll() {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM users ORDER BY id";
        List<User> users = new ArrayList<>();

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                users.add(mapUser(resultSet));
            }
            return users;
        } catch (SQLException exception) {
            throw new StorageException("Could not load users.", exception);
        }
    }

    @Override
    public Optional<User> getById(int id) {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM users WHERE id = ?";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapUser(resultSet));
                }
                return Optional.empty();
            }
        } catch (SQLException exception) {
            throw new StorageException("Could not load user with id " + id + ".", exception);
        }
    }

    @Override
    public void update(User user) {
        Objects.requireNonNull(user, "User is required.");
        String sql = "UPDATE users SET name = ?, phone = ?, email = ?, username = ?, "
                + "password_hash = ?, salt = ?, role = ? WHERE id = ?";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindProfile(statement, user);
            statement.setInt(8, user.getId());

            if (statement.executeUpdate() == 0) {
                throw new RecordNotFoundException(
                        "User with id " + user.getId() + " was not found.");
            }
        } catch (SQLException exception) {
            throw new StorageException(
                    "Could not update user with id " + user.getId() + ".", exception);
        }
    }

    @Override
    public void delete(int id) {
        String sql = "DELETE FROM users WHERE id = ?";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);

            if (statement.executeUpdate() == 0) {
                throw new RecordNotFoundException("User with id " + id + " was not found.");
            }
        } catch (SQLException exception) {
            throw new StorageException("Could not delete user with id " + id + ".", exception);
        }
    }

    private void bindProfile(PreparedStatement statement, User user) throws SQLException {
        statement.setString(1, user.getName());
        statement.setString(2, user.getPhone());
        statement.setString(3, user.getEmail());
        statement.setString(4, user.getUsername());
        statement.setString(5, user.getPasswordHash());
        statement.setString(6, user.getSalt());
        statement.setString(7, user.getRole().name());
    }

    private User mapUser(ResultSet resultSet) throws SQLException {
        int id = resultSet.getInt("id");
        String name = resultSet.getString("name");
        String phone = resultSet.getString("phone");
        String email = resultSet.getString("email");
        String username = resultSet.getString("username");
        String passwordHash = resultSet.getString("password_hash");
        String salt = resultSet.getString("salt");
        Role role = readRole(resultSet.getString("role"));

        return switch (role) {
            case ADMIN -> new Admin(id, name, phone, email, username, passwordHash, salt);
            case RECEPTIONIST ->
                    new Receptionist(id, name, phone, email, username, passwordHash, salt);
        };
    }

    private Role readRole(String value) {
        if (value == null) {
            throw new StorageException("Unknown user role 'null' in the database.");
        }
        try {
            return Role.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw new StorageException(
                    "Unknown user role '" + value + "' in the database.", exception);
        }
    }
}
