package kg.venera.crm.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Создаёт первого администратора из ADMIN_EMAIL и ADMIN_PASSWORD, если администратора ещё нет. */
@Component
@RequiredArgsConstructor
public class FirstAdmin implements ApplicationRunner {
    private final UserRepository users;
    private final AuthService auth;
    @Value("${admin.email}")
    private String email;
    @Value("${admin.password}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (!email.isBlank() && !users.existsByRole(Role.ADMIN)) auth.createUser(email, password, Role.ADMIN);
    }
}
