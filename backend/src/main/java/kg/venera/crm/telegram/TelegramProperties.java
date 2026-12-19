package kg.venera.crm.telegram;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("telegram")
public record TelegramProperties(String token, String salonChatId, String apiUrl, int pollSeconds) {
    public boolean enabled() {
        return token != null && !token.isBlank();
    }

    public Long salonChat() {
        return salonChatId == null || salonChatId.isBlank() ? null : Long.valueOf(salonChatId.strip());
    }
}
