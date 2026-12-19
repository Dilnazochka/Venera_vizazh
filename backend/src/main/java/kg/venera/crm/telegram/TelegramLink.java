package kg.venera.crm.telegram;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "telegram_links")
@Getter
@NoArgsConstructor
public class TelegramLink {
    @Id
    private String code;
    private Long userId;
    private Instant createdAt = Instant.now();

    public TelegramLink(String code, Long userId) {
        this.code = code;
        this.userId = userId;
    }
}
