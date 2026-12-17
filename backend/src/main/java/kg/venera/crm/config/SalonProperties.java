package kg.venera.crm.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;

/** Правила салона из application.yml. */
@ConfigurationProperties("salon")
public record SalonProperties(ZoneId zone, int slotStepMin, int bookingDaysAhead, int changeLimitHours) {
}
