package kg.venera.crm.notification;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "notifications")
@Getter
@NoArgsConstructor
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private String type;
    private String text;
    private Instant readAt;
    private Instant createdAt = Instant.now();

    public Notification(Long userId, String type, String text) {
        this.userId = userId;
        this.type = type;
        this.text = text;
    }
}
