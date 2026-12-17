package kg.venera.crm.customer;

import jakarta.persistence.*;
import kg.venera.crm.auth.User;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "customers")
@Getter
@Setter
@NoArgsConstructor
public class Customer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    /** null, если клиента записал администратор по телефону. */
    @OneToOne(fetch = FetchType.LAZY)
    private User user;
    private String name;
    private String phone;
    private String notes;

    public Customer(User user, String name, String phone) {
        this.user = user;
        this.name = name;
        this.phone = phone;
    }
}
