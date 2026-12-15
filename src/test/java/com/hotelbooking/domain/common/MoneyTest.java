package com.hotelbooking.domain.common;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void amountsWithDifferentScalesAreEqual() {
        assertThat(Money.of("2500")).isEqualTo(Money.of("2500.00"));
    }

    @Test
    void percentRoundsHalfUpToPaise() {
        assertThat(Money.of("99.99").percent(50)).isEqualTo(Money.of("50.00"));
    }

    @Test
    void cannotBeNegative() {
        assertThatThrownBy(() -> Money.of("-1"))
                .isInstanceOf(ValidationException.class)
                .hasMessage("amount must not be negative");
    }

    @Test
    void cannotBeMoreExactThanPaise() {
        assertThatThrownBy(() -> Money.of("10.001"))
                .isInstanceOf(ValidationException.class)
                .hasMessage("amount can have at most 2 decimal places");
    }

    @Test
    @Timeout(1)
    void aHugeExponentIsRejectedBeforeAnyArithmetic() {
        assertThatThrownBy(() -> Money.of("1e30000000"))
                .isInstanceOf(ValidationException.class)
                .hasMessage("amount is too large");
        assertThat(Money.of("999999999999.99").amount()).hasToString("999999999999.99");
    }

    @Test
    void zeroIsAValidAmount() {
        assertThat(Money.of(4000).percent(0)).isEqualTo(Money.ZERO);
    }

    @Test
    void anExponentThatWouldOverflowAnIntIsStillTooLarge() {
        assertThatThrownBy(() -> Money.of("1e2147483647"))
                .isInstanceOf(ValidationException.class)
                .hasMessage("amount is too large");
    }

    @Test
    void trailingZerosBeyondThePaiseDoNotCount() {
        assertThat(Money.of("100.000")).isEqualTo(Money.of(100));
        assertThatThrownBy(() -> Money.of("10.0010")).isInstanceOf(ValidationException.class);
    }
}
