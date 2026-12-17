package kg.venera.crm.schedule;

import jakarta.validation.constraints.NotNull;
import kg.venera.crm.catalog.EmployeeRepository;
import kg.venera.crm.common.ApiException;
import kg.venera.crm.config.SalonProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;

@RestController
@RequestMapping("/api/admin/employees/{employeeId}")
@RequiredArgsConstructor
public class AdminScheduleController {
    private final WorkScheduleRepository schedules;
    private final TimeOffRepository timeOff;
    private final EmployeeRepository employees;
    private final SalonProperties salon;

    public record Day(int weekday, LocalTime start, LocalTime end, LocalTime breakStart, LocalTime breakEnd) {
    }

    /** Отпуск целыми днями, обе даты включительно. */
    public record TimeOffRequest(@NotNull LocalDate from, @NotNull LocalDate to, String reason) {
    }

    public record TimeOffView(long id, LocalDate from, LocalDate to, String reason) {
    }

    @GetMapping("/schedule")
    List<Day> schedule(@PathVariable long employeeId) {
        return schedules.findByEmployeeIdOrderByWeekday(employeeId).stream().map(w -> new Day(w.getWeekday(),
                w.getStartTime(), w.getEndTime(), w.getBreakStart(), w.getBreakEnd())).toList();
    }

    @PutMapping("/schedule")
    @Transactional
    public List<Day> saveSchedule(@PathVariable long employeeId, @RequestBody List<Day> days) {
        requireEmployee(employeeId);
        var seen = new HashSet<Integer>();
        for (var d : days) {
            if (d.weekday < 1 || d.weekday > 7 || !seen.add(d.weekday)) throw ApiException.badRequest("Проверьте дни недели");
            if (d.start == null || d.end == null || !d.end.isAfter(d.start))
                throw ApiException.badRequest("Конец работы должен быть позже начала");
            boolean noBreak = d.breakStart == null && d.breakEnd == null;
            boolean goodBreak = d.breakStart != null && d.breakEnd != null && !d.breakStart.isBefore(d.start)
                    && d.breakEnd.isAfter(d.breakStart) && !d.breakEnd.isAfter(d.end);
            if (!noBreak && !goodBreak) throw ApiException.badRequest("Перерыв должен быть внутри рабочих часов");
        }
        schedules.deleteAllOf(employeeId);
        schedules.saveAll(days.stream().map(d -> {
            var w = new WorkSchedule();
            w.setEmployeeId(employeeId);
            w.setWeekday(d.weekday);
            w.setStartTime(d.start);
            w.setEndTime(d.end);
            w.setBreakStart(d.breakStart);
            w.setBreakEnd(d.breakEnd);
            return w;
        }).toList());
        return days;
    }

    @GetMapping("/time-off")
    List<TimeOffView> timeOff(@PathVariable long employeeId) {
        return timeOff.findByEmployeeIdAndEndAtAfterOrderByStartAt(employeeId, Instant.now()).stream().map(this::view).toList();
    }

    @PostMapping("/time-off")
    @ResponseStatus(HttpStatus.CREATED)
    TimeOffView addTimeOff(@PathVariable long employeeId, @RequestBody @jakarta.validation.Valid TimeOffRequest r) {
        requireEmployee(employeeId);
        if (r.to.isBefore(r.from)) throw ApiException.badRequest("Последний день не может быть раньше первого");
        var t = new TimeOff();
        t.setEmployeeId(employeeId);
        t.setStartAt(r.from.atStartOfDay(salon.zone()).toInstant());
        t.setEndAt(r.to.plusDays(1).atStartOfDay(salon.zone()).toInstant());
        t.setReason(r.reason);
        return view(timeOff.save(t));
    }

    @DeleteMapping("/time-off/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteTimeOff(@PathVariable long employeeId, @PathVariable long id) {
        timeOff.findById(id).filter(t -> t.getEmployeeId() == employeeId).ifPresent(timeOff::delete);
    }

    private TimeOffView view(TimeOff t) {
        return new TimeOffView(t.getId(), t.getStartAt().atZone(salon.zone()).toLocalDate(),
                t.getEndAt().atZone(salon.zone()).toLocalDate().minusDays(1), t.getReason());
    }

    private void requireEmployee(long id) {
        if (!employees.existsById(id)) throw ApiException.notFound("Мастер не найден");
    }
}
