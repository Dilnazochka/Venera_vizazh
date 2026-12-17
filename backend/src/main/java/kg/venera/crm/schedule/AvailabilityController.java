package kg.venera.crm.schedule;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class AvailabilityController {
    private final AvailabilityService availability;

    @GetMapping("/api/availability")
    List<Slot> free(@RequestParam long serviceId, @RequestParam long employeeId,
                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return availability.free(serviceId, employeeId, date, false);
    }

    /** Администратору доступны ближайшие часы и мастера, которые работают по договорённости. */
    @GetMapping("/api/admin/availability")
    List<Slot> freeForAdmin(@RequestParam long serviceId, @RequestParam long employeeId,
                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return availability.free(serviceId, employeeId, date, true);
    }
}
