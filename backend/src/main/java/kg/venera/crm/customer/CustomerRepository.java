package kg.venera.crm.customer;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    Optional<Customer> findByUserId(Long userId);

    Optional<Customer> findFirstByPhoneAndNameIgnoreCase(String phone, String name);

    @Query("select c from Customer c where lower(c.name) like lower(concat('%', :q, '%')) or c.phone like concat('%', :q, '%') order by c.name")
    List<Customer> search(String q, Limit limit);
}
