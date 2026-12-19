package kg.venera.crm.telegram;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Получает сообщения, которые пишут боту. Сервер сам спрашивает Telegram о новых сообщениях,
 * поэтому бот работает и на обычном компьютере, без адреса в интернете.
 */
@Component
@RequiredArgsConstructor
public class TelegramPoller {
    private static final Logger log = LoggerFactory.getLogger(TelegramPoller.class);
    private final TelegramClient telegram;
    private final TelegramService service;
    private volatile boolean running = true;

    @EventListener(ApplicationReadyEvent.class)
    void start() {
        if (!telegram.enabled()) {
            log.info("Telegram-бот выключен: в backend/.env нет строки TELEGRAM_BOT_TOKEN=...");
            return;
        }
        try {
            log.info("Telegram-бот @{} запущен. Напишите ему /chatid", telegram.username());
        } catch (RuntimeException e) {
            log.warn("Telegram-бот не запустился: {}. Проверьте токен в backend/.env", e.getMessage());
            return;
        }
        Thread.ofPlatform().daemon().name("telegram-poll").start(this::loop);
    }

    @PreDestroy
    void stop() {
        running = false;
    }

    private void loop() {
        long offset = 0;
        while (running) {
            try {
                for (var update : telegram.updates(offset)) {
                    offset = ((Number) update.get("update_id")).longValue() + 1;
                    handle(update);
                }
            } catch (RuntimeException e) {
                if (!running) return;
                log.warn("Telegram недоступен: {}", e.getMessage());
                pause();
            }
        }
    }

    private void handle(Map<String, Object> update) {
        if (!(update.get("message") instanceof Map<?, ?> message) || !(message.get("text") instanceof String text)) return;
        long chatId = ((Number) ((Map<?, ?>) message.get("chat")).get("id")).longValue();
        if (text.startsWith("/start ")) {
            boolean ok = service.connect(text.substring(7).strip(), chatId);
            telegram.sendLater(chatId, ok
                    ? "Готово! Уведомления о записях в Venera Vizazh будут приходить сюда."
                    : "Ссылка устарела. Откройте сайт и нажмите «Подключить Telegram» ещё раз.");
        } else if (text.startsWith("/chatid")) {
            telegram.sendLater(chatId, "Номер этого чата: " + chatId);
        } else {
            telegram.sendLater(chatId, "Я присылаю уведомления о записях Venera Vizazh. Подключить их можно на сайте, в разделе «Мои записи».");
        }
    }

    private static void pause() {
        try {
            Thread.sleep(5000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
