package kg.venera.crm.catalog;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "service_categories")
@Getter
@NoArgsConstructor
public class ServiceCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    /** Можно ли записаться раньше начала рабочего дня за доплату. */
    private boolean earlyBooking;

    public ServiceCategory(String name) {
        this.name = name;
    }
}
