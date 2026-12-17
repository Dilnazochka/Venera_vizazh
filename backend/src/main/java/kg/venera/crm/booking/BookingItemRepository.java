package kg.venera.crm.booking;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingItemRepository extends JpaRepository<BookingItem, Long> {
    String FULL = "select i from BookingItem i join fetch i.booking b join fetch b.customer c left join fetch c.user "
            + "join fetch i.service join fetch i.employee e left join fetch e.user ";

    @Query("select i from BookingItem i where i.active and i.employee.id = :employeeId and i.startAt < :to and i.endAt > :from")
    List<BookingItem> activeOverlapping(Long employeeId, Instant from, Instant to);

    @Query(FULL + "where b.id = :id")
    Optional<BookingItem> ofBooking(Long id);

    @Query(FULL + "where b.requestKey = :key")
    Optional<BookingItem> byRequestKey(UUID key);

    @Query(FULL + "where c.user.id = :userId order by i.startAt desc")
    List<BookingItem> ofClient(Long userId);

    @Query(FULL + "where e.user.id = :userId and i.startAt >= :from order by i.startAt")
    List<BookingItem> ofMaster(Long userId, Instant from);

    @Query(FULL + "where c.id = :id order by i.startAt desc")
    List<BookingItem> ofCustomer(Long id);

    @Query(FULL + "where i.startAt >= :from and i.startAt < :to order by i.startAt")
    List<BookingItem> between(Instant from, Instant to);
}
