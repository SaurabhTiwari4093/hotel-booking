package com.hotelbooking.domain.booking;

import com.hotelbooking.domain.common.NotFoundException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BookingRepository {

    Booking save(Booking booking);

    Optional<Booking> findById(BookingId bookingId);

    /** Bookings still waiting for payment whose hold ended at or before {@code now}. */
    List<Booking> findExpiredHolds(Instant now);

    default Booking getById(BookingId bookingId) {
        return findById(bookingId).orElseThrow(() -> new NotFoundException("Booking", bookingId));
    }
}
