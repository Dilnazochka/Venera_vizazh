package kg.venera.crm.booking;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import kg.venera.crm.auth.Actor;
import kg.venera.crm.schedule.Slot;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class BookingController {
    private final BookingService bookings;

    public record CreateRequest(
            @NotNull(message = "Выберите услугу") Long serviceId,
            @NotNull(message = "Выберите мастера") Long employeeId,
            @NotNull(message = "Выберите время") Instant startAt,
            @Size(max = 500, message = "Пожелание не длиннее 500 символов") String comment,
            @NotNull(message = "Нет ключа запроса") UUID requestKey) {
        BookingService.NewBooking toNew() {
            return new BookingService.NewBooking(serviceId, employeeId, startAt, comment, requestKey);
        }
    }

    public record AdminCreateRequest(
            @NotNull(message = "Заполните данные записи") @Valid CreateRequest booking,
            @NotBlank(message = "Укажите имя клиента") @Size(max = 120, message = "Имя слишком длинное") String name,
            @NotBlank(message = "Укажите телефон") @Pattern(regexp = "[+0-9 ()-]{6,30}", message = "Проверьте номер телефона") String phone) {
    }

    public record RescheduleRequest(@NotNull(message = "Выберите время") Instant startAt) {
    }

    public record StatusRequest(@NotNull(message = "Укажите статус") BookingStatus status) {
    }

    @PostMapping("/api/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    BookingService.View create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateRequest r) {
        return bookings.createByClient(Actor.of(jwt), r.toNew());
    }

    @GetMapping("/api/bookings/my")
    List<BookingService.View> mine(@AuthenticationPrincipal Jwt jwt) {
        return bookings.mine(Actor.of(jwt));
    }

    @PatchMapping("/api/bookings/{id}/cancel")
    BookingService.View cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return bookings.cancel(Actor.of(jwt), id);
    }

    @GetMapping("/api/bookings/{id}/slots")
    List<Slot> slots(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return bookings.rescheduleSlots(Actor.of(jwt), id, date);
    }

    @PatchMapping("/api/bookings/{id}/reschedule")
    BookingService.View reschedule(@AuthenticationPrincipal Jwt jwt, @PathVariable long id, @Valid @RequestBody RescheduleRequest r) {
        return bookings.reschedule(Actor.of(jwt), id, r.startAt);
    }

    @GetMapping("/api/admin/bookings")
    List<BookingService.View> all(@AuthenticationPrincipal Jwt jwt,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return bookings.between(Actor.of(jwt), from, to);
    }

    @PostMapping("/api/admin/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    BookingService.View createByPhone(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AdminCreateRequest r) {
        return bookings.createByAdmin(Actor.of(jwt), r.booking.toNew(), r.name, r.phone);
    }

    @PatchMapping("/api/admin/bookings/{id}/status")
    BookingService.View status(@AuthenticationPrincipal Jwt jwt, @PathVariable long id, @Valid @RequestBody StatusRequest r) {
        return bookings.setStatus(Actor.of(jwt), id, r.status);
    }
}
