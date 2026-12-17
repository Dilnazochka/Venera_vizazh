package kg.venera.crm.schedule;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Считает свободное время. Не обращается к базе, поэтому легко проверяется unit-тестами.
 * Свободное время = рабочие часы - (перерыв + отпуск + активные записи).
 */
public final class SlotCalculator {

    /** Промежуток [start, end): конец не входит, поэтому 10-11 и 11-12 не пересекаются. */
    public record Interval(Instant start, Instant end) {
        boolean overlaps(Interval other) {
            return start.isBefore(other.end) && other.start.isBefore(end);
        }
    }

    private SlotCalculator() {
    }

    public static List<Instant> freeSlots(Interval workDay, List<Interval> busy, Duration service, Duration step, Instant now) {
        var result = new ArrayList<Instant>();
        for (var start = workDay.start; !start.plus(service).isAfter(workDay.end); start = start.plus(step)) {
            var slot = new Interval(start, start.plus(service));
            if (start.isAfter(now) && busy.stream().noneMatch(slot::overlaps)) result.add(start);
        }
        return result;
    }
}
