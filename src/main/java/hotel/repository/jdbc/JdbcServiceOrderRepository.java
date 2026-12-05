package hotel.repository.jdbc;

import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.model.FoodService;
import hotel.model.LaundryService;
import hotel.model.ServiceOrder;
import hotel.repository.Repository;
import hotel.util.Validator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC implementation of {@link Repository} for {@link ServiceOrder} records.
 */
public class JdbcServiceOrderRepository implements Repository<ServiceOrder> {

    private static final String INSERT_SQL =
            "INSERT INTO service_orders (reservation_id, service_type, item_name, "
                    + "quantity, charge) VALUES (?, ?, ?, ?, ?)";
    private static final String SELECT_ALL_SQL =
            "SELECT id, reservation_id, service_type, item_name, quantity, charge "
                    + "FROM service_orders ORDER BY id";
    private static final String SELECT_BY_ID_SQL =
            "SELECT id, reservation_id, service_type, item_name, quantity, charge "
                    + "FROM service_orders WHERE id = ?";
    private static final String UPDATE_SQL =
            "UPDATE service_orders SET reservation_id = ?, service_type = ?, "
                    + "item_name = ?, quantity = ?, charge = ? WHERE id = ?";
    private static final String DELETE_SQL =
            "DELETE FROM service_orders WHERE id = ?";

    /**
     * Creates a JDBC service order repository.
     */
    public JdbcServiceOrderRepository() {
    }

    @Override
    public void add(ServiceOrder item) {
        Validator.requireNotNull(item, "Service order");

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            bindServiceOrderFields(statement, item);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new StorageException(
                            "Could not read the generated service order id.");
                }
                item.setId(keys.getInt(1));
            }
        } catch (SQLException exception) {
            throw new StorageException("Could not save service order.", exception);
        }
    }

    @Override
    public List<ServiceOrder> getAll() {
        List<ServiceOrder> orders = new ArrayList<>();

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_ALL_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                orders.add(mapRow(resultSet));
            }
            return orders;
        } catch (SQLException exception) {
            throw new StorageException("Could not load service orders.", exception);
        }
    }

    @Override
    public Optional<ServiceOrder> getById(int id) {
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
            throw new StorageException(
                    "Could not load service order #" + id + ".", exception);
        }
    }

    @Override
    public void update(ServiceOrder item) {
        Validator.requireNotNull(item, "Service order");

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPDATE_SQL)) {
            bindServiceOrderFields(statement, item);
            statement.setInt(6, item.getId());

            if (statement.executeUpdate() == 0) {
                throw new RecordNotFoundException(
                        "Service order #" + item.getId() + " was not found.");
            }
        } catch (SQLException exception) {
            throw new StorageException(
                    "Could not update service order #" + item.getId() + ".", exception);
        }
    }

    @Override
    public void delete(int id) {
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(DELETE_SQL)) {
            statement.setInt(1, id);

            if (statement.executeUpdate() == 0) {
                throw new RecordNotFoundException(
                        "Service order #" + id + " was not found.");
            }
        } catch (SQLException exception) {
            throw new StorageException(
                    "Could not delete service order #" + id + ".", exception);
        }
    }

    private static void bindServiceOrderFields(
            PreparedStatement statement, ServiceOrder order) throws SQLException {
        statement.setInt(1, order.getReservationId());
        statement.setString(2, order.getServiceType());
        statement.setString(3, order.getItemName());
        statement.setInt(4, order.getQuantity());
        statement.setDouble(5, order.getCharge());
    }

    private static ServiceOrder mapRow(ResultSet resultSet) throws SQLException {
        return new ServiceOrder(
                resultSet.getInt("id"),
                resultSet.getInt("reservation_id"),
                readServiceType(resultSet.getString("service_type")),
                resultSet.getString("item_name"),
                resultSet.getInt("quantity"),
                resultSet.getDouble("charge"));
    }

    private static String readServiceType(String value) {
        if (FoodService.TYPE.equals(value) || LaundryService.TYPE.equals(value)) {
            return value;
        }
        throw new StorageException(
                "Unknown service type '" + value + "' in the database.");
    }
}
