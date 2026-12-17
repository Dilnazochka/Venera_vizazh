package kg.venera.crm.schedule;

import kg.venera.crm.booking.BookingItemRepository;
import kg.venera.crm.catalog.*;
import kg.venera.crm.common.ApiException;
import kg.venera.crm.config.SalonProperties;
import kg.venera.crm.schedule.SlotCalculator.Interval;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.ArrayList;
import java.util.Comparator;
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

    /**
     * Для кого и на какую услугу ищем время.
     * ignoreBookingId нужен при переносе: старое время самой записи не считается занятым.
     */
    public record Request(SalonService service, Employee employee, Duration duration, Instant wanted,
                          Long ignoreBookingId, boolean admin) {
    }

    @Transactional(readOnly = true)
    public List<Slot> free(long serviceId, long employeeId, LocalDate date, boolean admin) {
        return slots(request(serviceId, employeeId, null, admin), date);
    }

    /** Проверяет, что услуга и мастер действуют и подходят друг другу. */
    @Transactional(readOnly = true)
    public Request request(long serviceId, long employeeId, Instant wanted, boolean admin) {
        var service = services.findById(serviceId).filter(SalonService::isActive)
                .orElseThrow(() -> ApiException.notFound("Услуга не найдена"));
        var employee = employees.findById(employeeId).filter(Employee::isActive)
                .orElseThrow(() -> ApiException.notFound("Мастер не найден"));
        if (!employee.getPrices().containsKey(serviceId)) throw ApiException.badRequest("Этот мастер не выполняет выбранную услугу");
        return new Request(service, employee, Duration.ofMinutes(service.getDurationMin()), wanted, null, admin);
    }

    @Transactional(readOnly = true)
    public List<Slot> slots(Request r, LocalDate date) {
        var today = LocalDate.now(salon.zone());
        if (date.isBefore(today) || date.isAfter(today.plusDays(salon.bookingDaysAhead()))) return List.of();
        var employeeId = r.employee.getId();

        LocalTime opens, closes;
        var busy = new ArrayList<Interval>();
        boolean early = false;
        if (r.employee.isByRequest()) {
            // Мастер без расписания: время согласует и вносит администратор
            if (!r.admin) return List.of();
            opens = salon.earlyFrom();
            closes = salon.latest();
        } else {
            var schedule = schedules.findByEmployeeIdAndWeekday(employeeId, date.getDayOfWeek().getValue()).orElse(null);
            if (schedule == null) return List.of();
            opens = schedule.getStartTime();
            closes = schedule.getEndTime();
            early = r.service.getCategory().isEarlyBooking() && salon.earlyFrom().isBefore(opens);
            if (schedule.getBreakStart() != null)
                busy.add(new Interval(at(date, schedule.getBreakStart()), at(date, schedule.getBreakEnd())));
        }
        var dayStart = at(date, early ? salon.earlyFrom() : opens);
        var dayEnd = at(date, closes);
        timeOff.overlapping(employeeId, dayStart, dayEnd).forEach(t -> busy.add(new Interval(t.getStartAt(), t.getEndAt())));
        items.activeOverlapping(employeeId, dayStart, dayEnd).stream()
                .filter(i -> !i.getBooking().getId().equals(r.ignoreBookingId))
                .forEach(i -> busy.add(new Interval(i.getStartAt(), i.getEndAt())));

        // Клиент записывается заранее, администратор может внести и ближайшее время
        var notBefore = Instant.now().plus(Duration.ofHours(r.admin ? 0 : salon.noticeHours()));
        var step = Duration.ofMinutes(salon.slotStepMin());
        var openTime = at(date, opens);
        var result = new ArrayList<Slot>();
        if (early) SlotCalculator.freeSlots(new Interval(dayStart, dayEnd), busy, r.duration, step, notBefore).stream()
                .filter(t -> t.isBefore(openTime))
                .forEach(t -> result.add(new Slot(t, salon.surchargeBeforeOpening(t.atZone(salon.zone()).toLocalTime()))));
        SlotCalculator.freeSlots(new Interval(openTime, dayEnd), busy, r.duration, step, notBefore)
                .forEach(t -> result.add(new Slot(t, 0)));
        return result;
    }

    /** До трёх свободных вариантов, ближайших к желаемому времени, в тот же день или в следующие 7 дней. */
    @Transactional(readOnly = true)
    public List<Slot> alternatives(Request r) {
        var date = r.wanted.atZone(salon.zone()).toLocalDate();
        for (int i = 0; i <= 7; i++) {
            var free = slots(r, date.plusDays(i));
            if (!free.isEmpty()) return free.stream()
                    .sorted(Comparator.comparing(s -> Duration.between(s.startAt(), r.wanted).abs()))
                    .limit(3).sorted(Comparator.comparing(Slot::startAt)).toList();
        }
        return List.of();
    }

    private Instant at(LocalDate date, LocalTime time) {
        return date.atTime(time).atZone(salon.zone()).toInstant();
    }
}
