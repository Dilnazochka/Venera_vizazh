package kg.venera.crm.catalog;

import jakarta.persistence.*;
import kg.venera.crm.auth.User;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;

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
    private int experienceYears;
    private boolean active = true;
    @ManyToMany
    @JoinTable(name = "employee_services",
            joinColumns = @JoinColumn(name = "employee_id"), inverseJoinColumns = @JoinColumn(name = "service_id"))
    private Set<SalonService> services = new HashSet<>();

    public boolean provides(SalonService s) {
        return services.stream().anyMatch(x -> x.getId().equals(s.getId()));
    }
}
