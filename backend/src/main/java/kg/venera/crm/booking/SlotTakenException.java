package kg.venera.crm.booking;

import java.time.Instant;
import java.util.List;

/** Время уже занято. Вместе с ошибкой возвращаются ближайшие свободные варианты. */
public class SlotTakenException extends RuntimeException {
    public final List<Instant> alternatives;

    public SlotTakenException(List<Instant> alternatives) {
        super("Это время уже занято");
        this.alternatives = alternatives;
    }
}
