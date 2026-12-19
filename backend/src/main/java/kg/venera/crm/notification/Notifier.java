package kg.venera.crm.notification;

import kg.venera.crm.auth.User;
import kg.venera.crm.telegram.TelegramClient;
import kg.venera.crm.telegram.TelegramProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Уведомление на сайте и копия в Telegram, если он подключён. */
@Component
@RequiredArgsConstructor
public class Notifier {
    private final NotificationRepository notifications;
    private final TelegramClient telegram;
    private final TelegramProperties tg;

    public void user(User user, String type, String text) {
        if (user == null) return;
        notifications.save(new Notification(user.getId(), type, text));
        var chat = user.getTelegramChatId();
        if (chat != null) afterCommit(() -> telegram.sendLater(chat, text));
    }

    /** Сообщение в Telegram-чат салона. */
    public void salon(String text) {
        var chat = tg.salonChat();
        if (chat != null) afterCommit(() -> telegram.sendLater(chat, text));
    }

    /** Отправляем, только когда запись точно сохранена в базе. */
    private static void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}
