package kg.venera.crm.assistant;

import java.util.List;
import java.util.Map;

/** Языковая модель. Отдельный интерфейс нужен, чтобы можно было сменить поставщика AI. */
public interface LlmClient {
    /** Отправляет диалог и описание функций, возвращает ответ модели в формате OpenAI. */
    Map<String, Object> chat(List<Map<String, Object>> messages, List<Map<String, Object>> tools);
}
