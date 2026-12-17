package kg.venera.crm.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService auth;

    public record RegisterRequest(
            @NotBlank(message = "Укажите email") @Email(message = "Проверьте email") @Size(max = 255, message = "Email слишком длинный") String email,
            @NotBlank(message = "Укажите пароль") String password,
            @NotBlank(message = "Укажите имя") @Size(max = 120, message = "Имя слишком длинное") String name,
            @NotBlank(message = "Укажите телефон") @Pattern(regexp = "[+0-9 ()-]{6,30}", message = "Проверьте номер телефона") String phone) {
    }

    public record LoginRequest(@NotBlank(message = "Укажите email") String email,
                               @NotBlank(message = "Укажите пароль") String password) {
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    AuthService.Session register(@Valid @RequestBody RegisterRequest r) {
        return auth.register(r.email, r.password, r.name, r.phone);
    }

    @PostMapping("/login")
    AuthService.Session login(@Valid @RequestBody LoginRequest r) {
        return auth.login(r.email, r.password);
    }

    @GetMapping("/me")
    AuthService.Profile me(@AuthenticationPrincipal Jwt jwt) {
        return auth.profile(Actor.of(jwt).userId());
    }
}
