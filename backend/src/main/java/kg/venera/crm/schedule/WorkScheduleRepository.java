package kg.venera.crm.schedule;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface WorkScheduleRepository extends JpaRepository<WorkSchedule, Long> {
    Optional<WorkSchedule> findByEmployeeIdAndWeekday(Long employeeId, int weekday);

    List<WorkSchedule> findByEmployeeIdOrderByWeekday(Long employeeId);

    @Modifying
    @Query("delete from WorkSchedule w where w.employeeId = :employeeId")
    void deleteAllOf(Long employeeId);
}
