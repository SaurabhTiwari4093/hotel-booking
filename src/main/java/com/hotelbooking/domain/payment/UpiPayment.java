package com.hotelbooking.domain.payment;

import com.hotelbooking.domain.common.Guard;

import java.util.regex.Pattern;

/** A UPI payment collected from a virtual payment address such as {@code guest@okbank}. */
public record UpiPayment(String vpa) implements PaymentMethod {

    private static final Pattern VPA_FORMAT = Pattern.compile("[\\w.-]{2,256}@[a-zA-Z]{2,64}");

    public UpiPayment {
        vpa = Guard.notBlank(vpa, "vpa");
        Guard.require(VPA_FORMAT.matcher(vpa).matches(), "vpa must look like name@bank");
    }

    @Override
    public String type() {
        return "UPI";
    }

    @Override
    public String reference() {
        return vpa;
    }
}
