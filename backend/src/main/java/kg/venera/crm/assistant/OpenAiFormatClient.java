package kg.venera.crm.assistant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** Вызывает API в формате OpenAI. Его поддерживают Gemini и многие другие сервисы. */
@Component
public class OpenAiFormatClient implements LlmClient {
    private static final Logger log = LoggerFactory.getLogger(OpenAiFormatClient.class);
    private final AiProperties ai;
    private final JsonMapper json;
    private final RestClient http;

    public OpenAiFormatClient(AiProperties ai, JsonMapper json) {
        this.ai = ai;
        this.json = json;
        var timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(10));
        timeouts.setReadTimeout(Duration.ofSeconds(40));
        this.http = RestClient.builder().requestFactory(timeouts).build();
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> chat(List<Map<String, Object>> messages, List<Map<String, Object>> tools) {
        try {
            Map<String, Object> response = http.post().uri(ai.baseUrl() + "/chat/completions")
                    .header("Authorization", "Bearer " + ai.apiKey().strip())
                    .contentType(MediaType.APPLICATION_JSON)
                    // Готовый массив байтов: так в запросе есть Content-Length, без него часть сервисов отвечает ошибкой
                    .body(json.writeValueAsBytes(Map.of("model", ai.model(), "messages", messages, "tools", tools)))
                    .retrieve().body(new ParameterizedTypeReference<>() {
                    });
            var choice = ((List<Map<String, Object>>) response.get("choices")).getFirst();
            return (Map<String, Object>) choice.get("message");
        } catch (RestClientResponseException e) {
            // В журнал попадает причина отказа, но не ключ
            log.warn("AI-сервис ответил {}: {}", e.getStatusCode().value(), e.getResponseBodyAsString().lines().limit(12).toList());
            throw new AiUnavailableException();
        } catch (RestClientException | NullPointerException | ClassCastException | java.util.NoSuchElementException e) {
            log.warn("AI-сервис недоступен: {}", e.getMessage());
            throw new AiUnavailableException();
        }
    }
}
