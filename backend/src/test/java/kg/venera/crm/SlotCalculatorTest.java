package kg.venera.crm;

import kg.venera.crm.schedule.SlotCalculator;
import kg.venera.crm.schedule.SlotCalculator.Interval;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SlotCalculatorTest {
    private static final Instant LONG_AGO = Instant.EPOCH;

    private static Instant at(String time) {
        return Instant.parse("2030-01-08T" + time + ":00Z");
    }

    private static Interval busy(String from, String to) {
        return new Interval(at(from), at(to));
    }

    private static List<Instant> slots(int minutes, Instant now, Interval... busy) {
        return SlotCalculator.freeSlots(busy("10:00", "13:00"), List.of(busy), Duration.ofMinutes(minutes), Duration.ofMinutes(30), now);
    }

    @Test
    void serviceMustEndBeforeClosing() {
        assertThat(slots(90, LONG_AGO)).containsExactly(at("10:00"), at("10:30"), at("11:00"), at("11:30"));
    }

    @Test
    void breakIsNotAvailable() {
        assertThat(slots(60, LONG_AGO, busy("11:30", "12:00"))).containsExactly(at("10:00"), at("10:30"), at("12:00"));
    }

    @Test
    void adjacentBookingsAreAllowed() {
        assertThat(slots(60, LONG_AGO, busy("11:00", "12:00"))).containsExactly(at("10:00"), at("12:00"));
    }

    @Test
    void fullDayOffLeavesNothing() {
        assertThat(slots(30, LONG_AGO, busy("00:00", "23:59"))).isEmpty();
    }

    @Test
    void pastTimeIsHidden() {
        assertThat(slots(60, at("11:00"))).containsExactly(at("11:30"), at("12:00"));
    }
}
