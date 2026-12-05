package hotel.service;

import hotel.auth.AuthorizationService;
import hotel.model.Payment;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.enums.Permission;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.RoomStatus;
import hotel.repository.Repository;
import hotel.util.DateUtil;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Read-only dashboard metrics and revenue reports.
 */
public class ReportService {

    private final Repository<Room> roomRepository;
    private final Repository<Reservation> reservationRepository;
    private final Repository<Payment> paymentRepository;

    /**
     * Creates a report service backed by room, reservation, and payment
     * repositories.
     *
     * @param roomRepository        room repository
     * @param reservationRepository reservation repository
     * @param paymentRepository     payment repository
     */
    public ReportService(Repository<Room> roomRepository,
            Repository<Reservation> reservationRepository,
            Repository<Payment> paymentRepository) {
        this.roomRepository = Objects.requireNonNull(roomRepository, "Room repository is required.");
        this.reservationRepository = Objects.requireNonNull(
                reservationRepository, "Reservation repository is required.");
        this.paymentRepository = Objects.requireNonNull(
                paymentRepository, "Payment repository is required.");
    }

    /**
     * Counts rooms by {@link RoomStatus} and includes a {@code TOTAL} entry.
     *
     * @return map keyed by room status name plus {@code TOTAL}
     */
    public Map<String, Long> getRoomCounts() {
        AuthorizationService.check(Permission.VIEW_DASHBOARD);

        Map<String, Long> counts = new LinkedHashMap<>();
        for (RoomStatus status : RoomStatus.values()) {
            counts.put(status.name(), 0L);
        }

        long total = 0L;
        for (Room room : roomRepository.getAll()) {
            if (room != null && room.getStatus() != null) {
                counts.merge(room.getStatus().name(), 1L, Long::sum);
                total++;
            }
        }
        counts.put("TOTAL", total);
        return counts;
    }

    /**
     * Returns non-cancelled reservations whose check-in date is today.
     *
     * @return list of today's check-ins, never {@code null}
     */
    public List<Reservation> getTodayCheckIns() {
        AuthorizationService.check(Permission.VIEW_DASHBOARD);

        LocalDate today = DateUtil.today();
        List<Reservation> checkIns = new ArrayList<>();
        for (Reservation reservation : reservationRepository.getAll()) {
            if (reservation != null
                    && reservation.getStatus() != ReservationStatus.CANCELLED
                    && today.equals(reservation.getCheckIn())) {
                checkIns.add(reservation);
            }
        }
        return checkIns;
    }

    /**
     * Sums recorded payment amounts grouped by payment date in ascending date
     * order.
     *
     * @return date-sorted map of daily revenue rounded to two decimal places
     */
    public TreeMap<LocalDate, Double> getRevenuePerDay() {
        AuthorizationService.check(Permission.VIEW_REPORTS);

        TreeMap<LocalDate, Double> revenueByDay = new TreeMap<>();
        for (Payment payment : paymentRepository.getAll()) {
            if (payment != null && payment.getPaymentDate() != null) {
                LocalDate date = payment.getPaymentDate().toLocalDate();
                double updatedTotal = revenueByDay.getOrDefault(date, 0.0) + payment.getAmount();
                revenueByDay.put(date, roundMoney(updatedTotal));
            }
        }
        return revenueByDay;
    }

    /**
     * Calculates the current room occupancy rate as {@code occupied / total} in
     * {@code [0.0, 1.0]}.
     *
     * @return occupancy rate, or {@code 0.0} when no rooms exist
     */
    public double getOccupancyRate() {
        AuthorizationService.check(Permission.VIEW_DASHBOARD);

        List<Room> rooms = roomRepository.getAll();
        if (rooms.isEmpty()) {
            return 0.0;
        }

        long occupiedCount = 0L;
        for (Room room : rooms) {
            if (room != null && room.getStatus() == RoomStatus.OCCUPIED) {
                occupiedCount++;
            }
        }
        return (double) occupiedCount / rooms.size();
    }

    private static double roundMoney(double amount) {
        return Math.round(amount * 100.0) / 100.0;
    }
}
