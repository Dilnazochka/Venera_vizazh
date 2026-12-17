package kg.venera.crm.catalog;

import jakarta.persistence.*;
import kg.venera.crm.auth.User;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "employees")
@Getter
@Setter
@NoArgsConstructor
public class Employee {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(fetch = FetchType.LAZY)
    private User user;
    private String name;
    private String specialization;
    private Integer experienceYears;
    /** Нет расписания: запись только по договорённости, через администратора. */
    private boolean byRequest;
    private boolean active = true;
    /** Какие услуги выполняет мастер и сколько они у него стоят: id услуги -> цена. */
    @ElementCollection
    @CollectionTable(name = "employee_services", joinColumns = @JoinColumn(name = "employee_id"))
    @MapKeyColumn(name = "service_id")
    private Map<Long, Price> prices = new HashMap<>();
}
