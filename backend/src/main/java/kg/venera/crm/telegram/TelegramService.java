package kg.venera.crm.telegram;

import kg.venera.crm.auth.UserRepository;
import kg.venera.crm.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/** Связывает аккаунт на сайте с чатом в Telegram. */
@Service
@RequiredArgsConstructor
public class TelegramService {
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(30);
    private final TelegramLinkRepository links;
    private final UserRepository users;
    private final TelegramClient telegram;
    private final SecureRandom random = new SecureRandom();

    public record Status(boolean enabled, boolean linked) {
    }

    @Transactional(readOnly = true)
    public Status status(long userId) {
        return new Status(telegram.enabled(), users.findById(userId).map(u -> u.getTelegramChatId() != null).orElse(false));
    }

    /** Ссылка на бота с одноразовым кодом. */
    @Transactional
    public String link(long userId) {
        if (!telegram.enabled()) throw ApiException.conflict("Уведомления в Telegram пока не подключены в салоне");
        links.deleteAllOf(userId);
        var bytes = new byte[16];
        random.nextBytes(bytes);
        var code = HexFormat.of().formatHex(bytes);
        links.save(new TelegramLink(code, userId));
        String username;
        try {
            username = telegram.username();
        } catch (RuntimeException e) {
            throw ApiException.conflict("Telegram сейчас недоступен. Попробуйте позже");
        }
        return "https://t.me/" + username + "?start=" + code;
    }

    /** Бот получил /start код. Возвращает true, если код верный. */
    @Transactional
    public boolean connect(String code, long chatId) {
        var link = links.findById(code).orElse(null);
        if (link == null) return false;
        links.delete(link);
        if (link.getCreatedAt().plus(CODE_LIFETIME).isBefore(Instant.now())) return false;
        users.findById(link.getUserId()).ifPresent(u -> u.setTelegramChatId(chatId));
        return true;
    }

    @Transactional
    public void disconnect(long userId) {
        users.findById(userId).ifPresent(u -> u.setTelegramChatId(null));
    }
}
