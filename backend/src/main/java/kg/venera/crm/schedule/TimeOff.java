package kg.venera.crm.schedule;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Отпуск, больничный или другое время, когда мастер не работает. */
@Entity
@Table(name = "time_off")
@Getter
@Setter
@NoArgsConstructor
public class TimeOff {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long employeeId;
    private Instant startAt;
    private Instant endAt;
    private String reason;
}
