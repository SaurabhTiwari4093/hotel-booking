package com.hotelbooking.domain.common;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GuardTest {

    @Test
    void notNullRejectsAMissingValue() {
        assertThatThrownBy(() -> Guard.notNull(null, "stay"))
                .isInstanceOf(ValidationException.class)
                .hasMessage("stay is required");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void notBlankRejectsMissingText(String guestName) {
        assertThatThrownBy(() -> Guard.notBlank(guestName, "guestName"))
                .isInstanceOf(ValidationException.class)
                .hasMessage("guestName must not be blank");
    }

    @Test
    void notBlankStripsSurroundingSpaces() {
        assertThat(Guard.notBlank("  Asha ", "guestName")).isEqualTo("Asha");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void positiveRejectsZeroAndBelow(int guests) {
        assertThatThrownBy(() -> Guard.positive(guests, "guests"))
                .isInstanceOf(ValidationException.class)
                .hasMessage("guests must be greater than zero");
    }

    @Test
    void positiveAcceptsOne() {
        assertThat(Guard.positive(1, "guests")).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Tab\tInn", "Line\u2028Break", "Broken \uD800 pair", "Asha\u202Egnikoob"})
    void plainTextRejectsControlCodesLineBreaksBrokenCharactersAndDirectionOverrides(String value) {
        assertThatThrownBy(() -> Guard.plainText(value, "name"))
                .isInstanceOf(ValidationException.class)
                .hasMessage("name must not contain control characters, line breaks or direction overrides");
    }

    @Test
    void plainTextCountsAnEmojiAsOneCharacter() {
        String hotelEmoji = "\uD83C\uDFE8"; // two UTF-16 units, one character

        assertThat(Guard.plainText(hotelEmoji.repeat(Guard.MAX_TEXT_LENGTH), "name")).isNotEmpty();
        assertThatThrownBy(() -> Guard.plainText(hotelEmoji.repeat(Guard.MAX_TEXT_LENGTH + 1), "name"))
                .isInstanceOf(ValidationException.class)
                .hasMessage("name must be at most 200 characters");
    }

    @Test
    void plainTextKeepsTheJoinersIndicScriptsUse() {
        String kshaWithJoiner = "\u0915\u094D\u200D\u0937"; // a Devanagari conjunct written with a zero-width joiner

        assertThat(Guard.plainText(kshaWithJoiner, "name")).isEqualTo(kshaWithJoiner);
    }
}
