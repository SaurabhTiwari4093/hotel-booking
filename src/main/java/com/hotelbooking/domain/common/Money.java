package com.hotelbooking.domain.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * A non-negative amount in the platform's single currency (INR), in rupees and paise, always held at two
 * decimal places. Currency is deliberately left out: every price on the platform is in INR (see README).
 *
 * <p>The size limits are checked before any arithmetic, so an input such as {@code 1e30000000} is
 * rejected at once instead of costing seconds of CPU to scale.
 */
public record Money(BigDecimal amount) implements Comparable<Money> {

    public static final Money ZERO = new Money(BigDecimal.ZERO);

    private static final int SCALE = 2;
    private static final int MAX_INTEGER_DIGITS = 12;
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    public Money {
        Guard.notNull(amount, "amount");
        Guard.require(amount.signum() >= 0, "amount must not be negative");
        BigDecimal significant = amount.stripTrailingZeros(); // 100.000 is 100
        Guard.require(significant.scale() <= SCALE, "amount can have at most " + SCALE + " decimal places");
        // As a long: with an exponent near Integer.MAX_VALUE, an int subtraction would overflow and pass.
        Guard.require((long) significant.precision() - significant.scale() <= MAX_INTEGER_DIGITS, "amount is too large");
        amount = amount.setScale(SCALE);
    }

    public static Money of(long amount) {
        return new Money(BigDecimal.valueOf(amount));
    }

    public static Money of(String amount) {
        return new Money(new BigDecimal(amount));
    }

    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }

    public Money percent(int percentage) {
        return new Money(amount.multiply(BigDecimal.valueOf(percentage)).divide(ONE_HUNDRED, SCALE, RoundingMode.HALF_UP));
    }

    public Money dividedBy(int divisor) {
        Guard.positive(divisor, "divisor");
        return new Money(amount.divide(BigDecimal.valueOf(divisor), SCALE, RoundingMode.HALF_UP));
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public boolean isGreaterThan(Money other) {
        return compareTo(other) > 0;
    }

    public boolean isLessThan(Money other) {
        return compareTo(other) < 0;
    }

    @Override
    public int compareTo(Money other) {
        return amount.compareTo(other.amount);
    }

    @Override
    public String toString() {
        return amount.toPlainString();
    }
}
