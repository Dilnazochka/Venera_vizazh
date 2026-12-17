package kg.venera.crm.assistant;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("ai")
public record AiProperties(String baseUrl, String model, String apiKey, int messagesPerHour) {
    public boolean enabled() {
        return apiKey != null && !apiKey.isBlank();
    }
}
