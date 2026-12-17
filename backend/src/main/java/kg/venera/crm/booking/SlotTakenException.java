package kg.venera.crm.booking;

import kg.venera.crm.schedule.Slot;

import java.util.List;

/** Время уже занято. Вместе с ошибкой возвращаются ближайшие свободные варианты. */
public class SlotTakenException extends RuntimeException {
    public final List<Slot> alternatives;

    public SlotTakenException(List<Slot> alternatives) {
        super("Это время уже занято");
        this.alternatives = alternatives;
    }
}
