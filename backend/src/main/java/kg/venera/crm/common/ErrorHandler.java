package kg.venera.crm.common;

import kg.venera.crm.booking.SlotTakenException;
import kg.venera.crm.schedule.Slot;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

/** Превращает ошибки в понятный JSON: {"message": "...", "alternatives": [...]}. */
@RestControllerAdvice
public class ErrorHandler {

    public record ErrorView(String message, List<Slot> alternatives) {
    }

    @ExceptionHandler
    ResponseEntity<ErrorView> slotTaken(SlotTakenException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorView(e.getMessage(), e.alternatives));
    }

    @ExceptionHandler
    ResponseEntity<ErrorView> api(ApiException e) {
        return ResponseEntity.status(e.status).body(new ErrorView(e.getMessage(), List.of()));
    }

    @ExceptionHandler
    ResponseEntity<ErrorView> invalid(MethodArgumentNotValidException e) {
        var error = e.getBindingResult().getAllErrors().getFirst();
        return ResponseEntity.badRequest().body(new ErrorView(error.getDefaultMessage(), List.of()));
    }

    @ExceptionHandler
    ResponseEntity<ErrorView> unreadable(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest().body(new ErrorView("Проверьте заполнение полей", List.of()));
    }

    @ExceptionHandler
    ResponseEntity<ErrorView> tooLarge(org.springframework.web.multipart.MaxUploadSizeExceededException e) {
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).body(new ErrorView("Фото должно быть не больше 10 МБ", List.of()));
    }
}
