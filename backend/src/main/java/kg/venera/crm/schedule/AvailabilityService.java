package kg.venera.crm.schedule;

import kg.venera.crm.booking.BookingItemRepository;
import kg.venera.crm.catalog.*;
import kg.venera.crm.common.ApiException;
import kg.venera.crm.config.SalonProperties;
import kg.venera.crm.schedule.SlotCalculator.Interval;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AvailabilityService {
    private final WorkScheduleRepository schedules;
    private final TimeOffRepository timeOff;
    private final BookingItemRepository items;
    private final EmployeeRepository employees;
    private final ServiceRepository services;
    private final SalonProperties salon;

    @Transactional(readOnly = true)
    public List<Instant> forClient(long serviceId, long employeeId, LocalDate date) {
        var service = services.findById(serviceId).filter(SalonService::isActive)
                .orElseThrow(() -> ApiException.notFound("Услуга не найдена"));
        var employee = employees.findById(employeeId).filter(Employee::isActive)
                .orElseThrow(() -> ApiException.notFound("Мастер не найден"));
        if (!employee.provides(service)) throw ApiException.badRequest("Этот мастер не выполняет выбранную услугу");
        return slots(employeeId, Duration.ofMinutes(service.getDurationMin()), date, null);
    }

    /** ignoreBookingId нужен при переносе: старое время самой записи не считается занятым. */
    @Transactional(readOnly = true)
    public List<Instant> slots(long employeeId, Duration duration, LocalDate date, Long ignoreBookingId) {
        var today = LocalDate.now(salon.zone());
        if (date.isBefore(today) || date.isAfter(today.plusDays(salon.bookingDaysAhead()))) return List.of();
        var schedule = schedules.findByEmployeeIdAndWeekday(employeeId, date.getDayOfWeek().getValue()).orElse(null);
        if (schedule == null) return List.of();

        var day = new Interval(
                date.atTime(schedule.getStartTime()).atZone(salon.zone()).toInstant(),
                date.atTime(schedule.getEndTime()).atZone(salon.zone()).toInstant());
        var busy = new ArrayList<Interval>();
        if (schedule.getBreakStart() != null) busy.add(new Interval(
                date.atTime(schedule.getBreakStart()).atZone(salon.zone()).toInstant(),
                date.atTime(schedule.getBreakEnd()).atZone(salon.zone()).toInstant()));
        timeOff.overlapping(employeeId, day.start(), day.end()).forEach(t -> busy.add(new Interval(t.getStartAt(), t.getEndAt())));
        items.activeOverlapping(employeeId, day.start(), day.end()).stream()
                .filter(i -> !i.getBooking().getId().equals(ignoreBookingId))
                .forEach(i -> busy.add(new Interval(i.getStartAt(), i.getEndAt())));
        return SlotCalculator.freeSlots(day, busy, duration, Duration.ofMinutes(salon.slotStepMin()), Instant.now());
    }

    /** До трёх свободных вариантов, ближайших к желаемому времени, в тот же день или в следующие 7 дней. */
    @Transactional(readOnly = true)
    public List<Instant> alternatives(long employeeId, Duration duration, Instant wanted) {
        var date = wanted.atZone(salon.zone()).toLocalDate();
        for (int i = 0; i <= 7; i++) {
            var free = slots(employeeId, duration, date.plusDays(i), null);
            if (!free.isEmpty()) return free.stream()
                    .sorted((a, b) -> Duration.between(a, wanted).abs().compareTo(Duration.between(b, wanted).abs()))
                    .limit(3).sorted().toList();
        }
        return List.of();
    }
}
