package hotel.service;

import hotel.auth.Session;
import hotel.exception.DuplicateRecordException;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.UnauthorizedException;
import hotel.model.Customer;
import hotel.model.Receptionist;
import hotel.model.Reservation;
import hotel.model.SingleRoom;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.RoomStatus;
import hotel.repository.Repository;
import hotel.repository.jdbc.JdbcCustomerRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CustomerServiceTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2026, 12, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2026, 12, 12);

    @TempDir
    Path tempDirectory;

    private String previousDbPath;
    private InMemoryRepository<Reservation> reservationRepository;
    private CustomerService customerService;
    private Receptionist receptionist;

    @BeforeEach
    void setUp() {
        previousDbPath = System.getProperty("hotel.db.path");
        System.setProperty("hotel.db.path",
                tempDirectory.resolve("customers-test.db").toString());

        reservationRepository = new InMemoryRepository<>();
        customerService = new CustomerService(
                new JdbcCustomerRepository(), reservationRepository);

        receptionist = new Receptionist(
                2, "Front Desk", "01000000001", "desk@hotel.local", "desk");
        Session.setCurrentUser(receptionist);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
        if (previousDbPath == null) {
            System.clearProperty("hotel.db.path");
        } else {
            System.setProperty("hotel.db.path", previousDbPath);
        }
    }

    @Test
    void addsCustomerAndAssignsGeneratedId() {
        Customer customer = newCustomer("N-2001", "Mona Fathy", "01000000011", "mona@example.com");

        customerService.addCustomer(customer);

        assertTrue(customer.getId() > 0);
        Optional<Customer> loaded = customerService.getCustomer(customer.getId());
        assertTrue(loaded.isPresent());
        assertEquals("Mona Fathy", loaded.get().getName());
        assertEquals("01000000011", loaded.get().getPhone());
        assertEquals("mona@example.com", loaded.get().getEmail());
        assertEquals("N-2001", loaded.get().getNationalId());
        assertEquals("Cairo", loaded.get().getAddress());
    }

    @Test
    void storesCustomerWithoutAddress() {
        Customer customer = new Customer(
                0, "Nour Adel", "01000000012", "nour@example.com", "N-2002", null);

        customerService.addCustomer(customer);

        Customer loaded = customerService.getCustomer(customer.getId()).orElseThrow();
        assertNull(loaded.getAddress());
    }

    @Test
    void rejectsDuplicateNationalId() {
        customerService.addCustomer(
                newCustomer("N-2003", "Mona Fathy", "01000000013", "mona@example.com"));

        DuplicateRecordException exception = assertThrows(DuplicateRecordException.class,
                () -> customerService.addCustomer(
                        newCustomer("N-2003", "Other Guest", "01000000014", "other@example.com")));

        assertTrue(exception.getMessage().contains("N-2003"));
        assertEquals(1, countByNationalId("N-2003"));
    }

    @Test
    void rejectsNationalIdAlreadyStoredInTheDatabase() {
        new JdbcCustomerRepository().add(
                newCustomer("A1234567", "Alice Hassan", "01000000001", "alice@example.com"));
        CustomerService reloadedService = new CustomerService(
                new JdbcCustomerRepository(), reservationRepository);

        assertThrows(DuplicateRecordException.class,
                () -> reloadedService.addCustomer(
                        newCustomer("A1234567", "Ali Hassan", "01000000015", "ali@example.com")));
    }

    @Test
    void rejectsDuplicateNationalIdWhenUpdating() {
        Customer first = newCustomer("N-2004", "Mona Fathy", "01000000016", "mona@example.com");
        Customer second = newCustomer("N-2005", "Khaled Mostafa", "01000000017", "khaled@example.com");
        customerService.addCustomer(first);
        customerService.addCustomer(second);

        second.setNationalId("N-2004");
        assertThrows(DuplicateRecordException.class,
                () -> customerService.updateCustomer(second));

        assertEquals("N-2005", customerService.getCustomer(second.getId()).orElseThrow()
                .getNationalId());
    }

    @Test
    void updatesCustomerDetailsAndKeepsOwnNationalId() {
        Customer customer = newCustomer("N-2006", "Mona Fathy", "01000000018", "mona@example.com");
        customerService.addCustomer(customer);

        customer.setName("Mona Fathy Ahmed");
        customer.setPhone("01000000099");
        customer.setEmail("mona.ahmed@example.com");
        customer.setAddress("Alexandria");
        customerService.updateCustomer(customer);

        Customer loaded = customerService.getCustomer(customer.getId()).orElseThrow();
        assertEquals("Mona Fathy Ahmed", loaded.getName());
        assertEquals("01000000099", loaded.getPhone());
        assertEquals("mona.ahmed@example.com", loaded.getEmail());
        assertEquals("Alexandria", loaded.getAddress());
        assertEquals("N-2006", loaded.getNationalId());
    }

    @Test
    void searchesByNamePhoneAndNationalIdIgnoringCase() {
        customerService.addCustomer(
                newCustomer("N-3001", "Mona Fathy", "01000000021", "mona@example.com"));
        customerService.addCustomer(
                newCustomer("N-3002", "Khaled Mostafa", "01100000022", "khaled@example.com"));

        List<Customer> byName = customerService.search("mona");
        assertEquals(1, byName.size());
        assertEquals("N-3001", byName.get(0).getNationalId());

        assertEquals(1, customerService.search("MONA").size());
        assertEquals(1, customerService.search("01100000022").size());
        assertEquals(1, customerService.search("n-3002").size());
        assertEquals("N-3002", customerService.search("n-3002").get(0).getNationalId());
        assertTrue(customerService.search("nobody").isEmpty());
    }

    @Test
    void blankSearchReturnsEveryCustomer() {
        customerService.addCustomer(
                newCustomer("N-3003", "Mona Fathy", "01000000023", "mona@example.com"));

        int total = customerService.getAllCustomers().size();

        assertEquals(total, customerService.search(null).size());
        assertEquals(total, customerService.search("   ").size());
    }

    @Test
    void blocksDeletingCustomerWithReservation() {
        Customer customer = newCustomer("N-4001", "Mona Fathy", "01000000031", "mona@example.com");
        customerService.addCustomer(customer);
        reservationRepository.seed(7, new Reservation(
                7, customer, new SingleRoom(101, 1, 100.00, RoomStatus.AVAILABLE),
                CHECK_IN, CHECK_OUT, ReservationStatus.CONFIRMED, 200.00));

        InvalidOperationException exception = assertThrows(InvalidOperationException.class,
                () -> customerService.deleteCustomer(customer.getId()));

        assertTrue(exception.getMessage().contains("reservation #7"));
        assertTrue(customerService.getCustomer(customer.getId()).isPresent());
    }

    @Test
    void deletesCustomerWithoutReservation() {
        Customer customer = newCustomer("N-4002", "Omar Adel", "01000000032", "omar@example.com");
        customerService.addCustomer(customer);
        int customerId = customer.getId();

        customerService.deleteCustomer(customerId);

        assertTrue(customerService.getCustomer(customerId).isEmpty());
        assertEquals(0, countByNationalId("N-4002"));
    }

    @Test
    void requiresAuthenticatedSessionForReadsAndWrites() {
        Session.clear();

        assertThrows(UnauthorizedException.class, () -> customerService.getAllCustomers());
        assertThrows(UnauthorizedException.class, () -> customerService.getCustomer(1));
        assertThrows(UnauthorizedException.class, () -> customerService.search("mona"));
        assertThrows(UnauthorizedException.class, () -> customerService.addCustomer(
                newCustomer("N-5001", "Mona Fathy", "01000000041", "mona@example.com")));
        assertThrows(UnauthorizedException.class, () -> customerService.deleteCustomer(1));
    }

    @Test
    void rejectsInvalidInputAndMissingRecords() {
        assertThrows(InvalidInputException.class, () -> customerService.addCustomer(null));
        assertThrows(InvalidInputException.class, () -> customerService.updateCustomer(null));
        assertThrows(InvalidInputException.class, () -> customerService.getCustomer(0));
        assertThrows(InvalidInputException.class, () -> customerService.deleteCustomer(0));
        assertThrows(RecordNotFoundException.class, () -> customerService.deleteCustomer(9999));
        assertThrows(RecordNotFoundException.class, () -> customerService.updateCustomer(
                new Customer(9999, "Ghost Guest", "01000000042", "ghost@example.com",
                        "N-5002", "Cairo")));
        assertTrue(customerService.getCustomer(9999).isEmpty());
    }

    private int countByNationalId(String nationalId) {
        int count = 0;
        for (Customer customer : customerService.getAllCustomers()) {
            if (customer.getNationalId().equalsIgnoreCase(nationalId)) {
                count++;
            }
        }
        return count;
    }

    private static Customer newCustomer(String nationalId, String name,
                                        String phone, String email) {
        return new Customer(0, name, phone, email, nationalId, "Cairo");
    }

    /**
     * Stand-in for the reservation repository.
     *
     * <p>The real {@code JdbcReservationRepository} belongs to feature 6 and is
     * still an empty stub on this branch, so the customer rules are tested
     * against this in-memory store.</p>
     */
    private static final class InMemoryRepository<T> implements Repository<T> {

        private final Map<Integer, T> store = new LinkedHashMap<>();
        private int nextId = 1;

        void seed(int id, T item) {
            store.put(id, item);
            nextId = Math.max(nextId, id + 1);
        }

        @Override
        public void add(T item) {
            store.put(nextId++, item);
        }

        @Override
        public List<T> getAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public Optional<T> getById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public void update(T item) {
            throw new UnsupportedOperationException(
                    "CustomerService never updates reservations.");
        }

        @Override
        public void delete(int id) {
            store.remove(id);
        }
    }
}
