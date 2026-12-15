package com.hotelbooking.domain.property;

import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.domain.common.Money;

/**
 * A kind of room a property sells, e.g. "Deluxe King". All rooms of a type are interchangeable,
 * so inventory is counted per type rather than per physical room.
 *
 * @param capacity    the most guests one room can host
 * @param totalRooms  how many rooms of this type the property has
 * @param nightlyRate the base price of one room for one night, before any pricing strategy applies
 */
public record RoomType(RoomTypeId id, String name, int capacity, int totalRooms, Money nightlyRate) {

    /**
     * One crore rupees, far above any real room. The cap keeps the price of the longest allowed stay, surcharges
     * included, well inside {@link Money}'s limit, so one absurd listing cannot make search fail for its city.
     */
    public static final Money MAX_NIGHTLY_RATE = Money.of(10_000_000);

    public RoomType {
        Guard.notNull(id, "room type id");
        name = Guard.notBlank(name, "room type name");
        Guard.positive(capacity, "capacity");
        Guard.positive(totalRooms, "totalRooms");
        Guard.notNull(nightlyRate, "nightlyRate");
        Guard.require(!nightlyRate.isZero(), "nightlyRate must be greater than zero");
        Guard.require(!nightlyRate.isGreaterThan(MAX_NIGHTLY_RATE), "nightlyRate cannot exceed " + MAX_NIGHTLY_RATE);
    }

    public boolean canHost(int guests) {
        return guests <= capacity;
    }

    public void ensureCanHost(int guests) {
        Guard.require(canHost(guests), name + " hosts at most " + capacity + " guests");
    }
}
