package kg.venera.crm;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.springframework.boot.SpringApplication;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Локальный запуск для разработки и показа: mvn spring-boot:test-run
 * Сам поднимает PostgreSQL и загружает тестовые данные. Данные хранятся в папке backend/.demo-db.
 */
public class DemoApplication {
    public static void main(String[] args) throws IOException {
        var db = EmbeddedPostgres.builder()
                .setDataDirectory(Path.of(".demo-db"))
                .setCleanDataDirectory(false)
                .start();
        System.setProperty("spring.datasource.url", db.getJdbcUrl("postgres", "postgres"));
        System.setProperty("spring.datasource.username", "postgres");
        System.setProperty("spring.profiles.active", "demo");
        SpringApplication.from(CrmApplication::main).run(args);
    }
}
