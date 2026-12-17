package kg.venera.crm.customer;

import kg.venera.crm.booking.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/customers")
@RequiredArgsConstructor
public class AdminCustomerController {
    private final CustomerRepository customers;
    private final BookingService bookings;

    public record CustomerView(long id, String name, String phone, boolean hasAccount) {
    }

    @GetMapping
    List<CustomerView> search(@RequestParam(defaultValue = "") String q) {
        return customers.search(q.strip(), Limit.of(100)).stream()
                .map(c -> new CustomerView(c.getId(), c.getName(), c.getPhone(), c.getUser() != null)).toList();
    }

    @GetMapping("/{id}/bookings")
    List<BookingService.View> history(@PathVariable long id) {
        return bookings.ofCustomer(id);
    }
}
