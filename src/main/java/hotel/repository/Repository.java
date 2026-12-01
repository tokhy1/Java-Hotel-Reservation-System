package hotel.repository;

import java.util.List;
import java.util.Optional;

/**
 * Shared persistence contract for every JDBC repository.
 *
 * <p>For {@code Room}, the integer identifier is the room number. Repository
 * implementations throw {@code StorageException} when a database operation
 * fails and return an empty {@link Optional} when a record does not exist.</p>
 *
 * <p>Implementations may populate generated identifiers on the object passed
 * to {@link #add(Object)} after a successful insert.</p>
 *
 * @param <T> model type persisted by the repository
 */
public interface Repository<T> {

    /**
     * Inserts a new record.
     *
     * @param item model to persist
     */
    void add(T item);

    /**
     * Returns every stored record.
     *
     * @return ordered list, never {@code null}
     */
    List<T> getAll();

    /**
     * Finds one record by its identifier.
     *
     * @param id record identifier
     * @return matching record, or an empty optional
     */
    Optional<T> getById(int id);

    /**
     * Updates an existing record.
     *
     * @param item model to update
     */
    void update(T item);

    /**
     * Deletes a record by its identifier.
     *
     * @param id record identifier
     */
    void delete(int id);
}
