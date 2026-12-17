package kg.venera.crm.assistant;

import kg.venera.crm.catalog.CatalogService;
import kg.venera.crm.catalog.CatalogService.EmployeeView;
import kg.venera.crm.catalog.CatalogService.ServiceView;
import kg.venera.crm.common.ApiException;
import kg.venera.crm.config.SalonProperties;
import kg.venera.crm.schedule.AvailabilityService;
import kg.venera.crm.schedule.Slot;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/**
 * Функции, которые разрешено вызывать модели. Создать, изменить или отменить запись она не может:
 * prepare_booking только проверяет время и готовит карточку, а подтверждает её клиент кнопкой.
 */
@Component
@RequiredArgsConstructor
public class BookingTools {
    private final CatalogService catalog;
    private final AvailabilityService availability;
    private final SalonProperties salon;

    /** Карточка записи. Все данные взяты из базы, а не из текста модели. */
    public record Draft(long serviceId, String service, long employeeId, String employee, Instant startAt,
                        int durationMin, int priceFrom, Integer priceTo, int surcharge) {
    }

    /** text получает модель, draft получает сайт. */
    public record Result(Object text, Draft draft) {
    }

    public List<Map<String, Object>> definitions() {
        var service = Map.of("type", "integer", "description", "id услуги из списка");
        var date = Map.of("type", "string", "description", "Дата ГГГГ-ММ-ДД");
        return List.of(
                function("get_free_time", "Свободное время мастеров на выбранный день. Вызывать всегда, прежде чем назвать время.",
                        Map.of("service_id", service, "date", date,
                                "employee_id", Map.of("type", "integer", "description", "id мастера; не указывать, если клиенту всё равно")),
                        List.of("service_id", "date")),
                function("prepare_booking", "Проверить время и показать клиенту карточку с кнопкой подтверждения. "
                                + "Вызывать, когда известны услуга, мастер, дата и время.",
                        Map.of("service_id", service, "date", date,
                                "employee_id", Map.of("type", "integer", "description", "id мастера из списка"),
                                "time", Map.of("type", "string", "description", "Время ЧЧ:ММ")),
                        List.of("service_id", "employee_id", "date", "time")));
    }

    private static Map<String, Object> function(String name, String description, Map<String, Object> properties, List<String> required) {
        return Map.of("type", "function", "function", Map.of("name", name, "description", description,
                "parameters", Map.of("type", "object", "properties", properties, "required", required)));
    }

    public Result call(String name, Map<String, Object> args) {
        try {
            return switch (name) {
                case "get_free_time" -> freeTime(args);
                case "prepare_booking" -> prepare(args);
                default -> error("Такой функции нет");
            };
        } catch (ApiException e) {
            return error(e.getMessage());
        } catch (DateTimeException | NumberFormatException | NullPointerException e) {
            return error("Неверные данные. Дата: ГГГГ-ММ-ДД, время: ЧЧ:ММ, id: число из списка");
        }
    }

    private Result freeTime(Map<String, Object> args) {
        var service = service(number(args, "service_id"));
        var date = LocalDate.parse(args.get("date").toString());
        var masters = args.get("employee_id") == null
                ? catalog.employees(true).stream().filter(e -> e.priceOf(service.id()) != null && !e.byRequest()).toList()
                : List.of(employee(number(args, "employee_id")));
        var free = new LinkedHashMap<String, Object>();
        for (var m : masters) free.put(m.name() + " (id " + m.id() + ")", times(availability.free(service.id(), m.id(), date, false)));
        return new Result(Map.of("date", date.toString(), "free_time", free, "note", "Пустой список значит, что мест нет"), null);
    }

    private Result prepare(Map<String, Object> args) {
        var service = service(number(args, "service_id"));
        var master = employee(number(args, "employee_id"));
        var start = LocalDate.parse(args.get("date").toString()).atTime(LocalTime.parse(args.get("time").toString()))
                .atZone(salon.zone());
        var free = availability.free(service.id(), master.id(), start.toLocalDate(), false);
        var slot = free.stream().filter(s -> s.startAt().equals(start.toInstant())).findFirst().orElse(null);
        if (slot == null) return new Result(Map.of("error", "Это время недоступно", "free_time_this_day", times(free)), null);
        var price = master.priceOf(service.id()).plus(slot.surcharge());
        return new Result(Map.of("ok", "Карточка показана клиенту. Запись ещё НЕ создана: клиент должен нажать кнопку подтверждения"),
                new Draft(service.id(), service.name(), master.id(), master.name(), start.toInstant(),
                        service.durationMin(), price.priceFrom(), price.priceTo(), slot.surcharge()));
    }

    private ServiceView service(long id) {
        return catalog.services(true).stream().filter(s -> s.id() == id).findFirst()
                .orElseThrow(() -> ApiException.notFound("Услуги с таким id нет"));
    }

    private EmployeeView employee(long id) {
        var master = catalog.employees(true).stream().filter(e -> e.id() == id).findFirst()
                .orElseThrow(() -> ApiException.notFound("Мастера с таким id нет"));
        if (master.byRequest()) throw ApiException.conflict("К этому мастеру записывают только через WhatsApp салона");
        return master;
    }

    private List<String> times(List<Slot> slots) {
        return slots.stream().map(s -> s.startAt().atZone(salon.zone()).toLocalTime()
                + (s.surcharge() > 0 ? " (доплата " + s.surcharge() + " сом)" : "")).toList();
    }

    private static long number(Map<String, Object> args, String key) {
        return new java.math.BigDecimal(args.get(key).toString()).longValue();
    }

    private static Result error(String message) {
        return new Result(Map.of("error", message), null);
    }
}
