package kg.venera.crm.portfolio;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PortfolioRepository extends JpaRepository<PortfolioItem, Long> {
    List<PortfolioItem> findByVisibleTrueOrderById();

    List<PortfolioItem> findAllByOrderById();
}
