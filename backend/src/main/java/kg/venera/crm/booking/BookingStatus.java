package kg.venera.crm.booking;

public enum BookingStatus {
    PENDING, CONFIRMED, COMPLETED, NO_SHOW, CANCELLED;

    boolean canBecome(BookingStatus next) {
        return switch (this) {
            case PENDING -> next == CONFIRMED || next == CANCELLED;
            case CONFIRMED -> next == COMPLETED || next == NO_SHOW || next == CANCELLED;
            default -> false;
        };
    }

    boolean isOpen() {
        return this == PENDING || this == CONFIRMED;
    }
}
