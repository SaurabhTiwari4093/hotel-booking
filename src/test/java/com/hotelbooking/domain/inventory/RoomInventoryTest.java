package com.hotelbooking.domain.inventory;

import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.property.RoomTypeId;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoomInventoryTest {

    private static final LocalDate JAN_10 = LocalDate.of(2027, 1, 10);

    private static StayDates nights(int fromDay, int toDay) {
        return new StayDates(JAN_10.withDayOfMonth(fromDay), JAN_10.withDayOfMonth(toDay));
    }

    @Test
    void reservingTakesOneRoomOnEveryNightOfTheStay() {
        RoomInventory inventory = new RoomInventory(RoomTypeId.newId(), 2);

        inventory.reserve(nights(10, 12));

        assertThat(inventory.availableRooms(nights(10, 12))).isEqualTo(1);
        assertThat(inventory.availableRooms(nights(12, 13))).isEqualTo(2);
    }

    @Test
    void theFullestNightDecidesHowManyRoomsAStayCanGet() {
        RoomInventory inventory = new RoomInventory(RoomTypeId.newId(), 3);
        inventory.reserve(nights(11, 12));
        inventory.reserve(nights(11, 12));

        assertThat(inventory.availableRooms(nights(10, 14))).isEqualTo(1);
    }

    @Test
    void rejectsAnOverlappingStayForTheLastRoomAndChangesNothing() {
        RoomInventory inventory = new RoomInventory(RoomTypeId.newId(), 1);
        inventory.reserve(nights(10, 12));

        assertThatThrownBy(() -> inventory.reserve(nights(11, 13)))
                .isInstanceOf(RoomUnavailableException.class);
        assertThat(inventory.availableRooms(nights(12, 13))).isEqualTo(1);
    }

    @Test
    void backToBackStaysShareTheChangeoverDay() {
        RoomInventory inventory = new RoomInventory(RoomTypeId.newId(), 1);
        inventory.reserve(nights(10, 12));

        inventory.reserve(nights(12, 14));

        assertThat(inventory.isAvailable(nights(10, 14))).isFalse();
    }

    @Test
    void releasingAStayMakesItsRoomAvailableAgain() {
        RoomInventory inventory = new RoomInventory(RoomTypeId.newId(), 1);
        inventory.reserve(nights(10, 12));

        inventory.release(nights(10, 12));

        assertThat(inventory.isAvailable(nights(10, 12))).isTrue();
    }

    @Test
    void cannotReleaseNightsThatWereNeverReserved() {
        RoomInventory inventory = new RoomInventory(RoomTypeId.newId(), 1);
        inventory.reserve(nights(10, 11));

        assertThatThrownBy(() -> inventory.release(nights(10, 12)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(inventory.isAvailable(nights(10, 11))).isFalse();
    }

    @Test
    void releasingOneOfSeveralStaysOnTheSameNightsFreesExactlyOneRoom() {
        RoomInventory inventory = new RoomInventory(RoomTypeId.newId(), 3);
        inventory.reserve(nights(10, 12));
        inventory.reserve(nights(10, 12));

        inventory.release(nights(10, 12));

        assertThat(inventory.availableRooms(nights(10, 12))).isEqualTo(2);
    }
}
