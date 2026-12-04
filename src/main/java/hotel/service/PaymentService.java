package hotel.service;

import hotel.auth.AuthorizationService;
import hotel.auth.Session;
import hotel.exception.InvalidPaymentException;
import hotel.exception.RecordNotFoundException;
import hotel.model.Payment;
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
 * Business rules and authorization checks for reservation payments.
 */
public class PaymentService {

    private final Repository<Payment> paymentRepository;
    private final Repository<Reservation> reservationRepository;
    private final Repository<ServiceOrder> serviceOrderRepository;

    /**
     * Creates a payment service backed by the given repositories.
     *
     * @param paymentRepository      repository for payments
     * @param reservationRepository  repository for reservations
     * @param serviceOrderRepository repository for extra service orders
     */
    public PaymentService(Repository<Payment> paymentRepository,
                          Repository<Reservation> reservationRepository,
                          Repository<ServiceOrder> serviceOrderRepository) {
        this.paymentRepository = Objects.requireNonNull(
                paymentRepository, "Payment repository is required.");
        this.reservationRepository = Objects.requireNonNull(
                reservationRepository, "Reservation repository is required.");
        this.serviceOrderRepository = Objects.requireNonNull(
                serviceOrderRepository, "Service order repository is required.");
    }

    /**
     * Validates and records a new payment against a reservation.
     *
     * @param payment payment to record
     */
    public void recordPayment(Payment payment) {
        AuthorizationService.check(Permission.RECORD_PAYMENTS);
        Validator.requireNotNull(payment, "Payment");
        payment.processPayment();

        Reservation reservation = requireReservation(payment.getReservationId());
        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            throw new InvalidPaymentException(
                    "Cannot record a payment for a cancelled reservation.");
        }

        double balance = calculateBalance(reservation, -1);
        if (payment.getAmount() > balance) {
            throw new InvalidPaymentException(String.format(
                    "Payment amount (%.2f) exceeds the outstanding balance (%.2f).",
                    payment.getAmount(), balance));
        }

        paymentRepository.add(payment);
    }

    /**
     * Updates an existing payment (admin-only).
     *
     * @param payment updated payment
     */
    public void updatePayment(Payment payment) {
        AuthorizationService.check(Permission.MANAGE_PAYMENTS);
        Validator.requireNotNull(payment, "Payment");
        Validator.requirePositive(payment.getId(), "Payment id");
        payment.processPayment();

        Payment existing = paymentRepository.getById(payment.getId())
                .orElseThrow(() -> new RecordNotFoundException(
                        "Payment #" + payment.getId() + " was not found."));

        Reservation reservation = requireReservation(payment.getReservationId());
        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            throw new InvalidPaymentException(
                    "Cannot apply a payment to a cancelled reservation.");
        }

        double availableBalance = calculateBalance(reservation, existing.getId());
        if (payment.getAmount() > availableBalance) {
            throw new InvalidPaymentException(String.format(
                    "Payment amount (%.2f) exceeds the outstanding balance (%.2f).",
                    payment.getAmount(), availableBalance));
        }

        paymentRepository.update(payment);
    }

    /**
     * Voids (deletes) an existing payment (admin-only).
     *
     * @param paymentId identifier of the payment to void
     */
    public void voidPayment(int paymentId) {
        AuthorizationService.check(Permission.MANAGE_PAYMENTS);
        Validator.requirePositive(paymentId, "Payment id");

        paymentRepository.getById(paymentId)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Payment #" + paymentId + " was not found."));

        paymentRepository.delete(paymentId);
    }

    /**
     * Returns all payments recorded for a reservation.
     *
     * @param reservationId reservation identifier
     * @return list of payments, never {@code null}
     */
    public List<Payment> getPaymentsByReservation(int reservationId) {
        Session.requireCurrentUser();
        Validator.requirePositive(reservationId, "Reservation id");
        requireReservation(reservationId);

        List<Payment> result = new ArrayList<>();
        for (Payment payment : paymentRepository.getAll()) {
            if (payment.getReservationId() == reservationId) {
                result.add(payment);
            }
        }
        return result;
    }

    /**
     * Returns whether the reservation's final bill is fully covered by payments.
     *
     * @param reservationId reservation identifier
     * @return {@code true} when total payments are at least the final bill
     */
    public boolean isPaid(int reservationId) {
        Session.requireCurrentUser();
        Validator.requirePositive(reservationId, "Reservation id");
        Reservation reservation = requireReservation(reservationId);

        double finalBill = calculateFinalBill(reservation);
        double totalPaid = sumPaymentsForReservation(reservationId, -1);
        return totalPaid >= finalBill;
    }

    /**
     * Returns the remaining unpaid balance for a reservation.
     *
     * @param reservationId reservation identifier
     * @return remaining balance rounded to two decimals, never negative
     */
    public double getBalance(int reservationId) {
        Session.requireCurrentUser();
        Validator.requirePositive(reservationId, "Reservation id");
        Reservation reservation = requireReservation(reservationId);
        return calculateBalance(reservation, -1);
    }

    private Reservation requireReservation(int reservationId) {
        return reservationRepository.getById(reservationId)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Reservation #" + reservationId + " was not found."));
    }

    private double calculateBalance(Reservation reservation, int excludedPaymentId) {
        double finalBill = calculateFinalBill(reservation);
        double totalPaid = sumPaymentsForReservation(reservation.getId(), excludedPaymentId);
        return Math.max(0.0, roundMoney(finalBill - totalPaid));
    }

    private double calculateFinalBill(Reservation reservation) {
        double serviceTotal = 0.0;
        for (ServiceOrder order : serviceOrderRepository.getAll()) {
            if (order.getReservationId() == reservation.getId()) {
                serviceTotal += order.getCharge();
            }
        }
        return roundMoney(reservation.getTotalPrice() + serviceTotal);
    }

    private double sumPaymentsForReservation(int reservationId, int excludedPaymentId) {
        double total = 0.0;
        for (Payment payment : paymentRepository.getAll()) {
            if (payment.getReservationId() == reservationId && payment.getId() != excludedPaymentId) {
                total += payment.getAmount();
            }
        }
        return roundMoney(total);
    }

    private static double roundMoney(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
