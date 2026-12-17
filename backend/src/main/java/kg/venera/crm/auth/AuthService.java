package kg.venera.crm.auth;

import kg.venera.crm.catalog.EmployeeRepository;
import kg.venera.crm.common.ApiException;
import kg.venera.crm.customer.Customer;
import kg.venera.crm.customer.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository users;
    private final CustomerRepository customers;
    private final EmployeeRepository employees;
    private final PasswordEncoder encoder;
    private final JwtEncoder jwtEncoder;
    private final LoginLimiter limiter;
    @Value("${security.token-hours}")
    private long tokenHours;

    public record Profile(long id, String email, Role role, String name) {
    }

    public record Session(String token, Profile user) {
    }

    @Transactional
    public Session register(String email, String password, String name, String phone) {
        var user = createUser(email, password, Role.CLIENT);
        customers.save(new Customer(user, name.strip(), phone.strip()));
        return session(user);
    }

    @Transactional
    public User createUser(String email, String password, Role role) {
        email = normalize(email);
        if (password.length() < 8) throw ApiException.badRequest("Пароль должен быть не короче 8 символов");
        // BCrypt учитывает только первые 72 байта
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) throw ApiException.badRequest("Пароль слишком длинный");
        if (users.existsByEmailIgnoreCase(email)) throw ApiException.conflict("Этот email уже зарегистрирован");
        return users.saveAndFlush(new User(email, encoder.encode(password), role));
    }

    @Transactional(readOnly = true)
    public Session login(String email, String password) {
        email = normalize(email);
        limiter.check(email);
        var user = users.findByEmailIgnoreCase(email).orElse(null);
        if (user == null || !user.isEnabled() || !encoder.matches(password, user.getPasswordHash())) {
            limiter.failed(email);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Неверный email или пароль");
        }
        limiter.succeeded(email);
        return session(user);
    }

    @Transactional(readOnly = true)
    public Profile profile(long userId) {
        return profile(users.findById(userId).orElseThrow(() -> ApiException.notFound("Пользователь не найден")));
    }

    private Profile profile(User u) {
        String name = switch (u.getRole()) {
            case CLIENT -> customers.findByUserId(u.getId()).map(Customer::getName).orElse(u.getEmail());
            case MASTER -> employees.findByUserId(u.getId()).map(e -> e.getName()).orElse(u.getEmail());
            case ADMIN -> "Администратор";
        };
        return new Profile(u.getId(), u.getEmail(), u.getRole(), name);
    }

    private Session session(User u) {
        var now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .subject(u.getId().toString())
                .claim("role", u.getRole().name())
                .issuedAt(now)
                .expiresAt(now.plus(Duration.ofHours(tokenHours)))
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return new Session(jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue(), profile(u));
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
