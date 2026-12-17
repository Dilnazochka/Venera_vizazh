package kg.venera.crm.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    Optional<Employee> findByUserId(Long userId);

    @Query("select distinct e from Employee e left join fetch e.services order by e.id")
    List<Employee> findAllWithServices();
}
