package hotel;

import hotel.auth.AuthService;
import hotel.model.Customer;
import hotel.model.Payment;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.ServiceOrder;
import hotel.model.User;
import hotel.repository.Repository;
import hotel.repository.jdbc.JdbcCustomerRepository;
import hotel.repository.jdbc.JdbcPaymentRepository;
import hotel.repository.jdbc.JdbcReservationRepository;
import hotel.repository.jdbc.JdbcRoomRepository;
import hotel.repository.jdbc.JdbcServiceOrderRepository;
import hotel.repository.jdbc.JdbcUserRepository;
import hotel.service.CustomerService;
import hotel.service.PaymentService;
import hotel.service.ReportService;
import hotel.service.ReservationService;
import hotel.service.RoomService;
import hotel.service.ServiceOrderService;
import hotel.service.StayService;
import hotel.service.UserService;

/**
 * Shared repository and service container created once at application startup.
 *
 * <p>Views receive this container through their constructors and access only
 * service interfaces, keeping concrete JDBC repositories hidden from the GUI
 * layer.</p>
 */
public final class AppServices {

    private final AuthService authService;
    private final UserService userService;
    private final CustomerService customerService;
    private final RoomService roomService;
    private final ReservationService reservationService;
    private final PaymentService paymentService;
    private final StayService stayService;
    private final ReportService reportService;
    private final ServiceOrderService serviceOrderService;

    /**
     * Instantiates the shared JDBC repositories and wires all application services.
     */
    public AppServices() {
        Repository<User> userRepository = new JdbcUserRepository();
        Repository<Customer> customerRepository = new JdbcCustomerRepository();
        Repository<Room> roomRepository = new JdbcRoomRepository();
        Repository<Reservation> reservationRepository = new JdbcReservationRepository();
        Repository<Payment> paymentRepository = new JdbcPaymentRepository();
        Repository<ServiceOrder> serviceOrderRepository = new JdbcServiceOrderRepository();

        this.authService = new AuthService(userRepository);
        this.userService = new UserService(userRepository);
        this.customerService = new CustomerService(customerRepository, reservationRepository);
        this.roomService = new RoomService(roomRepository, reservationRepository);
        this.reservationService = new ReservationService(
                reservationRepository, roomRepository, customerRepository);
        this.paymentService = new PaymentService(
                paymentRepository, reservationRepository, serviceOrderRepository);
        this.stayService = new StayService(
                reservationRepository, roomRepository, paymentRepository, serviceOrderRepository);
        this.reportService = new ReportService(
                roomRepository, reservationRepository, paymentRepository);
        this.serviceOrderService = new ServiceOrderService(
                serviceOrderRepository, reservationRepository);
    }

    public AuthService getAuthService() {
        return authService;
    }

    public UserService getUserService() {
        return userService;
    }

    public CustomerService getCustomerService() {
        return customerService;
    }

    public RoomService getRoomService() {
        return roomService;
    }

    public ReservationService getReservationService() {
        return reservationService;
    }

    public PaymentService getPaymentService() {
        return paymentService;
    }

    public StayService getStayService() {
        return stayService;
    }

    public ReportService getReportService() {
        return reportService;
    }

    public ServiceOrderService getServiceOrderService() {
        return serviceOrderService;
    }
}
