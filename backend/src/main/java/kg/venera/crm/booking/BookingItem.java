package kg.venera.crm.booking;

import jakarta.persistence.*;
import kg.venera.crm.catalog.Employee;
import kg.venera.crm.catalog.SalonService;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Услуга внутри записи. База готова к нескольким услугам, в MVP у записи одна услуга. */
@Entity
@Table(name = "booking_items")
@Getter
@Setter
@NoArgsConstructor
public class BookingItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    private Booking booking;
    @ManyToOne(fetch = FetchType.LAZY)
    private SalonService service;
    @ManyToOne(fetch = FetchType.LAZY)
    private Employee employee;
    private Instant startAt;
    private Instant endAt;
    private int priceFrom;
    /** null значит «от priceFrom». */
    private Integer priceTo;
    /** Доплата за раннее время, уже входит в цену. */
    private int surcharge;
    /** false после отмены: время снова свободно. */
    private boolean active = true;
}
