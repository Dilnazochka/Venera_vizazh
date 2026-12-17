package kg.venera.crm.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ServiceRepository extends JpaRepository<SalonService, Long> {
    @Query("select s from SalonService s join fetch s.category c order by c.id, s.id")
    List<SalonService> findAllWithCategory();
}
