package com.hotelbooking.application.booking;

import com.hotelbooking.application.inventory.InventoryService;
import com.hotelbooking.application.port.LockManager;
import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.booking.BookingId;
import com.hotelbooking.domain.booking.BookingRepository;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.pricing.PricingStrategy;
import com.hotelbooking.domain.property.Property;
import com.hotelbooking.domain.property.PropertyRepository;
import com.hotelbooking.domain.property.RoomType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    private final PropertyRepository propertyRepository;
    private final BookingRepository bookingRepository;
    private final InventoryService inventoryService;
    private final PricingStrategy pricingStrategy;
    private final LockManager lockManager;
    private final BookingProperties bookingProperties;
    private final Clock clock;

    public BookingService(PropertyRepository propertyRepository, BookingRepository bookingRepository,
                          InventoryService inventoryService, PricingStrategy pricingStrategy, LockManager lockManager,
                          BookingProperties bookingProperties, Clock clock) {
        this.propertyRepository = propertyRepository;
        this.bookingRepository = bookingRepository;
        this.inventoryService = inventoryService;
        this.pricingStrategy = pricingStrategy;
        this.lockManager = lockManager;
        this.bookingProperties = bookingProperties;
        this.clock = clock;
    }

    /**
     * Prices the stay, takes one room out of inventory and returns a booking that waits for payment.
     * The booking is built before the room is reserved, so invalid input never touches inventory.
     */
    public Booking createBooking(CreateBookingCommand command) {
        Property property = propertyRepository.getById(command.propertyId());
        RoomType roomType = property.roomType(command.roomTypeId());
        StayDates stay = command.stay();
        stay.ensureBookableOn(LocalDate.now(clock), bookingProperties.maxStayNights(),
                bookingProperties.maxDaysAhead());
        roomType.ensureCanHost(command.guests());

        Money totalPrice = pricingStrategy.priceFor(roomType, stay);
        Booking booking = Booking.hold(property.id(), roomType.id(), command.guestName(), command.guests(), stay,
                totalPrice, clock.instant(), bookingProperties.holdDuration());

        inventoryService.reserve(roomType.id(), stay);
        bookingRepository.save(booking);
        log.info("Booking {} holds {} at {} for {} until {}",
                booking.id(), roomType.name(), property.name(), stay, booking.holdExpiresAt());
        return booking;
    }

    public Booking getBooking(BookingId bookingId) {
        return bookingRepository.getById(bookingId);
    }

    /**
     * Expires bookings whose payment hold has run out and returns their rooms to inventory. A booking whose
     * lock is taken is being paid or cancelled right now, perhaps waiting on a slow gateway, so the sweep
     * skips it rather than waiting; the next sweep picks it up if it is still unpaid.
     */
    public int expireStaleHolds() {
        Instant now = clock.instant();
        int expiredCount = 0;
        for (Booking booking : bookingRepository.findExpiredHolds(now)) {
            try {
                if (lockManager.tryWithLock(booking.id(), () -> expireIfStillHeld(booking.id(), now)).orElse(false)) {
                    expiredCount++;
                }
            } catch (RuntimeException failure) {
                // One broken booking must not stop the others from expiring; the next sweep tries it again.
                log.error("Could not expire booking {}", booking.id(), failure);
            }
        }
        if (expiredCount > 0) {
            log.info("Expired {} unpaid bookings and released their rooms", expiredCount);
        }
        return expiredCount;
    }

    private boolean expireIfStillHeld(BookingId bookingId, Instant now) {
        // Re-read under the lock: the guest may have paid or cancelled since findExpiredHolds ran.
        Booking booking = bookingRepository.getById(bookingId);
        if (!booking.isHoldExpired(now)) {
            return false;
        }
        booking.expire(now);
        // No transaction: saving before releasing means a failure here leaks a room rather than selling it twice.
        bookingRepository.save(booking);
        inventoryService.release(booking.roomTypeId(), booking.stay());
        return true;
    }
}
