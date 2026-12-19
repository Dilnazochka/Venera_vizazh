package kg.venera.crm.telegram;

import kg.venera.crm.auth.Actor;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/telegram")
@RequiredArgsConstructor
public class TelegramController {
    private final TelegramService telegram;

    @GetMapping
    TelegramService.Status status(@AuthenticationPrincipal Jwt jwt) {
        return telegram.status(Actor.of(jwt).userId());
    }

    @PostMapping("/link")
    Map<String, String> link(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("url", telegram.link(Actor.of(jwt).userId()));
    }

    @DeleteMapping("/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void disconnect(@AuthenticationPrincipal Jwt jwt) {
        telegram.disconnect(Actor.of(jwt).userId());
    }
}
