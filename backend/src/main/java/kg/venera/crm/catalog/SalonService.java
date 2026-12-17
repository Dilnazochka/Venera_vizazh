package kg.venera.crm.catalog;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Услуга салона, например «Свадебный макияж». */
@Entity
@Table(name = "services")
@Getter
@Setter
@NoArgsConstructor
public class SalonService {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    private ServiceCategory category;
    private String name;
    private String description;
    private int priceFrom;
    private int priceTo;
    private int durationMin;
    private boolean active = true;
}
