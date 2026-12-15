package com.hotelbooking.infrastructure.scheduling;

import com.hotelbooking.application.booking.BookingService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Regularly returns rooms held by unpaid bookings to inventory, so they become searchable again. */
@Component
public class BookingExpiryScheduler {

    private final BookingService bookingService;

    public BookingExpiryScheduler(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @Scheduled(fixedDelayString = "${hotel-booking.booking.expiry-sweep-interval:PT1M}")
    public void expireStaleHolds() {
        bookingService.expireStaleHolds();
    }
}
