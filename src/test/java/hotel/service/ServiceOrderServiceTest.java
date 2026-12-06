package hotel.service;

import hotel.auth.Session;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.UnauthorizedException;
import hotel.model.Customer;
import hotel.model.FoodService;
import hotel.model.LaundryService;
import hotel.model.Receptionist;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.ServiceOrder;
import hotel.model.SingleRoom;
import hotel.model.User;
import hotel.model.enums.Permission;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.Role;
import hotel.model.enums.RoomStatus;
import hotel.repository.Repository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServiceOrderServiceTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2026, 12, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2026, 12, 12);

    private InMemoryReservationRepository reservationRepository;
    private InMemoryServiceOrderRepository serviceOrderRepository;
    private ServiceOrderService service;

    @BeforeEach
    void setUp() {
        reservationRepository = new InMemoryReservationRepository();
        serviceOrderRepository = new InMemoryServiceOrderRepository();
        service = new ServiceOrderService(serviceOrderRepository, reservationRepository);

        Receptionist receptionist = new Receptionist(
                2, "Front Desk", "01000000001", "desk@hotel.local", "desk");
        Customer alice = new Customer(
                1, "Alice Hassan", "01000000002", "alice@example.com", "A1234567", "Cairo");
        Room room = new SingleRoom(101, 1, 100.00, RoomStatus.AVAILABLE);
        Reservation reservation = new Reservation(
                1, alice, room, CHECK_IN, CHECK_OUT,
                ReservationStatus.CONFIRMED, 200.00);
        reservationRepository.seed(reservation);

        Session.setCurrentUser(receptionist);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    @Test
    void addFoodOrderCalculatesChargeAndAssignsId() {
        service.addOrder(1, new FoodService(12.50), "  Breakfast  ", 2);

        ServiceOrder order = serviceOrderRepository.getById(1).orElseThrow();
        assertEquals(1, order.getReservationId());
        assertEquals(FoodService.TYPE, order.getServiceType());
        assertEquals("Breakfast", order.getItemName());
        assertEquals(2, order.getQuantity());
        assertEquals(25.00, order.getCharge());
    }

    @Test
    void addLaundryOrderCalculatesCharge() {
        service.addOrder(1, new LaundryService(5.25), "Shirt", 4);

        ServiceOrder order = serviceOrderRepository.getById(1).orElseThrow();
        assertEquals(LaundryService.TYPE, order.getServiceType());
        assertEquals(4, order.getQuantity());
        assertEquals(21.00, order.getCharge());
    }

    @Test
    void addOrderRejectsMissingReservation() {
        assertThrows(RecordNotFoundException.class,
                () -> service.addOrder(999, new FoodService(10.00), "Tea", 1));

        assertTrue(serviceOrderRepository.getAll().isEmpty());
    }

    @Test
    void addOrderRejectsInvalidInput() {
        assertThrows(InvalidInputException.class,
                () -> service.addOrder(0, new FoodService(10.00), "Tea", 1));
        assertThrows(InvalidInputException.class,
                () -> service.addOrder(1, null, "Tea", 1));
        assertThrows(InvalidInputException.class,
                () -> service.addOrder(1, new FoodService(10.00), "   ", 1));
        assertThrows(InvalidInputException.class,
                () -> service.addOrder(1, new FoodService(10.00), "Tea", 0));
        assertThrows(InvalidInputException.class,
                () -> service.addOrder(1, new FoodService(10.00), "Tea", -2));

        assertTrue(serviceOrderRepository.getAll().isEmpty());
    }

    @Test
    void addOrderRejectsInactiveReservation() {
        Reservation reservation = reservationRepository.getById(1).orElseThrow();

        for (ReservationStatus status : List.of(
                ReservationStatus.CANCELLED, ReservationStatus.CHECKED_OUT)) {
            reservation.setStatus(status);

            assertThrows(InvalidOperationException.class,
                    () -> service.addOrder(1, new FoodService(10.00), "Tea", 1));
        }

        assertTrue(serviceOrderRepository.getAll().isEmpty());
    }

    @Test
    void addOrderAllowsCheckedInReservation() {
        reservationRepository.getById(1).orElseThrow()
                .setStatus(ReservationStatus.CHECKED_IN);

        service.addOrder(1, new FoodService(10.00), "Tea", 1);

        assertEquals(1, serviceOrderRepository.getAll().size());
    }

    @Test
    void updateQuantityRejectsInactiveReservation() {
        service.addOrder(1, new FoodService(10.00), "Lunch", 2);
        reservationRepository.getById(1).orElseThrow()
                .setStatus(ReservationStatus.CANCELLED);

        assertThrows(InvalidOperationException.class, () -> service.updateQuantity(1, 5));

        assertEquals(2, serviceOrderRepository.getById(1).orElseThrow().getQuantity());
        assertEquals(0, serviceOrderRepository.updateCount);
    }

    @Test
    void updateQuantityRecalculatesCharge() {
        service.addOrder(1, new FoodService(10.00), "Lunch", 2);

        service.updateQuantity(1, 5);

        ServiceOrder order = serviceOrderRepository.getById(1).orElseThrow();
        assertEquals(5, order.getQuantity());
        assertEquals(50.00, order.getCharge());
        assertEquals(1, serviceOrderRepository.updateCount);
    }

    @Test
    void updateQuantityRoundsDerivedCharge() {
        service.addOrder(1, new FoodService(0.10), "Tea", 3);

        service.updateQuantity(1, 7);

        assertEquals(0.70, serviceOrderRepository.getById(1).orElseThrow().getCharge());
    }

    @Test
    void updateQuantityPreservesOrderIdentityAndRecalculatesLaundryCharge() {
        service.addOrder(1, new LaundryService(7.50), "Shirt", 2);

        service.updateQuantity(1, 4);

        ServiceOrder order = serviceOrderRepository.getById(1).orElseThrow();
        assertEquals(1, order.getReservationId());
        assertEquals(LaundryService.TYPE, order.getServiceType());
        assertEquals("Shirt", order.getItemName());
        assertEquals(4, order.getQuantity());
        assertEquals(30.00, order.getCharge());
    }

    @Test
    void updateQuantityRejectsMissingOrder() {
        assertThrows(RecordNotFoundException.class, () -> service.updateQuantity(999, 2));
        assertEquals(0, serviceOrderRepository.updateCount);
    }

    @Test
    void updateQuantityRejectsInvalidInput() {
        service.addOrder(1, new FoodService(10.00), "Lunch", 2);

        assertThrows(InvalidInputException.class, () -> service.updateQuantity(0, 2));
        assertThrows(InvalidInputException.class, () -> service.updateQuantity(1, 0));
        assertThrows(InvalidInputException.class, () -> service.updateQuantity(1, -1));

        assertEquals(2, serviceOrderRepository.getById(1).orElseThrow().getQuantity());
        assertEquals(0, serviceOrderRepository.updateCount);
    }

    @Test
    void removeOrderDeletesIt() {
        service.addOrder(1, new FoodService(10.00), "Lunch", 2);

        service.removeOrder(1);

        assertTrue(serviceOrderRepository.getById(1).isEmpty());
        assertEquals(1, serviceOrderRepository.deleteCount);
    }

    @Test
    void removeOrderRejectsMissingOrder() {
        assertThrows(RecordNotFoundException.class, () -> service.removeOrder(999));
        assertThrows(InvalidInputException.class, () -> service.removeOrder(0));
        assertThrows(InvalidInputException.class, () -> service.removeOrder(-1));
        assertEquals(0, serviceOrderRepository.deleteCount);
    }

    @Test
    void removeOrderRejectsInactiveReservation() {
        service.addOrder(1, new FoodService(10.00), "Lunch", 1);
        reservationRepository.getById(1).orElseThrow()
                .setStatus(ReservationStatus.CHECKED_OUT);

        assertThrows(InvalidOperationException.class, () -> service.removeOrder(1));

        assertTrue(serviceOrderRepository.getById(1).isPresent());
        assertEquals(0, serviceOrderRepository.deleteCount);
    }

    @Test
    void getOrdersByReservationReturnsOnlyMatchingOrders() {
        service.addOrder(1, new FoodService(10.00), "Lunch", 1);
        service.addOrder(1, new LaundryService(5.00), "Shirt", 1);
        seedSecondReservation();
        service.addOrder(2, new FoodService(99.00), "Dinner", 1);

        List<ServiceOrder> orders = service.getOrdersByReservation(1);

        assertEquals(2, orders.size());
        assertTrue(orders.stream().allMatch(order -> order.getReservationId() == 1));
    }

    @Test
    void getOrdersByReservationRejectsMissingReservation() {
        assertThrows(RecordNotFoundException.class,
                () -> service.getOrdersByReservation(999));
        assertThrows(InvalidInputException.class,
                () -> service.getOrdersByReservation(0));
    }

    @Test
    void calculateServiceTotalSumsOnlyMatchingOrdersAndRounds() {
        service.addOrder(1, new FoodService(10.10), "Lunch", 1);
        service.addOrder(1, new LaundryService(20.20), "Shirt", 1);
        seedSecondReservation();
        service.addOrder(2, new FoodService(99.00), "Dinner", 1);

        assertEquals(30.30, service.calculateServiceTotal(1));
    }

    @Test
    void calculateServiceTotalReturnsZeroWhenNoOrdersExist() {
        assertEquals(0.00, service.calculateServiceTotal(1));
    }

    @Test
    void calculateServiceTotalRejectsMissingReservation() {
        assertThrows(RecordNotFoundException.class,
                () -> service.calculateServiceTotal(999));
        assertThrows(InvalidInputException.class,
                () -> service.calculateServiceTotal(0));
    }

    @Test
    void readsRequireAnAuthenticatedSession() {
        Session.clear();

        assertThrows(UnauthorizedException.class,
                () -> service.getOrdersByReservation(1));
        assertThrows(UnauthorizedException.class,
                () -> service.calculateServiceTotal(1));
    }

    @Test
    void mutationsRequireManageServiceOrdersPermission() {
        service.addOrder(1, new FoodService(10.00), "Lunch", 1);
        Session.setCurrentUser(viewerWithoutServicePermission());

        assertThrows(UnauthorizedException.class,
                () -> service.addOrder(1, new FoodService(10.00), "Tea", 1));
        assertThrows(UnauthorizedException.class, () -> service.updateQuantity(1, 2));
        assertThrows(UnauthorizedException.class, () -> service.removeOrder(1));

        assertEquals(1, serviceOrderRepository.getAll().size());
        assertEquals(0, serviceOrderRepository.updateCount);
        assertEquals(0, serviceOrderRepository.deleteCount);
        assertEquals(1, service.getOrdersByReservation(1).size());
        assertEquals(10.00, service.calculateServiceTotal(1));
    }

    private void seedSecondReservation() {
        Customer omar = new Customer(
                2, "Omar Ali", "01000000003", "omar@example.com", "B7654321", "Giza");
        Room room = new SingleRoom(102, 1, 80.00, RoomStatus.AVAILABLE);
        Reservation second = new Reservation(
                2, omar, room, CHECK_IN, CHECK_OUT,
                ReservationStatus.CONFIRMED, 160.00);
        reservationRepository.seed(second);
    }

    private static User viewerWithoutServicePermission() {
        return new User(99, "Guest Viewer", "01000000099", "view@hotel.local", "viewer",
                Role.RECEPTIONIST) {
            @Override
            public Set<Permission> getPermissions() {
                return Set.of(Permission.VIEW_DASHBOARD);
            }
        };
    }

    private static final class InMemoryReservationRepository
            implements Repository<Reservation> {

        private final Map<Integer, Reservation> store = new LinkedHashMap<>();
        private int nextId = 1;

        void seed(Reservation reservation) {
            store.put(reservation.getId(), reservation);
            nextId = Math.max(nextId, reservation.getId() + 1);
        }

        @Override
        public void add(Reservation item) {
            int id = item.getId() > 0 ? item.getId() : nextId++;
            item.setId(id);
            store.put(id, item);
        }

        @Override
        public List<Reservation> getAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public Optional<Reservation> getById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public void update(Reservation item) {
            store.put(item.getId(), item);
        }

        @Override
        public void delete(int id) {
            store.remove(id);
        }
    }

    private static final class InMemoryServiceOrderRepository
            implements Repository<ServiceOrder> {

        private final Map<Integer, ServiceOrder> store = new LinkedHashMap<>();
        private int nextId = 1;
        private int updateCount;
        private int deleteCount;

        @Override
        public void add(ServiceOrder item) {
            int id = item.getId() > 0 ? item.getId() : nextId++;
            item.setId(id);
            store.put(id, item);
        }

        @Override
        public List<ServiceOrder> getAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public Optional<ServiceOrder> getById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public void update(ServiceOrder item) {
            if (!store.containsKey(item.getId())) {
                throw new RecordNotFoundException(
                        "Service order #" + item.getId() + " was not found.");
            }
            updateCount++;
            store.put(item.getId(), item);
        }

        @Override
        public void delete(int id) {
            if (store.remove(id) == null) {
                throw new RecordNotFoundException("Service order #" + id + " was not found.");
            }
            deleteCount++;
        }
    }
}
