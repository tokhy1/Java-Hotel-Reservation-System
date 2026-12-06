package hotel.service;

import hotel.auth.AuthorizationService;
import hotel.auth.Session;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.model.ExtraService;
import hotel.model.FoodService;
import hotel.model.LaundryService;
import hotel.model.Reservation;
import hotel.model.ServiceOrder;
import hotel.model.enums.Permission;
import hotel.model.enums.ReservationStatus;
import hotel.repository.Repository;
import hotel.util.Validator;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Business rules and authorization checks for extra service orders.
 *
 * <p>Orders are attached to a reservation. The stored charge is calculated
 * from the matching {@link ExtraService} pricing model, so the unit price is
 * never persisted separately.</p>
 */
public class ServiceOrderService {

    private final Repository<ServiceOrder> serviceOrderRepository;
    private final Repository<Reservation> reservationRepository;

    /**
     * Creates a service order service backed by the given repositories.
     *
     * @param serviceOrderRepository repository for service orders
     * @param reservationRepository  repository for reservations
     */
    public ServiceOrderService(Repository<ServiceOrder> serviceOrderRepository,
                               Repository<Reservation> reservationRepository) {
        this.serviceOrderRepository = Objects.requireNonNull(
                serviceOrderRepository, "Service order repository is required.");
        this.reservationRepository = Objects.requireNonNull(
                reservationRepository, "Reservation repository is required.");
    }

    /**
     * Adds an extra service order to a reservation.
     *
     * @param reservationId reservation that owns the order
     * @param service       food or laundry pricing model
     * @param itemName      ordered item
     * @param quantity      positive quantity
     * @throws InvalidOperationException when the reservation is not confirmed or
     *                                   checked in
     */
    public void addOrder(int reservationId, ExtraService service,
                         String itemName, int quantity) {
        AuthorizationService.check(Permission.MANAGE_SERVICE_ORDERS);
        Validator.requirePositive(reservationId, "Reservation id");
        Validator.requireNotNull(service, "Service");
        String name = Validator.requireNonBlank(itemName, "Item name");
        Validator.requirePositive(quantity, "Quantity");

        requireActiveReservation(reservationId);

        double charge = service.calculateCharge(quantity);
        ServiceOrder order = new ServiceOrder(
                0, reservationId, service.getServiceType(), name, quantity, charge);
        serviceOrderRepository.add(order);
    }

    /**
     * Changes the quantity of an existing order and recalculates its charge.
     *
     * @param orderId  identifier of the order to update
     * @param quantity new positive quantity
     * @throws InvalidOperationException when the reservation is not confirmed or
     *                                   checked in
     */
    public void updateQuantity(int orderId, int quantity) {
        AuthorizationService.check(Permission.MANAGE_SERVICE_ORDERS);
        Validator.requirePositive(orderId, "Order id");
        Validator.requirePositive(quantity, "Quantity");

        ServiceOrder order = requireOrder(orderId);
        requireActiveReservation(order.getReservationId());
        double charge = pricingFor(order).calculateCharge(quantity);

        order.setQuantity(quantity);
        order.setCharge(charge);
        serviceOrderRepository.update(order);
    }

    /**
     * Removes an existing extra service order.
     *
     * @param orderId identifier of the order to remove
     * @throws InvalidOperationException when the reservation is not confirmed or
     *                                   checked in
     */
    public void removeOrder(int orderId) {
        AuthorizationService.check(Permission.MANAGE_SERVICE_ORDERS);
        Validator.requirePositive(orderId, "Order id");

        ServiceOrder order = requireOrder(orderId);
        requireActiveReservation(order.getReservationId());
        serviceOrderRepository.delete(orderId);
    }

    /**
     * Returns all extra service orders attached to a reservation.
     *
     * @param reservationId reservation identifier
     * @return matching orders, never {@code null}
     */
    public List<ServiceOrder> getOrdersByReservation(int reservationId) {
        Session.requireCurrentUser();
        Validator.requirePositive(reservationId, "Reservation id");
        requireReservation(reservationId);

        List<ServiceOrder> result = new ArrayList<>();
        for (ServiceOrder order : serviceOrderRepository.getAll()) {
            if (order.getReservationId() == reservationId) {
                result.add(order);
            }
        }
        return result;
    }

    /**
     * Calculates the total charge of all extra service orders for a reservation.
     *
     * @param reservationId reservation identifier
     * @return service total rounded to two decimals
     */
    public double calculateServiceTotal(int reservationId) {
        Session.requireCurrentUser();
        Validator.requirePositive(reservationId, "Reservation id");
        requireReservation(reservationId);

        double total = 0.0;
        for (ServiceOrder order : serviceOrderRepository.getAll()) {
            if (order.getReservationId() == reservationId) {
                total += order.getCharge();
            }
        }
        return roundMoney(total);
    }

    private Reservation requireReservation(int reservationId) {
        return reservationRepository.getById(reservationId)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Reservation #" + reservationId + " was not found."));
    }

    private Reservation requireActiveReservation(int reservationId) {
        Reservation reservation = requireReservation(reservationId);
        if (reservation.getStatus() != ReservationStatus.CONFIRMED
                && reservation.getStatus() != ReservationStatus.CHECKED_IN) {
            throw new InvalidOperationException(
                    "Service orders can only be changed for confirmed or checked-in "
                            + "reservations. Reservation #" + reservationId + " is "
                            + reservation.getStatus() + ".");
        }
        return reservation;
    }

    private ServiceOrder requireOrder(int orderId) {
        return serviceOrderRepository.getById(orderId)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Service order #" + orderId + " was not found."));
    }

    private static ExtraService pricingFor(ServiceOrder order) {
        double unitPrice = order.getCharge() / order.getQuantity();
        return switch (order.getServiceType()) {
            case FoodService.TYPE -> new FoodService(unitPrice);
            case LaundryService.TYPE -> new LaundryService(unitPrice);
            default -> throw new StorageException(
                    "Unknown service type '" + order.getServiceType()
                            + "' in the database.");
        };
    }

    private static double roundMoney(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
