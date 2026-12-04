package hotel.service;

import hotel.auth.AuthorizationService;
import hotel.auth.Session;
import hotel.exception.DuplicateRecordException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.model.Customer;
import hotel.model.Reservation;
import hotel.model.enums.Permission;
import hotel.repository.Repository;
import hotel.util.Validator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Business rules and authorization checks for hotel guests.
 *
 * <p>Reads require a logged-in user. Every change requires the
 * {@link Permission#MANAGE_CUSTOMERS} permission. A national ID must be unique
 * and a customer cannot be deleted while a reservation still references it.</p>
 */
public class CustomerService {

    private final Repository<Customer> customerRepository;
    private final Repository<Reservation> reservationRepository;

    /**
     * Creates a customer service backed by the given repositories.
     *
     * @param customerRepository    repository for customers
     * @param reservationRepository repository for reservations
     */
    public CustomerService(Repository<Customer> customerRepository,
                           Repository<Reservation> reservationRepository) {
        this.customerRepository = Objects.requireNonNull(
                customerRepository, "Customer repository is required.");
        this.reservationRepository = Objects.requireNonNull(
                reservationRepository, "Reservation repository is required.");
    }

    /**
     * Registers a new customer.
     *
     * @param customer customer to store
     * @throws DuplicateRecordException when the national ID already exists
     */
    public void addCustomer(Customer customer) {
        AuthorizationService.check(Permission.MANAGE_CUSTOMERS);
        Validator.requireNotNull(customer, "Customer");
        requireFreeNationalId(customer.getNationalId(), 0);
        customerRepository.add(customer);
    }

    /**
     * Updates an existing customer.
     *
     * @param customer customer with changed details
     * @throws RecordNotFoundException  when the customer does not exist
     * @throws DuplicateRecordException when the national ID belongs to another
     *                                  customer
     */
    public void updateCustomer(Customer customer) {
        AuthorizationService.check(Permission.MANAGE_CUSTOMERS);
        Validator.requireNotNull(customer, "Customer");
        Validator.requirePositive(customer.getId(), "Customer id");
        requireCustomer(customer.getId());
        requireFreeNationalId(customer.getNationalId(), customer.getId());
        customerRepository.update(customer);
    }

    /**
     * Deletes a customer that no reservation references.
     *
     * @param customerId identifier of the customer to delete
     * @throws RecordNotFoundException   when the customer does not exist
     * @throws InvalidOperationException when a reservation still references the
     *                                   customer
     */
    public void deleteCustomer(int customerId) {
        AuthorizationService.check(Permission.MANAGE_CUSTOMERS);
        Validator.requirePositive(customerId, "Customer id");

        Customer customer = requireCustomer(customerId);
        Optional<Reservation> blocking = findReservationFor(customerId);
        if (blocking.isPresent()) {
            throw new InvalidOperationException(String.format(
                    "Cannot delete customer #%d (%s) because reservation #%d still "
                            + "references them. Cancel or delete that reservation first.",
                    customerId, customer.getName(), blocking.get().getId()));
        }

        customerRepository.delete(customerId);
    }

    /**
     * Returns every stored customer.
     *
     * @return ordered list of customers, never {@code null}
     */
    public List<Customer> getAllCustomers() {
        Session.requireCurrentUser();
        return customerRepository.getAll();
    }

    /**
     * Finds one customer by identifier.
     *
     * @param customerId customer identifier
     * @return matching customer, or an empty optional when it does not exist
     */
    public Optional<Customer> getCustomer(int customerId) {
        Session.requireCurrentUser();
        Validator.requirePositive(customerId, "Customer id");
        return customerRepository.getById(customerId);
    }

    /**
     * Searches customers by name, phone number, or national ID.
     *
     * <p>The match ignores upper and lower case and only needs to contain the
     * searched text. A blank search returns every customer.</p>
     *
     * @param text text typed by the receptionist
     * @return matching customers, never {@code null}
     */
    public List<Customer> search(String text) {
        Session.requireCurrentUser();

        List<Customer> customers = customerRepository.getAll();
        if (text == null || text.isBlank()) {
            return customers;
        }

        String needle = text.trim().toLowerCase(Locale.ROOT);
        List<Customer> matches = new ArrayList<>();
        for (Customer customer : customers) {
            if (matches(customer, needle)) {
                matches.add(customer);
            }
        }
        return matches;
    }

    private static boolean matches(Customer customer, String needle) {
        return customer.getName().toLowerCase(Locale.ROOT).contains(needle)
                || customer.getPhone().contains(needle)
                || customer.getNationalId().toLowerCase(Locale.ROOT).contains(needle);
    }

    private Customer requireCustomer(int customerId) {
        return customerRepository.getById(customerId)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Customer #" + customerId + " was not found."));
    }

    /**
     * Rejects a national ID that another customer already uses.
     *
     * @param nationalId        national ID to store
     * @param excludedCustomerId customer allowed to keep the ID, or {@code 0}
     */
    private void requireFreeNationalId(String nationalId, int excludedCustomerId) {
        String candidate = Validator.requireValidNationalId(nationalId, "National ID");
        for (Customer existing : customerRepository.getAll()) {
            if (existing.getId() != excludedCustomerId
                    && existing.getNationalId().equalsIgnoreCase(candidate)) {
                throw new DuplicateRecordException(
                        "A customer with national ID " + candidate + " already exists.");
            }
        }
    }

    private Optional<Reservation> findReservationFor(int customerId) {
        for (Reservation reservation : reservationRepository.getAll()) {
            if (reservation.getCustomerId() == customerId) {
                return Optional.of(reservation);
            }
        }
        return Optional.empty();
    }
}
