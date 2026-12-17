package kg.venera.crm.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.LocalTime;
import java.time.ZoneId;

/** Правила салона из application.yml. */
@ConfigurationProperties("salon")
public record SalonProperties(ZoneId zone, int slotStepMin, int bookingDaysAhead, int noticeHours, int changeLimitHours,
                              LocalTime earlyFrom, int earlySurcharge, LocalTime veryEarlyBefore, int veryEarlySurcharge,
                              LocalTime latest, String uploads, String contacts) {
    public int surchargeBeforeOpening(LocalTime start) {
        return start.isBefore(veryEarlyBefore) ? veryEarlySurcharge : earlySurcharge;
    }
}
