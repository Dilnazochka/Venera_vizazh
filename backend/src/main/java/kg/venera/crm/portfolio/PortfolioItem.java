package kg.venera.crm.portfolio;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "portfolio_items")
@Getter
@Setter
@NoArgsConstructor
public class PortfolioItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long employeeId;
    private Long serviceId;
    /** Имя файла в папке uploads. */
    private String image;
    private String description;
    /** Человек на фото согласен на публикацию. Без этого база не даст показать фото на сайте. */
    private boolean clientConsent;
    private boolean visible;
}
