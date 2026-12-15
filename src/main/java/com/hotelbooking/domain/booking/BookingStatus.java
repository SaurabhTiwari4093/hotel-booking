package com.hotelbooking.domain.booking;

import java.util.EnumSet;
import java.util.Set;

/**
 * The booking lifecycle. Every allowed move is listed here, so the full state machine reads in one place:
 *
 * <pre>
 * PENDING_PAYMENT ──payment succeeded──▶ CONFIRMED ──guest cancels──▶ CANCELLING ──refund sent──▶ CANCELLED
 *        │  └────────cancelled before paying─────────────────────────────────────────────────────▶ CANCELLED
 *        └──hold ran out──▶ EXPIRED
 * </pre>
 *
 * CANCELLING records that the guest has cancelled a paid booking while the refund is still owed: the decision
 * is final, and a retry only completes the refund.
 */
public enum BookingStatus {
    PENDING_PAYMENT,
    CONFIRMED,
    CANCELLING,
    CANCELLED,
    EXPIRED;

    public boolean canMoveTo(BookingStatus next) {
        return nextStatuses().contains(next);
    }

    private Set<BookingStatus> nextStatuses() {
        return switch (this) {
            case PENDING_PAYMENT -> EnumSet.of(CONFIRMED, CANCELLED, EXPIRED);
            case CONFIRMED -> EnumSet.of(CANCELLING);
            case CANCELLING -> EnumSet.of(CANCELLED);
            case CANCELLED, EXPIRED -> EnumSet.noneOf(BookingStatus.class);
        };
    }
}
