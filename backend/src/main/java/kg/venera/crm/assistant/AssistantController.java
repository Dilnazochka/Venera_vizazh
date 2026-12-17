package kg.venera.crm.assistant;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/assistant")
@RequiredArgsConstructor
public class AssistantController {
    private final AssistantService assistant;
    private final MessageLimiter limiter;
    private final AiProperties ai;

    public record MessageRequest(@Pattern(regexp = "user|assistant", message = "Неверная роль") @NotNull(message = "Неверная роль") String role,
                                 @NotBlank(message = "Напишите сообщение") @Size(max = 1000, message = "Сообщение не длиннее 1000 символов") String text) {
    }

    public record ChatRequest(@NotEmpty(message = "Напишите сообщение") @Size(max = 40, message = "Начните новый разговор") List<@Valid MessageRequest> messages) {
    }

    @GetMapping
    Map<String, Boolean> status() {
        return Map.of("enabled", ai.enabled());
    }

    @PostMapping("/messages")
    AssistantService.Answer send(@Valid @RequestBody ChatRequest r, @AuthenticationPrincipal Jwt jwt, HttpServletRequest http) {
        if (!ai.enabled()) throw new AiUnavailableException();
        limiter.check(jwt != null ? "user " + jwt.getSubject() : "ip " + http.getRemoteAddr());
        return assistant.answer(r.messages.stream().map(m -> new AssistantService.Message(m.role, m.text)).toList());
    }
}
