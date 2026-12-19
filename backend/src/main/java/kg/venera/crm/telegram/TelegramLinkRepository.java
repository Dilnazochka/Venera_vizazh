package kg.venera.crm.telegram;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TelegramLinkRepository extends JpaRepository<TelegramLink, String> {
    @Modifying
    @Query("delete from TelegramLink t where t.userId = :userId")
    void deleteAllOf(Long userId);
}
