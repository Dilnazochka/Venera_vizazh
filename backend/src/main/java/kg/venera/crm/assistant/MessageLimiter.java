package kg.venera.crm.assistant;

import kg.venera.crm.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Не больше N сообщений в час от одного пользователя: запросы к AI ограничены и могут быть платными. */
@Component
@RequiredArgsConstructor
public class MessageLimiter {
    private final AiProperties ai;
    private final Map<String, Deque<Instant>> sent = new HashMap<>();

    public synchronized void check(String who) {
        var hourAgo = Instant.now().minus(Duration.ofHours(1));
        sent.values().forEach(q -> q.removeIf(t -> t.isBefore(hourAgo)));
        sent.values().removeIf(Deque::isEmpty);
        var mine = sent.computeIfAbsent(who, k -> new ArrayDeque<>());
        if (mine.size() >= ai.messagesPerHour())
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Вы отправили много сообщений. Попробуйте через час или запишитесь обычным способом");
        mine.add(Instant.now());
    }
}
