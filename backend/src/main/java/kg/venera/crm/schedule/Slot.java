package kg.venera.crm.schedule;

import java.time.Instant;

/** Свободное время. surcharge: доплата в сомах, если это раньше начала рабочего дня. */
public record Slot(Instant startAt, int surcharge) {
}
