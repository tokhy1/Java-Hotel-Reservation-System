package hotel.repository.jdbc;

import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.model.DoubleRoom;
import hotel.model.Room;
import hotel.model.SingleRoom;
import hotel.model.Suite;
import hotel.model.enums.RoomStatus;
import hotel.model.enums.RoomType;
import hotel.repository.Repository;
import hotel.util.Validator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC implementation of {@link Repository} for {@link Room} records.
 */
public class JdbcRoomRepository implements Repository<Room> {

    private static final String INSERT_SQL =
            "INSERT INTO rooms (room_number, type, floor, price_per_night, status) "
                    + "VALUES (?, ?, ?, ?, ?)";
    private static final String SELECT_ALL_SQL =
            "SELECT room_number, type, floor, price_per_night, status "
                    + "FROM rooms ORDER BY room_number";
    private static final String SELECT_BY_ID_SQL =
            "SELECT room_number, type, floor, price_per_night, status "
                    + "FROM rooms WHERE room_number = ?";
    private static final String UPDATE_SQL =
            "UPDATE rooms SET type = ?, floor = ?, price_per_night = ?, status = ? "
                    + "WHERE room_number = ?";
    private static final String DELETE_SQL =
            "DELETE FROM rooms WHERE room_number = ?";

    /**
     * Creates a JDBC room repository.
     */
    public JdbcRoomRepository() {
    }

    @Override
    public void add(Room item) {
        Validator.requireNotNull(item, "Room");

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(INSERT_SQL)) {
            statement.setInt(1, item.getRoomNumber());
            statement.setString(2, item.getType().name());
            statement.setInt(3, item.getFloor());
            statement.setDouble(4, item.getPricePerNight());
            statement.setString(5, item.getStatus().name());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new StorageException(
                    "Could not save room #" + item.getRoomNumber() + ".", exception);
        }
    }

    @Override
    public List<Room> getAll() {
        List<Room> rooms = new ArrayList<>();

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_ALL_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                rooms.add(mapRow(resultSet));
            }
            return rooms;
        } catch (SQLException exception) {
            throw new StorageException("Could not load rooms.", exception);
        }
    }

    @Override
    public Optional<Room> getById(int id) {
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
            throw new StorageException("Could not load room #" + id + ".", exception);
        }
    }

    @Override
    public void update(Room item) {
        Validator.requireNotNull(item, "Room");

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPDATE_SQL)) {
            statement.setString(1, item.getType().name());
            statement.setInt(2, item.getFloor());
            statement.setDouble(3, item.getPricePerNight());
            statement.setString(4, item.getStatus().name());
            statement.setInt(5, item.getRoomNumber());

            if (statement.executeUpdate() == 0) {
                throw new RecordNotFoundException(
                        "Room #" + item.getRoomNumber() + " was not found.");
            }
        } catch (SQLException exception) {
            throw new StorageException(
                    "Could not update room #" + item.getRoomNumber() + ".", exception);
        }
    }

    @Override
    public void delete(int id) {
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(DELETE_SQL)) {
            statement.setInt(1, id);

            if (statement.executeUpdate() == 0) {
                throw new RecordNotFoundException("Room #" + id + " was not found.");
            }
        } catch (SQLException exception) {
            throw new StorageException("Could not delete room #" + id + ".", exception);
        }
    }

    private static Room mapRow(ResultSet resultSet) throws SQLException {
        int roomNumber = resultSet.getInt("room_number");
        RoomType type = readEnum(RoomType.class, resultSet.getString("type"), "room type");
        int floor = resultSet.getInt("floor");
        double pricePerNight = resultSet.getDouble("price_per_night");
        RoomStatus status = readEnum(RoomStatus.class, resultSet.getString("status"), "room status");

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
