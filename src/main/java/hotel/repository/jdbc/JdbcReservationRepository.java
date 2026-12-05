package hotel.repository.jdbc;

import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.model.Customer;
import hotel.model.DoubleRoom;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.SingleRoom;
import hotel.model.Suite;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.RoomStatus;
import hotel.model.enums.RoomType;
import hotel.repository.Repository;
import hotel.util.DateUtil;
import hotel.util.Validator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC implementation of {@link Repository} for {@link Reservation} records.
 */
public class JdbcReservationRepository implements Repository<Reservation> {

    private static final String INSERT_SQL =
            "INSERT INTO reservations (customer_id, room_number, check_in, check_out, "
                    + "status, total_price) VALUES (?, ?, ?, ?, ?, ?)";
    private static final String BASE_SELECT_SQL =
            "SELECT r.id, r.check_in, r.check_out, r.status AS reservation_status, "
                    + "r.total_price, "
                    + "c.id AS customer_id, c.name AS customer_name, c.phone AS customer_phone, "
                    + "c.email AS customer_email, c.national_id AS customer_national_id, "
                    + "c.address AS customer_address, "
                    + "rm.room_number, rm.type AS room_type, rm.floor AS room_floor, "
                    + "rm.price_per_night, rm.status AS room_status "
                    + "FROM reservations r "
                    + "JOIN customers c ON r.customer_id = c.id "
                    + "JOIN rooms rm ON r.room_number = rm.room_number";
    private static final String SELECT_ALL_SQL = BASE_SELECT_SQL + " ORDER BY r.id";
    private static final String SELECT_BY_ID_SQL = BASE_SELECT_SQL + " WHERE r.id = ?";
    private static final String UPDATE_SQL =
            "UPDATE reservations SET customer_id = ?, room_number = ?, check_in = ?, "
                    + "check_out = ?, status = ?, total_price = ? WHERE id = ?";
    private static final String DELETE_SQL =
            "DELETE FROM reservations WHERE id = ?";

    /**
     * Creates a JDBC reservation repository.
     */
    public JdbcReservationRepository() {
    }

    @Override
    public void add(Reservation item) {
        Validator.requireNotNull(item, "Reservation");

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            bindReservationFields(statement, item);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new StorageException("Could not read the generated reservation id.");
                }
                item.setId(keys.getInt(1));
            }
        } catch (SQLException exception) {
            throw new StorageException("Could not save reservation.", exception);
        }
    }

    @Override
    public List<Reservation> getAll() {
        List<Reservation> reservations = new ArrayList<>();

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_ALL_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                reservations.add(mapRow(resultSet));
            }
            return reservations;
        } catch (SQLException exception) {
            throw new StorageException("Could not load reservations.", exception);
        }
    }

    @Override
    public Optional<Reservation> getById(int id) {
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
            throw new StorageException("Could not load reservation #" + id + ".", exception);
        }
    }

    @Override
    public void update(Reservation item) {
        Validator.requireNotNull(item, "Reservation");

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPDATE_SQL)) {
            bindReservationFields(statement, item);
            statement.setInt(7, item.getId());

            if (statement.executeUpdate() == 0) {
                throw new RecordNotFoundException(
                        "Reservation #" + item.getId() + " was not found.");
            }
        } catch (SQLException exception) {
            throw new StorageException(
                    "Could not update reservation #" + item.getId() + ".", exception);
        }
    }

    @Override
    public void delete(int id) {
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(DELETE_SQL)) {
            statement.setInt(1, id);

            if (statement.executeUpdate() == 0) {
                throw new RecordNotFoundException("Reservation #" + id + " was not found.");
            }
        } catch (SQLException exception) {
            throw new StorageException("Could not delete reservation #" + id + ".", exception);
        }
    }

    private static void bindReservationFields(PreparedStatement statement, Reservation reservation)
            throws SQLException {
        statement.setInt(1, reservation.getCustomerId());
        statement.setInt(2, reservation.getRoomNumber());
        statement.setString(3, DateUtil.formatDate(reservation.getCheckIn()));
        statement.setString(4, DateUtil.formatDate(reservation.getCheckOut()));
        statement.setString(5, reservation.getStatus().name());
        statement.setDouble(6, reservation.getTotalPrice());
    }

    private static Reservation mapRow(ResultSet resultSet) throws SQLException {
        Customer customer = new Customer(
                resultSet.getInt("customer_id"),
                resultSet.getString("customer_name"),
                resultSet.getString("customer_phone"),
                resultSet.getString("customer_email"),
                resultSet.getString("customer_national_id"),
                resultSet.getString("customer_address"));

        Room room = mapRoom(resultSet);
        LocalDate checkIn = DateUtil.parseDate(resultSet.getString("check_in"));
        LocalDate checkOut = DateUtil.parseDate(resultSet.getString("check_out"));
        ReservationStatus status = readEnum(
                ReservationStatus.class,
                resultSet.getString("reservation_status"),
                "reservation status");

        return new Reservation(
                resultSet.getInt("id"),
                customer,
                room,
                checkIn,
                checkOut,
                status,
                resultSet.getDouble("total_price"));
    }

    private static Room mapRoom(ResultSet resultSet) throws SQLException {
        int roomNumber = resultSet.getInt("room_number");
        int floor = resultSet.getInt("room_floor");
        double pricePerNight = resultSet.getDouble("price_per_night");
        RoomType type = readEnum(RoomType.class, resultSet.getString("room_type"), "room type");
        RoomStatus status = readEnum(RoomStatus.class, resultSet.getString("room_status"), "room status");

        return switch (type) {
            case SINGLE -> new SingleRoom(roomNumber, floor, pricePerNight, status);
            case DOUBLE -> new DoubleRoom(roomNumber, floor, pricePerNight, status);
            case SUITE -> new Suite(roomNumber, floor, pricePerNight, status);
        };
    }

    private static <E extends Enum<E>> E readEnum(Class<E> enumType, String value, String label) {
        if (value == null) {
            throw new StorageException("Unknown " + label + " 'null' in the database.");
        }
        try {
            return Enum.valueOf(enumType, value);
        } catch (IllegalArgumentException exception) {
            throw new StorageException(
                    "Unknown " + label + " '" + value + "' in the database.", exception);
        }
    }
}
