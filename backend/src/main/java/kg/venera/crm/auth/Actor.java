package kg.venera.crm.auth;

import org.springframework.security.oauth2.jwt.Jwt;

/** Кто выполняет запрос. Данные берутся из проверенного токена, а не из тела запроса. */
public record Actor(long userId, Role role) {
    public static Actor of(Jwt jwt) {
        return new Actor(Long.parseLong(jwt.getSubject()), Role.valueOf(jwt.getClaimAsString("role")));
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
