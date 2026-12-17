package kg.venera.crm.auth;

import kg.venera.crm.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** Защита от подбора пароля: после 10 ошибок вход с этим email закрыт на 15 минут. */
@Component
public class LoginLimiter {
    private static final int MAX_FAILURES = 10;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    private record Failures(int count, Instant until) {
    }

    private final Map<String, Failures> failures = new HashMap<>();

    public synchronized void check(String email) {
        failures.values().removeIf(f -> f.until.isBefore(Instant.now()));
        var f = failures.get(email);
        if (f != null && f.count >= MAX_FAILURES)
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Слишком много попыток. Попробуйте через 15 минут");
    }

    public synchronized void failed(String email) {
        var f = failures.get(email);
        failures.put(email, new Failures(f == null ? 1 : f.count + 1, Instant.now().plus(WINDOW)));
    }

    public synchronized void succeeded(String email) {
        failures.remove(email);
    }
}
