package kg.venera.crm.schedule;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface TimeOffRepository extends JpaRepository<TimeOff, Long> {
    @Query("select t from TimeOff t where t.employeeId = :employeeId and t.startAt < :to and t.endAt > :from")
    List<TimeOff> overlapping(Long employeeId, Instant from, Instant to);

    List<TimeOff> findByEmployeeIdAndEndAtAfterOrderByStartAt(Long employeeId, Instant now);
}
