package hotel.repository.jdbc;

import hotel.exception.InvalidInputException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.model.FoodService;
import hotel.model.LaundryService;
import hotel.model.ServiceOrder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcServiceOrderRepositoryTest {

    @TempDir
    Path tempDirectory;

    private String previousDbPath;
    private JdbcServiceOrderRepository repository;

    @BeforeEach
    void setUp() {
        previousDbPath = System.getProperty("hotel.db.path");
        System.setProperty("hotel.db.path",
                tempDirectory.resolve("service-orders-test.db").toString());
        repository = new JdbcServiceOrderRepository();
    }

    @AfterEach
    void tearDown() {
        if (previousDbPath == null) {
            System.clearProperty("hotel.db.path");
        } else {
            System.setProperty("hotel.db.path", previousDbPath);
        }
    }

    @Test
    void addsAndReadsFoodOrder() {
        ServiceOrder order = new ServiceOrder(1, FoodService.TYPE, "Lunch", 2, 30.00);

        repository.add(order);

        assertTrue(order.getId() > 0);
        Optional<ServiceOrder> loaded = repository.getById(order.getId());
        assertTrue(loaded.isPresent());
        assertEquals(1, loaded.get().getReservationId());
        assertEquals(FoodService.TYPE, loaded.get().getServiceType());
        assertEquals("Lunch", loaded.get().getItemName());
        assertEquals(2, loaded.get().getQuantity());
        assertEquals(30.00, loaded.get().getCharge());
    }

    @Test
    void addsAndReadsLaundryOrder() {
        ServiceOrder order = new ServiceOrder(2, LaundryService.TYPE, "Shirt", 3, 15.00);

        repository.add(order);

        ServiceOrder loaded = repository.getById(order.getId()).orElseThrow();
        assertEquals(2, loaded.getReservationId());
        assertEquals(LaundryService.TYPE, loaded.getServiceType());
        assertEquals("Shirt", loaded.getItemName());
        assertEquals(3, loaded.getQuantity());
        assertEquals(15.00, loaded.getCharge());
    }

    @Test
    void getByIdReturnsEmptyWhenMissing() {
        assertTrue(repository.getById(9999).isEmpty());
    }

    @Test
    void getAllReturnsSeededAndInsertedOrders() {
        repository.add(new ServiceOrder(1, LaundryService.TYPE, "Shirt", 1, 5.00));

        List<ServiceOrder> all = repository.getAll();

        assertEquals(2, all.size());
    }

    @Test
    void updatesExistingOrder() {
        ServiceOrder order = new ServiceOrder(1, FoodService.TYPE, "Lunch", 2, 30.00);
        repository.add(order);

        ServiceOrder replacement = new ServiceOrder(
                order.getId(), 1, LaundryService.TYPE, "Shirt", 3, 15.00);
        repository.update(replacement);

        ServiceOrder loaded = repository.getById(order.getId()).orElseThrow();
        assertEquals(LaundryService.TYPE, loaded.getServiceType());
        assertEquals("Shirt", loaded.getItemName());
        assertEquals(3, loaded.getQuantity());
        assertEquals(15.00, loaded.getCharge());
    }

    @Test
    void updateMissingOrderThrowsRecordNotFoundException() {
        ServiceOrder missing = new ServiceOrder(
                9999, 1, FoodService.TYPE, "Tea", 1, 1.00);

        assertThrows(RecordNotFoundException.class, () -> repository.update(missing));
    }

    @Test
    void deleteMissingOrderThrowsRecordNotFoundException() {
        assertThrows(RecordNotFoundException.class, () -> repository.delete(9999));
    }

    @Test
    void deletesOrderById() {
        ServiceOrder order = new ServiceOrder(1, FoodService.TYPE, "Tea", 1, 1.00);
        repository.add(order);

        repository.delete(order.getId());

        assertTrue(repository.getById(order.getId()).isEmpty());
    }

    @Test
    void rejectsForeignKeyViolationAsStorageException() {
        ServiceOrder orphan = new ServiceOrder(
                9999, FoodService.TYPE, "Tea", 1, 1.00);

        assertThrows(StorageException.class, () -> repository.add(orphan));
    }

    @Test
    void updateRejectsForeignKeyViolationAsStorageException() {
        ServiceOrder order = new ServiceOrder(1, FoodService.TYPE, "Tea", 1, 1.00);
        repository.add(order);
        ServiceOrder orphan = new ServiceOrder(
                order.getId(), 9999, FoodService.TYPE, "Tea", 1, 1.00);

        assertThrows(StorageException.class, () -> repository.update(orphan));
    }

    @Test
    void returnsEmptyListWhenTableIsEmpty() {
        for (ServiceOrder order : repository.getAll()) {
            repository.delete(order.getId());
        }

        assertTrue(repository.getAll().isEmpty());
    }

    @Test
    void handlesInvalidIdsAndNullInputs() {
        assertTrue(repository.getById(0).isEmpty());
        assertTrue(repository.getById(-5).isEmpty());
        assertThrows(InvalidInputException.class, () -> repository.add(null));
        assertThrows(InvalidInputException.class, () -> repository.update(null));
    }
}
