package com.hotelbooking.support;

import com.hotelbooking.application.booking.BookingProperties;
import com.hotelbooking.application.booking.BookingService;
import com.hotelbooking.application.booking.CreateBookingCommand;
import com.hotelbooking.application.cancellation.CancellationService;
import com.hotelbooking.application.inventory.InventoryService;
import com.hotelbooking.application.payment.PaymentResult;
import com.hotelbooking.application.payment.PaymentService;
import com.hotelbooking.application.property.AddPropertyCommand;
import com.hotelbooking.application.property.AddPropertyCommand.NewRoomType;
import com.hotelbooking.application.property.PropertyService;
import com.hotelbooking.application.search.PropertySearchService;
import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.cancellation.CancellationPolicy;
import com.hotelbooking.domain.cancellation.FlexibleCancellationPolicy;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.payment.UpiPayment;
import com.hotelbooking.domain.pricing.StandardPricingStrategy;
import com.hotelbooking.domain.property.Amenity;
import com.hotelbooking.domain.property.Location;
import com.hotelbooking.domain.property.OwnerId;
import com.hotelbooking.domain.property.Property;
import com.hotelbooking.domain.property.RoomType;
import com.hotelbooking.infrastructure.config.TimeConfig;
import com.hotelbooking.infrastructure.lock.InMemoryLockManager;
import com.hotelbooking.infrastructure.persistence.InMemoryBookingRepository;
import com.hotelbooking.infrastructure.persistence.InMemoryInventoryRepository;
import com.hotelbooking.infrastructure.persistence.InMemoryOwnerRepository;
import com.hotelbooking.infrastructure.persistence.InMemoryPaymentRepository;
import com.hotelbooking.infrastructure.persistence.InMemoryPropertyRepository;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The application services wired to the real in-memory adapters, a fake payment gateway and a clock that
 * starts on {@link #TODAY}. Tests exercise real collaborators; the only fakes are time and the gateway.
 */
public final class TestBookingSystem {

    /** A fixed date, so tests never depend on the real calendar. */
    public static final LocalDate TODAY = LocalDate.of(2027, 1, 4);
    public static final Duration HOLD_DURATION = Duration.ofMinutes(15);
    private static final ZoneId ZONE = TimeConfig.PLATFORM_ZONE;

    public final MutableClock clock = new MutableClock(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);
    public final FakePaymentGateway paymentGateway = new FakePaymentGateway();
    public final InMemoryPaymentRepository paymentRepository = new InMemoryPaymentRepository();
    public final InMemoryLockManager lockManager = new InMemoryLockManager();
    public final InventoryService inventoryService;
    public final PropertyService propertyService;
    public final PropertySearchService searchService;
    public final BookingService bookingService;
    public final PaymentService paymentService;
    public final CancellationService cancellationService;

    public TestBookingSystem() {
        this(new FlexibleCancellationPolicy(2, 50));
    }

    public TestBookingSystem(CancellationPolicy cancellationPolicy) {
        var pricingStrategy = new StandardPricingStrategy();
        var bookingProperties = new BookingProperties(HOLD_DURATION, 30, 365);
        var propertyRepository = new InMemoryPropertyRepository();
        var bookingRepository = new InMemoryBookingRepository();

        inventoryService = new InventoryService(new InMemoryInventoryRepository(), lockManager);
        propertyService = new PropertyService(new InMemoryOwnerRepository(), propertyRepository, inventoryService);
        searchService = new PropertySearchService(propertyRepository, inventoryService, pricingStrategy,
                bookingProperties, clock);
        bookingService = new BookingService(propertyRepository, bookingRepository, inventoryService, pricingStrategy,
                lockManager, bookingProperties, clock);
        paymentService = new PaymentService(bookingRepository, paymentRepository, paymentGateway, lockManager, clock);
        cancellationService = new CancellationService(bookingRepository, paymentRepository, inventoryService,
                cancellationPolicy, paymentGateway, lockManager, clock);
    }

    /** A stay starting {@code daysFromToday} after {@link #TODAY}. */
    public static StayDates stay(int daysFromToday, int nights) {
        LocalDate checkIn = TODAY.plusDays(daysFromToday);
        return new StayDates(checkIn, checkIn.plusDays(nights));
    }

    public static NewRoomType roomType(String name, int capacity, int totalRooms, long nightlyRate) {
        return new NewRoomType(name, capacity, totalRooms, Money.of(nightlyRate));
    }

    public Property onboard(String propertyName, String city, String locality, int stars, Set<Amenity> amenities,
                            NewRoomType... roomTypes) {
        OwnerId ownerId = propertyService.registerOwner(propertyName + " Owner").id();
        return propertyService.addProperty(new AddPropertyCommand(ownerId, propertyName,
                new Location(city, locality, null), stars, amenities, List.of(roomTypes)));
    }

    /** One room for two guests at 2000 a night: the smallest inventory that can be double-booked. */
    public Property onboardSingleRoomHomestay() {
        return onboard("Green Leaf Homestay", "Bengaluru", "Koramangala", 3, Set.of(Amenity.WIFI),
                roomType("Garden Room", 2, 1, 2000));
    }

    public Booking book(Property property, StayDates stay) {
        RoomType roomType = property.roomTypes().getFirst();
        return bookingService.createBooking(
                new CreateBookingCommand(property.id(), roomType.id(), "Asha", 2, stay));
    }

    public PaymentResult pay(Booking booking) {
        return paymentService.pay(booking.id(), UUID.randomUUID().toString(), new UpiPayment("asha@okbank"));
    }

    public int availableRooms(Property property, StayDates stay) {
        return inventoryService.availableRooms(property.roomTypes().getFirst().id(), stay);
    }
}
