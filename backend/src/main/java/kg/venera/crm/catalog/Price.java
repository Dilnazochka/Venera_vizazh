package kg.venera.crm.catalog;

import jakarta.persistence.Embeddable;

/** Цена мастера за услугу в сомах. priceTo = null значит «от priceFrom». */
@Embeddable
public record Price(int priceFrom, Integer priceTo) {
    public Price plus(int amount) {
        return new Price(priceFrom + amount, priceTo == null ? null : priceTo + amount);
    }

    public String text() {
        if (priceTo == null) return "от " + priceFrom + " сом";
        return (priceTo == priceFrom ? "" + priceFrom : priceFrom + "-" + priceTo) + " сом";
    }
}
