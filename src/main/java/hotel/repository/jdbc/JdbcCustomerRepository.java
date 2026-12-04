package hotel.repository.jdbc;

import hotel.exception.StorageException;
import hotel.model.Customer;
import hotel.repository.Repository;
import hotel.util.Validator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC implementation of {@link Repository} for {@link Customer} records.
 */
public class JdbcCustomerRepository implements Repository<Customer> {

    private static final String INSERT_SQL =
            "INSERT INTO customers (name, phone, email, national_id, address) "
                    + "VALUES (?, ?, ?, ?, ?)";
    private static final String SELECT_ALL_SQL =
            "SELECT id, name, phone, email, national_id, address "
                    + "FROM customers ORDER BY id";
    private static final String SELECT_BY_ID_SQL =
            "SELECT id, name, phone, email, national_id, address "
                    + "FROM customers WHERE id = ?";
    private static final String UPDATE_SQL =
            "UPDATE customers SET name = ?, phone = ?, email = ?, national_id = ?, "
                    + "address = ? WHERE id = ?";
    private static final String DELETE_SQL =
            "DELETE FROM customers WHERE id = ?";

    /**
     * Creates a JDBC customer repository.
     */
    public JdbcCustomerRepository() {
    }

    @Override
    public void add(Customer item) {
        Validator.requireNotNull(item, "Customer");

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            bindCustomerFields(statement, item);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    item.setId(keys.getInt(1));
                }
            }
        } catch (SQLException exception) {
            throw new StorageException("Could not save customer.", exception);
        }
    }

    @Override
    public List<Customer> getAll() {
        List<Customer> customers = new ArrayList<>();

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_ALL_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                customers.add(mapRow(resultSet));
            }
            return customers;
        } catch (SQLException exception) {
            throw new StorageException("Could not load customers.", exception);
        }
    }

    @Override
    public Optional<Customer> getById(int id) {
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_BY_ID_SQL)) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapRow(resultSet));
                }
                return Optional.empty();
            }
        } catch (SQLException exception) {
            throw new StorageException("Could not load customer #" + id + ".", exception);
        }
    }

    @Override
    public void update(Customer item) {
        Validator.requireNotNull(item, "Customer");

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPDATE_SQL)) {
            bindCustomerFields(statement, item);
            statement.setInt(6, item.getId());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new StorageException(
                    "Could not update customer #" + item.getId() + ".", exception);
        }
    }

    @Override
    public void delete(int id) {
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(DELETE_SQL)) {
            statement.setInt(1, id);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new StorageException("Could not delete customer #" + id + ".", exception);
        }
    }

    private static void bindCustomerFields(PreparedStatement statement, Customer customer)
            throws SQLException {
        statement.setString(1, customer.getName());
        statement.setString(2, customer.getPhone());
        statement.setString(3, customer.getEmail());
        statement.setString(4, customer.getNationalId());
        if (customer.getAddress() == null) {
            statement.setNull(5, Types.VARCHAR);
        } else {
            statement.setString(5, customer.getAddress());
        }
    }

    private static Customer mapRow(ResultSet resultSet) throws SQLException {
        return new Customer(
                resultSet.getInt("id"),
                resultSet.getString("name"),
                resultSet.getString("phone"),
                resultSet.getString("email"),
                resultSet.getString("national_id"),
                resultSet.getString("address"));
    }
}
