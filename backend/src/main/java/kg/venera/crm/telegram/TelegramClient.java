package kg.venera.crm.telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Вызывает Telegram Bot API. */
@Component
public class TelegramClient {
    private static final Logger log = LoggerFactory.getLogger(TelegramClient.class);
    private final TelegramProperties tg;
    private final JsonMapper json;
    private final RestClient http;
    /** Сообщения уходят в отдельном потоке: запись не ждёт ответа Telegram и не ломается из-за него. */
    private final ExecutorService outbox = Executors.newSingleThreadExecutor(r -> Thread.ofPlatform().daemon().name("telegram-send").unstarted(r));
    private volatile String username;

    public TelegramClient(TelegramProperties tg, JsonMapper json) {
        this.tg = tg;
        this.json = json;
        var timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(10));
        timeouts.setReadTimeout(Duration.ofSeconds(tg.pollSeconds() + 10L));
        this.http = RestClient.builder().requestFactory(timeouts).build();
    }

    public boolean enabled() {
        return tg.enabled();
    }

    public void sendLater(long chatId, String text) {
        if (!enabled()) return;
        outbox.submit(() -> {
            try {
                call("sendMessage", Map.of("chat_id", chatId, "text", text));
            } catch (RuntimeException e) {
                log.warn("Не удалось отправить сообщение в Telegram: {}", e.getMessage());
            }
        });
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> updates(long offset) {
        return (List<Map<String, Object>>) call("getUpdates", Map.of("offset", offset, "timeout", tg.pollSeconds(), "allowed_updates", List.of("message")));
    }

    /** Имя бота для ссылки t.me/имя. */
    @SuppressWarnings("unchecked")
    public String username() {
        if (username == null) username = (String) ((Map<String, Object>) call("getMe", Map.of())).get("username");
        return username;
    }

    private Object call(String method, Map<String, Object> body) {
        try {
            return send(method, body);
        } catch (org.springframework.web.client.RestClientResponseException e) {
            // 401 значит неверный токен, 409 значит этого бота уже слушает другая программа
            throw new IllegalStateException("Telegram ответил " + e.getStatusCode().value() + " " + e.getResponseBodyAsString());
        }
    }

    private Object send(String method, Map<String, Object> body) {
        Map<String, Object> response = http.post().uri(tg.apiUrl() + "/bot" + tg.token().strip() + "/" + method)
                .contentType(MediaType.APPLICATION_JSON).body(json.writeValueAsBytes(body))
                .retrieve().body(new ParameterizedTypeReference<>() {
                });
        if (response == null || !Boolean.TRUE.equals(response.get("ok"))) throw new IllegalStateException("Telegram ответил ошибкой");
        return response.get("result");
    }
}
