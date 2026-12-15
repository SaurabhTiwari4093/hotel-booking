package com.hotelbooking.infrastructure.persistence;

import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.booking.BookingId;
import com.hotelbooking.domain.booking.BookingRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public class InMemoryBookingRepository extends InMemoryRepository<BookingId, Booking> implements BookingRepository {

    public InMemoryBookingRepository() {
        super(Booking::id);
    }

    @Override
    public List<Booking> findExpiredHolds(Instant now) {
        return all().filter(booking -> booking.isHoldExpired(now)).toList();
    }
}
