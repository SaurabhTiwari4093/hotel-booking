package com.hotelbooking.application.booking;

import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.booking.BookingStatus;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.common.NotFoundException;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.common.ValidationException;
import com.hotelbooking.domain.inventory.RoomUnavailableException;
import com.hotelbooking.domain.property.Property;
import com.hotelbooking.domain.property.RoomTypeId;
import com.hotelbooking.support.TestBookingSystem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.Semaphore;

import static com.hotelbooking.support.TestBookingSystem.HOLD_DURATION;
import static com.hotelbooking.support.TestBookingSystem.roomType;
import static com.hotelbooking.support.TestBookingSystem.stay;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingServiceTest {

    private static final StayDates STAY = stay(6, 2);

    private final TestBookingSystem system = new TestBookingSystem();
    private Property homestay;

    @BeforeEach
    void onboardHomestay() {
        homestay = system.onboardSingleRoomHomestay();
    }

    @Test
    void aNewBookingHoldsTheRoomAndWaitsForPayment() {
        Booking booking = system.book(homestay, STAY);

        assertThat(booking.status()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(booking.totalPrice()).isEqualTo(Money.of(4000));
        assertThat(system.availableRooms(homestay, STAY)).isZero();
    }

    @Test
    void theSameRoomCannotBeBookedForOverlappingDates() {
        system.book(homestay, STAY);

        assertThatThrownBy(() -> system.book(homestay, stay(7, 2)))
                .isInstanceOf(RoomUnavailableException.class);
    }

    @Test
    void tooManyGuestsIsRejectedWithoutTouchingInventory() {
        var command = new CreateBookingCommand(homestay.id(), homestay.roomTypes().getFirst().id(), "Asha", 3, STAY);

        assertThatThrownBy(() -> system.bookingService.createBooking(command))
                .isInstanceOf(ValidationException.class)
                .hasMessage("Garden Room hosts at most 2 guests");
        assertThat(system.availableRooms(homestay, STAY)).isEqualTo(1);
    }

    @Test
    void theRoomTypeMustBelongToTheProperty() {
        var command = new CreateBookingCommand(homestay.id(), RoomTypeId.newId(), "Asha", 2, STAY);

        assertThatThrownBy(() -> system.bookingService.createBooking(command))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void onlyOneOfManySimultaneousBookingsGetsTheLastRoom() throws Exception {
        int guestCount = 20;
        CountDownLatch startTogether = new CountDownLatch(1);
        List<Callable<Booking>> attempts = new ArrayList<>();
        for (int guest = 0; guest < guestCount; guest++) {
            attempts.add(() -> {
                startTogether.await();
                return system.book(homestay, STAY);
            });
        }

        List<Throwable> failures = new ArrayList<>();
        int successes = 0;
        try (ExecutorService executor = Executors.newFixedThreadPool(guestCount)) {
            List<Future<Booking>> results = attempts.stream().map(executor::submit).toList();
            startTogether.countDown();
            for (Future<Booking> result : results) {
                try {
                    result.get();
                    successes++;
                } catch (ExecutionException failure) {
                    failures.add(failure.getCause());
                }
            }
        }

        assertThat(successes).isEqualTo(1);
        assertThat(failures).hasSize(guestCount - 1).allMatch(RoomUnavailableException.class::isInstance);
        assertThat(system.availableRooms(homestay, STAY)).isZero();
    }

    @Test
    @Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void onlyOneOfManySimultaneousOverlappingStaysGetsTheLastRoom() throws Exception {
        // Twenty different stays that all include the night six days from today.
        List<StayDates> stays = new ArrayList<>();
        for (int nightsBefore = 0; nightsBefore < 5; nightsBefore++) {
            for (int nightsAfter = 0; nightsAfter < 4; nightsAfter++) {
                stays.add(stay(6 - nightsBefore, nightsBefore + 1 + nightsAfter));
            }
        }
        CountDownLatch startTogether = new CountDownLatch(1);

        int successes = 0;
        try (ExecutorService executor = Executors.newFixedThreadPool(stays.size())) {
            List<Future<Booking>> results = stays.stream()
                    .map(stay -> executor.submit(() -> {
                        startTogether.await();
                        return system.book(homestay, stay);
                    }))
                    .toList();
            startTogether.countDown();
            for (Future<Booking> result : results) {
                try {
                    result.get();
                    successes++;
                } catch (ExecutionException failure) {
                    assertThat(failure.getCause()).isInstanceOf(RoomUnavailableException.class);
                }
            }
        }

        assertThat(successes).isEqualTo(1);
    }

    /** Runs in its own thread so that a booking stuck on the lock fails the test instead of hanging the build. */
    @Test
    @Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void aBookingWaitsWhileAnotherChangeHoldsTheRoomTypesInventory() throws Exception {
        Semaphore otherChangeFinishes = holdLockInAnotherThread(homestay.roomTypes().getFirst().id());

        FutureTask<Booking> booking = new FutureTask<>(() -> system.book(homestay, STAY));
        Thread bookingThread = Thread.ofPlatform().start(booking);
        while (bookingThread.getState() != Thread.State.WAITING && !booking.isDone()) {
            Thread.onSpinWait();
        }
        assertThat(booking.isDone()).as("booked without waiting for the room type's lock").isFalse();
        otherChangeFinishes.release();

        assertThat(booking.get().status()).isEqualTo(BookingStatus.PENDING_PAYMENT);
    }

    @Test
    void anUnpaidBookingExpiresAfterItsHoldAndFreesTheRoom() {
        Booking unpaid = system.book(homestay, STAY);
        system.clock.advance(HOLD_DURATION);

        int expired = system.bookingService.expireStaleHolds();

        assertThat(expired).isEqualTo(1);
        assertThat(system.bookingService.getBooking(unpaid.id()).status()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(system.availableRooms(homestay, STAY)).isEqualTo(1);
    }

    @Test
    void theExpirySweepLeavesPaidBookingsAlone() {
        Booking paid = system.book(homestay, STAY);
        system.pay(paid);
        system.clock.advance(HOLD_DURATION);

        assertThat(system.bookingService.expireStaleHolds()).isZero();
        assertThat(system.bookingService.getBooking(paid.id()).status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    /** Runs in its own thread so that a sweep stuck on the busy lock fails the test instead of hanging the build. */
    @Test
    @Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void aBookingBeingPaidDoesNotHoldUpTheExpiryOfOthers() throws Exception {
        Booking beingPaid = system.book(homestay, STAY);
        Booking abandoned = system.book(homestay, stay(10, 1));
        system.clock.advance(HOLD_DURATION);

        // Another thread holds the booking's lock, as a payment waiting on a slow gateway would.
        CountDownLatch lockTaken = new CountDownLatch(1);
        Semaphore gatewayResponds = new Semaphore(0);
        Thread payment = Thread.ofPlatform().start(() -> system.lockManager.withLock(beingPaid.id(), () -> {
            lockTaken.countDown();
            gatewayResponds.acquireUninterruptibly();
        }));
        lockTaken.await();
        try {
            assertThat(system.bookingService.expireStaleHolds()).isEqualTo(1);
            assertThat(system.bookingService.getBooking(abandoned.id()).status()).isEqualTo(BookingStatus.EXPIRED);
            assertThat(system.bookingService.getBooking(beingPaid.id()).status())
                    .isEqualTo(BookingStatus.PENDING_PAYMENT);
        } finally {
            gatewayResponds.release();
            payment.join();
        }

        assertThat(system.bookingService.expireStaleHolds()).isEqualTo(1);
    }

    @Test
    void aStayThatHasAlreadyStartedCannotBeBooked() {
        StayDates startedYesterday = stay(-1, 2);

        assertThatThrownBy(() -> system.book(homestay, startedYesterday))
                .isInstanceOf(ValidationException.class)
                .hasMessage("checkIn must not be in the past");
        assertThat(system.availableRooms(homestay, startedYesterday)).isEqualTo(1);
    }

    @Test
    void aStayLongerThanTheMaximumCannotBeBooked() {
        StayDates thirtyOneNights = stay(6, 31);

        assertThatThrownBy(() -> system.book(homestay, thirtyOneNights))
                .isInstanceOf(ValidationException.class)
                .hasMessage("a stay cannot be longer than 30 nights");
        assertThat(system.availableRooms(homestay, thirtyOneNights)).isEqualTo(1);
    }

    /**
     * Two sweeps overlap and the first finds a booking the second then expires. A helper thread holds each room
     * type's lock, which parks a sweep just after it has expired a booking, so the test decides the order.
     */
    @Test
    @Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void overlappingExpirySweepsExpireEachBookingOnce() throws Exception {
        Property twinRooms = system.onboard("Twin Rooms", "Bengaluru", "Indiranagar", 3, Set.of(),
                roomType("Room A", 2, 1, 2000), roomType("Room B", 2, 1, 2000));
        Booking inRoomA = bookRoomType(twinRooms, 0);
        Booking inRoomB = bookRoomType(twinRooms, 1);
        system.clock.advance(HOLD_DURATION);
        Semaphore roomALock = holdLockInAnotherThread(inRoomA.roomTypeId());
        Semaphore roomBLock = holdLockInAnotherThread(inRoomB.roomTypeId());

        FutureTask<Integer> firstSweep = startSweep();
        boolean firstSweepTookRoomA = awaitEitherExpired(inRoomA, inRoomB) == inRoomA;
        FutureTask<Integer> secondSweep = startSweep();
        (firstSweepTookRoomA ? roomBLock : roomALock).release();
        assertThat(secondSweep.get()).isEqualTo(1);
        (firstSweepTookRoomA ? roomALock : roomBLock).release();

        assertThat(firstSweep.get()).isEqualTo(1);
        assertThat(system.inventoryService.availableRooms(inRoomA.roomTypeId(), STAY)).isEqualTo(1);
        assertThat(system.inventoryService.availableRooms(inRoomB.roomTypeId(), STAY)).isEqualTo(1);
    }

    private Booking bookRoomType(Property property, int roomTypeIndex) {
        return system.bookingService.createBooking(new CreateBookingCommand(property.id(),
                property.roomTypes().get(roomTypeIndex).id(), "Asha", 2, STAY));
    }

    private Semaphore holdLockInAnotherThread(Object key) throws InterruptedException {
        CountDownLatch lockTaken = new CountDownLatch(1);
        Semaphore releaseLock = new Semaphore(0);
        Thread.ofPlatform().start(() -> system.lockManager.withLock(key, () -> {
            lockTaken.countDown();
            releaseLock.acquireUninterruptibly();
        }));
        lockTaken.await();
        return releaseLock;
    }

    private FutureTask<Integer> startSweep() {
        FutureTask<Integer> sweep = new FutureTask<>(system.bookingService::expireStaleHolds);
        Thread.ofPlatform().start(sweep);
        return sweep;
    }

    private Booking awaitEitherExpired(Booking first, Booking second) {
        while (true) {
            for (Booking booking : List.of(first, second)) {
                if (system.bookingService.getBooking(booking.id()).status() == BookingStatus.EXPIRED) {
                    return booking;
                }
            }
            Thread.onSpinWait();
        }
    }
}
