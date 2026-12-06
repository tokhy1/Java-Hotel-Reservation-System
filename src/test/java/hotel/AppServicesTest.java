package hotel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class AppServicesTest {

    @Test
    void wiresAndReusesAllNineApplicationServices() {
        AppServices services = new AppServices();

        assertNotNull(services.getAuthService());
        assertNotNull(services.getUserService());
        assertNotNull(services.getCustomerService());
        assertNotNull(services.getRoomService());
        assertNotNull(services.getReservationService());
        assertNotNull(services.getPaymentService());
        assertNotNull(services.getStayService());
        assertNotNull(services.getReportService());
        assertNotNull(services.getServiceOrderService());

        assertSame(services.getAuthService(), services.getAuthService());
        assertSame(services.getPaymentService(), services.getPaymentService());
    }
}
