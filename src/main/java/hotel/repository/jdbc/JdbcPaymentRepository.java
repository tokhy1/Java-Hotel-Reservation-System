package hotel.repository.jdbc;

import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.model.CardPayment;
import hotel.model.CashPayment;
import hotel.model.Payment;
import hotel.model.enums.PaymentMethod;
import hotel.repository.Repository;
import hotel.util.DateUtil;
import hotel.util.Validator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC implementation of {@link Repository} for {@link Payment} records.
 */
public class JdbcPaymentRepository implements Repository<Payment> {

    private static final String INSERT_SQL =
            "INSERT INTO payments (reservation_id, amount, method, payment_date, card_last4) "
                    + "VALUES (?, ?, ?, ?, ?)";
    private static final String SELECT_ALL_SQL =
            "SELECT id, reservation_id, amount, method, payment_date, card_last4 "
                    + "FROM payments ORDER BY id";
    private static final String SELECT_BY_ID_SQL =
            "SELECT id, reservation_id, amount, method, payment_date, card_last4 "
                    + "FROM payments WHERE id = ?";
    private static final String UPDATE_SQL =
            "UPDATE payments SET reservation_id = ?, amount = ?, method = ?, "
                    + "payment_date = ?, card_last4 = ? WHERE id = ?";
    private static final String DELETE_SQL =
            "DELETE FROM payments WHERE id = ?";

    /**
     * Creates a JDBC payment repository.
     */
    public JdbcPaymentRepository() {
    }

    @Override
    public void add(Payment item) {
        Validator.requireNotNull(item, "Payment");

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            bindPaymentFields(statement, item);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new StorageException("Could not read the generated payment id.");
                }
                item.setId(keys.getInt(1));
            }
        } catch (SQLException exception) {
            throw new StorageException("Could not save payment.", exception);
        }
    }

    @Override
    public List<Payment> getAll() {
        List<Payment> payments = new ArrayList<>();

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_ALL_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                payments.add(mapRow(resultSet));
            }
            return payments;
        } catch (SQLException exception) {
            throw new StorageException("Could not load payments.", exception);
        }
    }

    @Override
    public Optional<Payment> getById(int id) {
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
            throw new StorageException("Could not load payment #" + id + ".", exception);
        }
    }

    @Override
    public void update(Payment item) {
        Validator.requireNotNull(item, "Payment");

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPDATE_SQL)) {
            bindPaymentFields(statement, item);
            statement.setInt(6, item.getId());

            if (statement.executeUpdate() == 0) {
                throw new RecordNotFoundException(
                        "Payment #" + item.getId() + " was not found.");
            }
        } catch (SQLException exception) {
            throw new StorageException("Could not update payment #" + item.getId() + ".", exception);
        }
    }

    @Override
    public void delete(int id) {
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(DELETE_SQL)) {
            statement.setInt(1, id);

            if (statement.executeUpdate() == 0) {
                throw new RecordNotFoundException("Payment #" + id + " was not found.");
            }
        } catch (SQLException exception) {
            throw new StorageException("Could not delete payment #" + id + ".", exception);
        }
    }

    private static void bindPaymentFields(PreparedStatement statement, Payment payment)
            throws SQLException {
        statement.setInt(1, payment.getReservationId());
        statement.setDouble(2, payment.getAmount());
        statement.setString(3, payment.getMethod().name());
        statement.setString(4, DateUtil.formatDateTime(payment.getPaymentDate()));
        if (payment instanceof CardPayment cardPayment) {
            statement.setString(5, cardPayment.getCardLast4());
        } else {
            statement.setNull(5, Types.VARCHAR);
        }
    }

    private static Payment mapRow(ResultSet resultSet) throws SQLException {
        int id = resultSet.getInt("id");
        int reservationId = resultSet.getInt("reservation_id");
        double amount = resultSet.getDouble("amount");
        PaymentMethod method = readMethod(resultSet.getString("method"));
        LocalDateTime paymentDate = DateUtil.parseDateTime(resultSet.getString("payment_date"));
        String cardLast4 = resultSet.getString("card_last4");

        return switch (method) {
            case CASH -> new CashPayment(id, reservationId, amount, paymentDate);
            case CARD -> new CardPayment(id, reservationId, amount, paymentDate, cardLast4);
        };
    }

    private static PaymentMethod readMethod(String value) {
        if (value == null) {
            throw new StorageException("Unknown payment method 'null' in the database.");
        }
        try {
            return PaymentMethod.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw new StorageException(
                    "Unknown payment method '" + value + "' in the database.", exception);
        }
    }
}
