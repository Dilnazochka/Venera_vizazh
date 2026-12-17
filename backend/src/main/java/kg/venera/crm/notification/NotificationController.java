package kg.venera.crm.notification;

import kg.venera.crm.auth.Actor;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationRepository notifications;

    public record View(long id, String text, boolean read, Instant createdAt) {
    }

    @GetMapping
    List<View> mine(@AuthenticationPrincipal Jwt jwt) {
        return notifications.findTop30ByUserIdOrderByIdDesc(Actor.of(jwt).userId()).stream()
                .map(n -> new View(n.getId(), n.getText(), n.getReadAt() != null, n.getCreatedAt())).toList();
    }

    @PostMapping("/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void read(@AuthenticationPrincipal Jwt jwt) {
        notifications.markRead(Actor.of(jwt).userId(), Instant.now());
    }
}
