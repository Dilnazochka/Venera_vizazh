package kg.venera.crm.booking;

import kg.venera.crm.auth.Actor;
import kg.venera.crm.auth.Role;
import kg.venera.crm.catalog.Price;
import kg.venera.crm.common.ApiException;
import kg.venera.crm.config.SalonProperties;
import kg.venera.crm.customer.Customer;
import kg.venera.crm.customer.CustomerRepository;
import kg.venera.crm.notification.Notifier;
import kg.venera.crm.schedule.AvailabilityService;
import kg.venera.crm.schedule.AvailabilityService.Request;
import kg.venera.crm.schedule.Slot;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class BookingService {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final BookingRepository bookings;
    private final BookingItemRepository items;
    private final CustomerRepository customers;
    private final Notifier notifier;
    private final AvailabilityService availability;
    private final SalonProperties salon;
    private final TransactionTemplate tx;

    public record View(long id, BookingStatus status, String service, long serviceId, String employee, long employeeId,
                       Instant startAt, Instant endAt, int priceFrom, Integer priceTo, int surcharge,
                       String customer, String phone, String comment, boolean canChange) {
    }

    public record NewBooking(long serviceId, long employeeId, Instant startAt, String comment, UUID requestKey) {
    }

    // ---------- Создание ----------

    public View createByClient(Actor actor, NewBooking r) {
        if (actor.role() != Role.CLIENT) throw new ApiException(HttpStatus.FORBIDDEN, "Записаться может только клиент");
        return create(actor, r, () -> customers.findByUserId(actor.userId())
                .orElseThrow(() -> ApiException.notFound("Профиль клиента не найден")));
    }

    /** Администратор записывает клиента, который позвонил. */
    public View createByAdmin(Actor actor, NewBooking r, String name, String phone) {
        return create(actor, r, () -> customers.findFirstByPhoneAndNameIgnoreCase(phone.strip(), name.strip())
                .orElseGet(() -> customers.save(new Customer(null, name.strip(), phone.strip()))));
    }

    private View create(Actor actor, NewBooking r, Supplier<Customer> customer) {
        var duplicate = findDuplicate(actor, r.requestKey);
        if (duplicate != null) return duplicate;
        try {
            return tx.execute(s -> insert(actor, r, customer.get()));
        } catch (SlotTakenException | DataIntegrityViolationException | PessimisticLockingFailureException e) {
            // Кто-то успел раньше. Либо это повтор того же запроса, либо время занял другой клиент.
            duplicate = findDuplicate(actor, r.requestKey);
            if (duplicate != null) return duplicate;
            if (e instanceof SlotTakenException) throw e;
            throw slotTaken(e, () -> request(actor, r.serviceId, r.employeeId, r.startAt));
        }
    }

    private View insert(Actor actor, NewBooking r, Customer customer) {
        var request = request(actor, r.serviceId, r.employeeId, r.startAt);
        var service = request.service();
        var employee = request.employee();
        if (employee.isByRequest() && !actor.isAdmin())
            throw ApiException.conflict("К этому мастеру записывают только по договорённости. Напишите в салон");
        var slot = requireFree(request);
        var price = employee.getPrices().get(service.getId()).plus(slot.surcharge());

        var booking = new Booking();
        booking.setCustomer(customer);
        booking.setStatus(actor.isAdmin() ? BookingStatus.CONFIRMED : BookingStatus.PENDING);
        booking.setComment(r.comment);
        booking.setRequestKey(r.requestKey);
        bookings.save(booking);

        var item = new BookingItem();
        item.setBooking(booking);
        item.setService(service);
        item.setEmployee(employee);
        item.setStartAt(r.startAt);
        item.setEndAt(r.startAt.plus(request.duration()));
        item.setPriceFrom(price.priceFrom()); // цена фиксируется на момент записи
        item.setPriceTo(price.priceTo());
        item.setSurcharge(slot.surcharge());
        items.saveAndFlush(item); // здесь PostgreSQL проверяет no_double_booking

        notifyBoth(item, "CREATED", actor.isAdmin() ? "Запись подтверждена" : "Новая запись ожидает подтверждения");
        return view(item, actor);
    }

    private View findDuplicate(Actor actor, UUID key) {
        return tx.execute(s -> items.byRequestKey(key).map(i -> {
            if (!actor.isAdmin() && !ownedBy(i, actor)) throw ApiException.conflict("Повторите запись ещё раз");
            return view(i, actor);
        }).orElse(null));
    }

    // ---------- Изменение ----------

    @Transactional
    public View cancel(Actor actor, long id) {
        var item = openForChange(actor, id);
        item.getBooking().setStatus(BookingStatus.CANCELLED);
        item.setActive(false);
        notifyBoth(item, "CANCELLED", "Запись отменена");
        return view(item, actor);
    }

    public View reschedule(Actor actor, long id, Instant startAt) {
        try {
            return tx.execute(s -> {
                var item = openForChange(actor, id);
                var request = request(actor, item, startAt);
                var slot = requireFree(request);
                // Базовая цена остаётся прежней, меняется только доплата за раннее время
                var price = new Price(item.getPriceFrom(), item.getPriceTo()).plus(slot.surcharge() - item.getSurcharge());
                item.setPriceFrom(price.priceFrom());
                item.setPriceTo(price.priceTo());
                item.setSurcharge(slot.surcharge());
                item.setStartAt(startAt);
                item.setEndAt(startAt.plus(request.duration()));
                // Новое время, выбранное клиентом, салон подтверждает заново
                if (!actor.isAdmin()) item.getBooking().setStatus(BookingStatus.PENDING);
                items.flush();
                notifyBoth(item, "RESCHEDULED", "Запись перенесена");
                return view(item, actor);
            });
        } catch (DataIntegrityViolationException | PessimisticLockingFailureException e) {
            throw slotTaken(e, () -> request(actor, find(id), startAt));
        }
    }

    /** Время, на которое можно перенести эту запись. */
    @Transactional(readOnly = true)
    public List<Slot> rescheduleSlots(Actor actor, long id, LocalDate date) {
        var item = find(id);
        requireAccess(actor, item);
        return availability.slots(request(actor, item, item.getStartAt()), date);
    }

    @Transactional
    public View setStatus(Actor admin, long id, BookingStatus next) {
        bookings.lock(id).orElseThrow(() -> ApiException.notFound("Запись не найдена"));
        var item = find(id);
        if (!item.getBooking().getStatus().canBecome(next)) throw ApiException.conflict("Статус записи уже изменился. Обновите страницу");
        boolean finished = next == BookingStatus.COMPLETED || next == BookingStatus.NO_SHOW;
        if (finished && item.getStartAt().isAfter(Instant.now())) throw ApiException.conflict("Время записи ещё не наступило");
        item.getBooking().setStatus(next);
        if (next == BookingStatus.CANCELLED) item.setActive(false);
        if (next == BookingStatus.CONFIRMED) notifyBoth(item, "CONFIRMED", "Запись подтверждена");
        if (next == BookingStatus.CANCELLED) notifyBoth(item, "CANCELLED", "Запись отменена");
        return view(item, admin);
    }

    // ---------- Просмотр ----------

    @Transactional(readOnly = true)
    public List<View> mine(Actor actor) {
        var found = switch (actor.role()) {
            case CLIENT -> items.ofClient(actor.userId());
            case MASTER -> items.ofMaster(actor.userId(), LocalDate.now(salon.zone()).atStartOfDay(salon.zone()).toInstant());
            case ADMIN -> List.<BookingItem>of();
        };
        return found.stream().map(i -> view(i, actor)).toList();
    }

    @Transactional(readOnly = true)
    public List<View> between(Actor admin, LocalDate from, LocalDate to) {
        return items.between(from.atStartOfDay(salon.zone()).toInstant(), to.plusDays(1).atStartOfDay(salon.zone()).toInstant())
                .stream().map(i -> view(i, admin)).toList();
    }

    @Transactional(readOnly = true)
    public List<View> ofCustomer(long customerId) {
        var admin = new Actor(0, Role.ADMIN);
        return items.ofCustomer(customerId).stream().map(i -> view(i, admin)).toList();
    }

    // ---------- Правила ----------

    private BookingItem find(long id) {
        return items.ofBooking(id).orElseThrow(() -> ApiException.notFound("Запись не найдена"));
    }

    private BookingItem openForChange(Actor actor, long id) {
        bookings.lock(id).orElseThrow(() -> ApiException.notFound("Запись не найдена"));
        var item = find(id);
        requireAccess(actor, item);
        if (!item.getBooking().getStatus().isOpen()) throw ApiException.conflict("Эту запись уже нельзя изменить");
        if (!actor.isAdmin() && !beforeLimit(item)) throw ApiException.conflict(
                "Изменить запись можно не позднее чем за " + salon.changeLimitHours() + " ч. Позвоните в салон");
        return item;
    }

    /** Чужая запись выглядит как несуществующая, чтобы по номеру нельзя было узнать о ней. */
    private void requireAccess(Actor actor, BookingItem item) {
        if (!actor.isAdmin() && !ownedBy(item, actor)) throw ApiException.notFound("Запись не найдена");
    }

    private static boolean ownedBy(BookingItem item, Actor actor) {
        var user = item.getBooking().getCustomer().getUser();
        return user != null && user.getId() == actor.userId();
    }

    private boolean beforeLimit(BookingItem item) {
        return Instant.now().isBefore(item.getStartAt().minus(Duration.ofHours(salon.changeLimitHours())));
    }

    private Request request(Actor actor, long serviceId, long employeeId, Instant startAt) {
        return availability.request(serviceId, employeeId, startAt, actor.isAdmin());
    }

    private static Request request(Actor actor, BookingItem item, Instant startAt) {
        return new Request(item.getService(), item.getEmployee(), Duration.between(item.getStartAt(), item.getEndAt()),
                startAt, item.getBooking().getId(), actor.isAdmin());
    }

    private Slot requireFree(Request r) {
        return availability.slots(r, r.wanted().atZone(salon.zone()).toLocalDate()).stream()
                .filter(s -> s.startAt().equals(r.wanted())).findFirst()
                .orElseThrow(() -> new SlotTakenException(availability.alternatives(r)));
    }

    private RuntimeException slotTaken(RuntimeException e, Supplier<Request> request) {
        boolean overlap = e instanceof PessimisticLockingFailureException
                || String.valueOf(e.getMessage()).contains("no_double_booking");
        return overlap ? new SlotTakenException(tx.execute(s -> availability.alternatives(request.get()))) : e;
    }

    private void notifyBoth(BookingItem i, String type, String title) {
        var when = FORMAT.format(i.getStartAt().atZone(salon.zone()));
        var customer = i.getBooking().getCustomer();
        var price = new Price(i.getPriceFrom(), i.getPriceTo()).text();
        notifier.user(customer.getUser(), type, "%s: %s, %s, мастер %s, %s".formatted(title, i.getService().getName(), when, i.getEmployee().getName(), price));
        notifier.user(i.getEmployee().getUser(), type, "%s: %s, %s, клиент %s".formatted(title, i.getService().getName(), when, customer.getName()));
        // Салону нужны и телефон клиента, и цена. Подтверждение он делает сам, о нём не сообщаем
        if (!type.equals("CONFIRMED")) notifier.salon("%s: %s, %s, мастер %s, клиент %s, %s, %s".formatted(
                title, i.getService().getName(), when, i.getEmployee().getName(), customer.getName(), customer.getPhone(), price));
    }

    private View view(BookingItem i, Actor actor) {
        var b = i.getBooking();
        var c = b.getCustomer();
        // Телефон клиента мастеру не показываем
        var phone = actor.role() == Role.MASTER ? null : c.getPhone();
        boolean canChange = b.getStatus().isOpen() && (actor.isAdmin() || actor.role() == Role.CLIENT && beforeLimit(i));
        return new View(b.getId(), b.getStatus(), i.getService().getName(), i.getService().getId(),
                i.getEmployee().getName(), i.getEmployee().getId(), i.getStartAt(), i.getEndAt(),
                i.getPriceFrom(), i.getPriceTo(), i.getSurcharge(), c.getName(), phone, b.getComment(), canChange);
    }
}
