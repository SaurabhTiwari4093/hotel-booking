package com.hotelbooking.domain.common;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.stream.Stream;

/**
 * The nights a guest stays: from the check-in date up to, but not including, the check-out date.
 * A stay from the 10th to the 12th covers the nights of the 10th and the 11th, so another guest
 * can check in on the 12th.
 */
public record StayDates(LocalDate checkIn, LocalDate checkOut) {

    public StayDates {
        Guard.notNull(checkIn, "checkIn");
        Guard.notNull(checkOut, "checkOut");
        Guard.require(checkOut.isAfter(checkIn), "checkOut must be after checkIn");
    }

    public int numberOfNights() {
        return Math.toIntExact(ChronoUnit.DAYS.between(checkIn, checkOut));
    }

    /** Each night of the stay, named by the date it starts on. */
    public Stream<LocalDate> nights() {
        return checkIn.datesUntil(checkOut);
    }

    /**
     * Checks the stay can be booked today: it starts between today and {@code maxDaysAhead} days from now, and
     * lasts at most {@code maxNights}. Lengths are compared as longs, because {@link #numberOfNights()} would
     * throw for a stay beyond the int range.
     */
    public void ensureBookableOn(LocalDate today, int maxNights, int maxDaysAhead) {
        Guard.require(!checkIn.isBefore(today), "checkIn must not be in the past");
        Guard.require(ChronoUnit.DAYS.between(today, checkIn) <= maxDaysAhead,
                "checkIn can be at most " + maxDaysAhead + " days ahead");
        Guard.require(ChronoUnit.DAYS.between(checkIn, checkOut) <= maxNights,
                "a stay cannot be longer than " + maxNights + " nights");
    }

    @Override
    public String toString() {
        return checkIn + " to " + checkOut;
    }
}
