package kg.venera.crm.assistant;

import kg.venera.crm.common.ApiException;
import org.springframework.http.HttpStatus;

public class AiUnavailableException extends ApiException {
    public AiUnavailableException() {
        super(HttpStatus.SERVICE_UNAVAILABLE, "AI-помощник сейчас недоступен. Запишитесь обычным способом или попробуйте позже");
    }
}
